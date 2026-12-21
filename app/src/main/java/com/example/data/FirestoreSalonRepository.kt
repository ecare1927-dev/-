package com.example.data

import com.example.util.SalonUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSalonRepository(
    private val db: FirebaseFirestore
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private val adminsRef = db.collection(COL_ADMINS)
    private val servicesRef = db.collection(COL_SERVICES)
    private val mastersRef = db.collection(COL_MASTERS)
    private val portfolioRef = db.collection(COL_PORTFOLIO)
    private val daySchedulesRef = db.collection(COL_DAY_SCHEDULES)
    private val blockedSlotsRef = db.collection(COL_BLOCKED_SLOTS)
    private val busySlotsRef = db.collection(COL_BUSY_SLOTS)
    private val bookingsRef = db.collection(COL_BOOKINGS)

    fun observeServices(): Flow<List<ServiceEntity>> =
        servicesRef.snapshots().map { snapshot ->
            snapshot.toObjects(ServiceEntity::class.java, estimate)
                .sortedWith(compareBy({ it.category }, { it.priceUah }, { it.name }))
        }

    fun observeMasters(): Flow<List<MasterEntity>> =
        mastersRef.snapshots().map { snapshot ->
            snapshot.toObjects(MasterEntity::class.java, estimate)
                .sortedBy { it.name }
        }

    fun observePortfolioItems(): Flow<List<PortfolioItemEntity>> =
        portfolioRef.snapshots().map { snapshot ->
            snapshot.toObjects(PortfolioItemEntity::class.java, estimate)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }

    fun observeDaySchedules(): Flow<List<MasterDayScheduleEntity>> =
        daySchedulesRef.snapshots().map { snapshot ->
            snapshot.toObjects(MasterDayScheduleEntity::class.java, estimate)
        }

    fun observeBlockedSlots(): Flow<List<MasterBlockedSlotEntity>> =
        blockedSlotsRef.snapshots().map { snapshot ->
            snapshot.toObjects(MasterBlockedSlotEntity::class.java, estimate)
        }

    fun observeBusySlots(): Flow<List<BusySlotEntity>> =
        busySlotsRef.snapshots().map { snapshot ->
            snapshot.toObjects(BusySlotEntity::class.java, estimate)
        }

    fun observeClientBookings(clientUserId: String): Flow<List<BookingEntity>> =
        bookingsRef.whereEqualTo("clientUserId", clientUserId).snapshots().map { snapshot ->
            snapshot.toObjects(BookingEntity::class.java, estimate)
                .sortedWith(compareBy({ it.dateIso }, { it.startMinutes }))
        }

    fun observeAllBookings(): Flow<List<BookingEntity>> =
        bookingsRef.snapshots().map { snapshot ->
            snapshot.toObjects(BookingEntity::class.java, estimate)
                .sortedWith(compareBy({ it.dateIso }, { it.startMinutes }))
        }

    suspend fun checkIsMaster(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (emailVerified && email.equals(OWNER_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            adminsRef.document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$COL_ADMINS/$uid")
            false
        }
    }

    suspend fun seedInitialCatalogIfEmpty(): Result<Unit> {
        return try {
            val existingServices = servicesRef.limit(1).get().await()
            val existingMasters = mastersRef.limit(1).get().await()
            if (!existingServices.isEmpty && !existingMasters.isEmpty) {
                return Result.success(Unit)
            }

            val batch = db.batch()
            if (existingMasters.isEmpty) {
                SalonSeedData.initialMasters().forEach { (docId, data) ->
                    batch.set(mastersRef.document(docId), data)
                }
            }
            if (existingServices.isEmpty) {
                SalonSeedData.initialServices().forEach { (docId, data) ->
                    batch.set(servicesRef.document(docId), data)
                }
            }
            val existingPortfolio = portfolioRef.limit(1).get().await()
            if (existingPortfolio.isEmpty) {
                SalonSeedData.initialPortfolio().forEach { (docId, data) ->
                    batch.set(portfolioRef.document(docId), data)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_SERVICES/$COL_MASTERS")
            Result.failure(e)
        }
    }

    suspend fun createClientBooking(
        clientUserId: String,
        masterId: String,
        service: ServiceEntity,
        clientName: String,
        clientPhone: String,
        dateIso: String,
        startMinutes: Int
    ): Result<Unit> {
        val endMinutes = startMinutes + service.durationInt
        val scheduleDocId = "${masterId}_${dateIso}"
        val bookingRef = bookingsRef.document()
        val bookingId = bookingRef.id

        return try {
            val scheduleSnap = daySchedulesRef.document(scheduleDocId).get().await()
            if (scheduleSnap.exists()) {
                val schedule = scheduleSnap.toObject(MasterDayScheduleEntity::class.java, estimate)
                if (schedule != null) {
                    if (schedule.dayOff) {
                        return Result.failure(IllegalStateException("В этот день мастер не принимает"))
                    }
                    if (startMinutes < schedule.startInt || endMinutes > schedule.endInt) {
                        return Result.failure(IllegalStateException("Время вне рабочего графика мастера"))
                    }
                }
            } else if (startMinutes < SalonUtils.WORK_START_MINUTES || endMinutes > SalonUtils.WORK_END_MINUTES) {
                return Result.failure(IllegalStateException("Время вне рабочего графика мастера"))
            }

            val blockedSnap = blockedSlotsRef
                .whereEqualTo("masterId", masterId)
                .whereEqualTo("dateIso", dateIso)
                .get()
                .await()
            val hasBlockedConflict = blockedSnap.toObjects(MasterBlockedSlotEntity::class.java, estimate)
                .any { SalonUtils.intervalsOverlap(startMinutes, endMinutes, it.startInt, it.endInt) }
            if (hasBlockedConflict) {
                return Result.failure(IllegalStateException("Это время закрыто мастером, выберите другое"))
            }

            val busySnap = busySlotsRef
                .whereEqualTo("masterId", masterId)
                .whereEqualTo("dateIso", dateIso)
                .get()
                .await()
            val hasBookingConflict = busySnap.toObjects(BusySlotEntity::class.java, estimate)
                .filter { it.status != BookingStatus.CANCELLED.name }
                .any { SalonUtils.intervalsOverlap(startMinutes, endMinutes, it.startInt, it.endInt) }
            if (hasBookingConflict) {
                return Result.failure(IllegalStateException("Выбранное время уже занято, выберите другое окно"))
            }

            val bookingData = mapOf(
                "clientUserId" to clientUserId,
                "clientName" to clientName.trim(),
                "clientPhone" to clientPhone.trim(),
                "masterId" to masterId,
                "serviceId" to service.id,
                "dateIso" to dateIso,
                "startMinutes" to startMinutes.toLong(),
                "endMinutes" to endMinutes.toLong(),
                "status" to BookingStatus.CONFIRMED.name,
                "createdByClient" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val busySlotData = mapOf(
                "masterId" to masterId,
                "dateIso" to dateIso,
                "startMinutes" to startMinutes.toLong(),
                "endMinutes" to endMinutes.toLong(),
                "clientUserId" to clientUserId,
                "status" to BookingStatus.CONFIRMED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(bookingRef, bookingData)
            batch.set(busySlotsRef.document(bookingId), busySlotData)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COL_BOOKINGS/$bookingId")
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(bookingId: String, status: BookingStatus): Result<Unit> {
        return try {
            val batch = db.batch()
            val update = mapOf(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(bookingsRef.document(bookingId), update)
            batch.update(busySlotsRef.document(bookingId), update)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_BOOKINGS/$bookingId")
            Result.failure(e)
        }
    }

    suspend fun updateServicePrice(serviceId: String, newPriceUah: Int): Result<Unit> {
        return try {
            servicesRef.document(serviceId).update(
                mapOf(
                    "priceUah" to newPriceUah.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_SERVICES/$serviceId")
            Result.failure(e)
        }
    }

    suspend fun saveService(
        id: String,
        name: String,
        category: ServiceCategory,
        description: String,
        priceUah: Int,
        durationMinutes: Int,
        popular: Boolean
    ): Result<Unit> {
        return try {
            if (id.isBlank()) {
                val data = mapOf(
                    "name" to name.trim(),
                    "category" to category.name,
                    "description" to description.trim().ifEmpty { "Процедура в студии Коралл Бьюти." },
                    "priceUah" to priceUah.toLong(),
                    "durationMinutes" to durationMinutes.coerceIn(15, 600).toLong(),
                    "popular" to popular,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                servicesRef.add(data).await()
            } else {
                val update = mapOf(
                    "name" to name.trim(),
                    "category" to category.name,
                    "description" to description.trim().ifEmpty { "Процедура в студии Коралл Бьюти." },
                    "priceUah" to priceUah.toLong(),
                    "durationMinutes" to durationMinutes.coerceIn(15, 600).toLong(),
                    "popular" to popular,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                servicesRef.document(id).update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                "$COL_SERVICES/$id"
            )
            Result.failure(e)
        }
    }

    suspend fun deleteService(serviceId: String): Result<Unit> {
        return try {
            servicesRef.document(serviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_SERVICES/$serviceId")
            Result.failure(e)
        }
    }

    suspend fun addPortfolioItem(
        masterId: String,
        title: String,
        category: ServiceCategory,
        priceLabel: String,
        imageResKey: String?,
        imageUri: String?
    ): Result<Unit> {
        return try {
            val data = hashMapOf<String, Any?>(
                "masterId" to masterId,
                "title" to title.trim(),
                "category" to category.name,
                "imageResKey" to imageResKey,
                "imageUri" to imageUri?.take(500),
                "priceLabel" to priceLabel.trim().ifEmpty { "от 750 ₴" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            portfolioRef.add(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, COL_PORTFOLIO)
            Result.failure(e)
        }
    }

    suspend fun deletePortfolioItem(itemId: String): Result<Unit> {
        return try {
            portfolioRef.document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_PORTFOLIO/$itemId")
            Result.failure(e)
        }
    }

    suspend fun saveDaySchedule(
        masterId: String,
        dateIso: String,
        startMinutes: Int,
        endMinutes: Int,
        dayOff: Boolean
    ): Result<Unit> {
        val docId = "${masterId}_${dateIso}"
        val ref = daySchedulesRef.document(docId)
        return try {
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "masterId" to masterId,
                        "dateIso" to dateIso,
                        "startMinutes" to startMinutes.toLong(),
                        "endMinutes" to endMinutes.toLong(),
                        "dayOff" to dayOff,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "masterId" to masterId,
                        "dateIso" to dateIso,
                        "startMinutes" to startMinutes.toLong(),
                        "endMinutes" to endMinutes.toLong(),
                        "dayOff" to dayOff,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_DAY_SCHEDULES/$docId")
            Result.failure(e)
        }
    }

    suspend fun toggleBlockedSlot(
        masterId: String,
        dateIso: String,
        startMinutes: Int
    ): Result<Boolean> {
        val docId = "${masterId}_${dateIso}_${startMinutes}"
        val ref = blockedSlotsRef.document(docId)
        return try {
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "masterId" to masterId,
                        "dateIso" to dateIso,
                        "startMinutes" to startMinutes.toLong(),
                        "endMinutes" to (startMinutes + SalonUtils.SLOT_STEP_MINUTES).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_BLOCKED_SLOTS/$docId")
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_EMAIL = "ecare1927@gmail.com"
        const val COL_ADMINS = "admins"
        const val COL_SERVICES = "services"
        const val COL_MASTERS = "masters"
        const val COL_PORTFOLIO = "portfolio_items"
        const val COL_DAY_SCHEDULES = "day_schedules"
        const val COL_BLOCKED_SLOTS = "blocked_slots"
        const val COL_BUSY_SLOTS = "busy_slots"
        const val COL_BOOKINGS = "bookings"
    }
}
