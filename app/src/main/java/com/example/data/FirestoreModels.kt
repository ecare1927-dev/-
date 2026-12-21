package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServiceCategory(val label: String) {
    NAILS("Маникюр"),
    HAIR("Волосы")
}

enum class BookingStatus(val label: String) {
    CONFIRMED("Подтверждена"),
    COMPLETED("Выполнена"),
    CANCELLED("Отменена")
}

enum class AppMode {
    CLIENT,
    MASTER
}

@Keep
@IgnoreExtraProperties
data class AdminUserDoc(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = ServiceCategory.NAILS.name,
    val description: String = "",
    val priceUah: Long = 0L,
    val durationMinutes: Long = 60L,
    val popular: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priceInt: Int get() = priceUah.toInt()
    val durationInt: Int get() = durationMinutes.toInt()
}

@Keep
@IgnoreExtraProperties
data class MasterEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val specialty: String = ServiceCategory.NAILS.name,
    val roleTitle: String = "",
    val experienceYears: Long = 0L,
    val bio: String = "",
    val initials: String = "",
    val accentColorHex: Long = 0xFF6E4224,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val experienceInt: Int get() = experienceYears.toInt()
}

@Keep
@IgnoreExtraProperties
data class PortfolioItemEntity(
    @DocumentId val id: String = "",
    val masterId: String = "",
    val title: String = "",
    val category: String = ServiceCategory.NAILS.name,
    val imageResKey: String? = null,
    val imageUri: String? = null,
    val priceLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookingEntity(
    @DocumentId val id: String = "",
    val clientUserId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val masterId: String = "",
    val serviceId: String = "",
    val dateIso: String = "",
    val startMinutes: Long = 0L,
    val endMinutes: Long = 0L,
    val status: String = BookingStatus.CONFIRMED.name,
    val createdByClient: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val startInt: Int get() = startMinutes.toInt()
    val endInt: Int get() = endMinutes.toInt()
}

@Keep
@IgnoreExtraProperties
data class BusySlotEntity(
    @DocumentId val id: String = "",
    val masterId: String = "",
    val dateIso: String = "",
    val startMinutes: Long = 0L,
    val endMinutes: Long = 0L,
    val clientUserId: String = "",
    val status: String = BookingStatus.CONFIRMED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val startInt: Int get() = startMinutes.toInt()
    val endInt: Int get() = endMinutes.toInt()
}

@Keep
@IgnoreExtraProperties
data class MasterDayScheduleEntity(
    @DocumentId val id: String = "",
    val masterId: String = "",
    val dateIso: String = "",
    val startMinutes: Long = 540L,
    val endMinutes: Long = 1200L,
    val dayOff: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val startInt: Int get() = startMinutes.toInt()
    val endInt: Int get() = endMinutes.toInt()
}

@Keep
@IgnoreExtraProperties
data class MasterBlockedSlotEntity(
    @DocumentId val id: String = "",
    val masterId: String = "",
    val dateIso: String = "",
    val startMinutes: Long = 0L,
    val endMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val startInt: Int get() = startMinutes.toInt()
    val endInt: Int get() = endMinutes.toInt()
}
