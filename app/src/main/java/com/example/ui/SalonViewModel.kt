package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppMode
import com.example.data.BookingEntity
import com.example.data.BookingStatus
import com.example.data.BusySlotEntity
import com.example.data.FirestoreSalonRepository
import com.example.data.MasterBlockedSlotEntity
import com.example.data.MasterDayScheduleEntity
import com.example.data.MasterEntity
import com.example.data.OperationType
import com.example.data.PortfolioItemEntity
import com.example.data.ServiceCategory
import com.example.data.ServiceEntity
import com.example.data.handleFirestoreError
import com.example.util.SalonUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ClientTab(val label: String) {
    HOME("Главная"),
    SERVICES("Услуги"),
    MASTERS("Мастера"),
    BOOKINGS("Мои записи")
}

enum class MasterTab(val label: String) {
    SCHEDULE("Расписание"),
    SERVICES("Прайс"),
    PORTFOLIO("Портфолио")
}

data class BookingDraft(
    val serviceId: String? = null,
    val masterId: String? = null,
    val dateIso: String = SalonUtils.todayIso(),
    val startMinutes: Int? = null,
    val clientName: String = "",
    val clientPhone: String = ""
)

data class SalonUiState(
    val isLoading: Boolean = true,
    val isMasterUser: Boolean = false,
    val userDisplayName: String = "",
    val userEmail: String = "",
    val appMode: AppMode = AppMode.CLIENT,
    val clientTab: ClientTab = ClientTab.HOME,
    val masterTab: MasterTab = MasterTab.SCHEDULE,
    val services: List<ServiceEntity> = emptyList(),
    val masters: List<MasterEntity> = emptyList(),
    val portfolioItems: List<PortfolioItemEntity> = emptyList(),
    val bookings: List<BookingEntity> = emptyList(),
    val busySlots: List<BusySlotEntity> = emptyList(),
    val daySchedules: List<MasterDayScheduleEntity> = emptyList(),
    val blockedSlots: List<MasterBlockedSlotEntity> = emptyList(),
    val serviceSearchQuery: String = "",
    val serviceCategoryFilter: String = "ALL",
    val masterSpecialtyFilter: String = "ALL",
    val selectedMasterModeId: String? = null,
    val selectedScheduleDateIso: String = SalonUtils.todayIso(),
    val selectedMasterDetailId: String? = null,
    val bookingDraft: BookingDraft? = null,
    val editingService: ServiceEntity? = null,
    val showServiceEditor: Boolean = false,
    val quickPriceService: ServiceEntity? = null,
    val showPortfolioAdder: Boolean = false,
    val showWorkHoursSheet: Boolean = false,
    val previewPortfolioItem: PortfolioItemEntity? = null,
    val errorMessage: String? = null
) {
    val activeMaster: MasterEntity?
        get() = masters.find { it.id == selectedMasterModeId } ?: masters.firstOrNull()

    val detailMaster: MasterEntity?
        get() = masters.find { it.id == selectedMasterDetailId }

    val clientOwnBookings: List<BookingEntity>
        get() = bookings.filter { it.createdByClient }

    fun getScheduleFor(masterId: String, dateIso: String): MasterDayScheduleEntity? =
        daySchedules.find { it.masterId == masterId && it.dateIso == dateIso }

    fun getBlockedFor(masterId: String, dateIso: String): List<MasterBlockedSlotEntity> =
        blockedSlots.filter { it.masterId == masterId && it.dateIso == dateIso }
}

private data class CloudCatalogSnapshot(
    val services: List<ServiceEntity> = emptyList(),
    val masters: List<MasterEntity> = emptyList(),
    val portfolio: List<PortfolioItemEntity> = emptyList(),
    val daySchedules: List<MasterDayScheduleEntity> = emptyList(),
    val blockedSlots: List<MasterBlockedSlotEntity> = emptyList(),
    val busySlots: List<BusySlotEntity> = emptyList()
)

private data class NavFilterSnapshot(
    val appMode: AppMode,
    val clientTab: ClientTab,
    val masterTab: MasterTab,
    val serviceSearch: String,
    val serviceCategory: String,
    val masterSpecialty: String,
    val selectedMasterModeId: String?,
    val selectedScheduleDateIso: String
)

private data class OverlaySnapshot(
    val selectedMasterDetailId: String?,
    val bookingDraft: BookingDraft?,
    val editingService: ServiceEntity?,
    val showServiceEditor: Boolean,
    val quickPriceService: ServiceEntity?,
    val showPortfolioAdder: Boolean,
    val showWorkHoursSheet: Boolean,
    val previewPortfolioItem: PortfolioItemEntity?
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalonViewModel(
    private val repository: FirestoreSalonRepository,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val currentUserName: String,
    private val isEmailVerified: Boolean
) : ViewModel() {

    private val isInitialized = MutableStateFlow(false)
    private val isMasterUser = MutableStateFlow(false)
    private val streamError = MutableStateFlow<String?>(null)

    private val appMode = MutableStateFlow(AppMode.CLIENT)
    private val clientTab = MutableStateFlow(ClientTab.HOME)
    private val masterTab = MutableStateFlow(MasterTab.SCHEDULE)
    private val serviceSearch = MutableStateFlow("")
    private val serviceCategory = MutableStateFlow("ALL")
    private val masterSpecialty = MutableStateFlow("ALL")
    private val selectedMasterModeId = MutableStateFlow<String?>(null)
    private val selectedScheduleDateIso = MutableStateFlow(SalonUtils.todayIso())

    private val selectedMasterDetailId = MutableStateFlow<String?>(null)
    private val bookingDraft = MutableStateFlow<BookingDraft?>(null)
    private val editingService = MutableStateFlow<ServiceEntity?>(null)
    private val showServiceEditor = MutableStateFlow(false)
    private val quickPriceService = MutableStateFlow<ServiceEntity?>(null)
    private val showPortfolioAdder = MutableStateFlow(false)
    private val showWorkHoursSheet = MutableStateFlow(false)
    private val previewPortfolioItem = MutableStateFlow<PortfolioItemEntity?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun <T> FlowErrorHandler(
        path: String,
        fallback: T
    ): suspend kotlinx.coroutines.flow.FlowCollector<T>.(Throwable) -> Unit = { e ->
        if (e is CancellationException) throw e
        if (e is FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.LIST, path)
            streamError.value = "Ошибка синхронизации данных (${e.code.name})"
        } else if (e is Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            streamError.value = "Не удалось загрузить данные из облака"
        }
        emit(fallback)
    }

    private val catalogPartA = combine(
        repository.observeServices().catch { e -> FlowErrorHandler("services", emptyList<ServiceEntity>())(e) },
        repository.observeMasters().catch { e -> FlowErrorHandler("masters", emptyList<MasterEntity>())(e) },
        repository.observePortfolioItems().catch { e -> FlowErrorHandler("portfolio_items", emptyList<PortfolioItemEntity>())(e) }
    ) { services, masters, portfolio ->
        Triple(services, masters, portfolio)
    }

    private val catalogPartB = combine(
        repository.observeDaySchedules().catch { e -> FlowErrorHandler("day_schedules", emptyList<MasterDayScheduleEntity>())(e) },
        repository.observeBlockedSlots().catch { e -> FlowErrorHandler("blocked_slots", emptyList<MasterBlockedSlotEntity>())(e) },
        repository.observeBusySlots().catch { e -> FlowErrorHandler("busy_slots", emptyList<BusySlotEntity>())(e) }
    ) { schedules, blocked, busy ->
        Triple(schedules, blocked, busy)
    }

    private val catalogFlow = combine(catalogPartA, catalogPartB) { a, b ->
        CloudCatalogSnapshot(
            services = a.first,
            masters = a.second,
            portfolio = a.third,
            daySchedules = b.first,
            blockedSlots = b.second,
            busySlots = b.third
        )
    }

    private val bookingsFlow = combine(isInitialized, isMasterUser) { ready, master ->
        ready to master
    }.flatMapLatest { (ready, master) ->
        if (!ready) {
            flowOf(emptyList())
        } else if (master) {
            repository.observeAllBookings()
                .catch { e -> FlowErrorHandler("bookings", emptyList<BookingEntity>())(e) }
        } else {
            repository.observeClientBookings(currentUserId)
                .catch { e -> FlowErrorHandler("bookings", emptyList<BookingEntity>())(e) }
        }
    }

    private val navPartA = combine(appMode, clientTab, masterTab, serviceSearch) { mode, cTab, mTab, search ->
        listOf(mode, cTab, mTab, search)
    }

    private val navPartB = combine(
        serviceCategory,
        masterSpecialty,
        selectedMasterModeId,
        selectedScheduleDateIso
    ) { sCat, mSpec, masterId, dateIso ->
        listOf(sCat, mSpec, masterId, dateIso)
    }

    private val navFilterFlow = combine(navPartA, navPartB) { a, b ->
        NavFilterSnapshot(
            appMode = a[0] as AppMode,
            clientTab = a[1] as ClientTab,
            masterTab = a[2] as MasterTab,
            serviceSearch = a[3] as String,
            serviceCategory = b[0] as String,
            masterSpecialty = b[1] as String,
            selectedMasterModeId = b[2] as String?,
            selectedScheduleDateIso = b[3] as String
        )
    }

    private val overlayPartA = combine(
        selectedMasterDetailId,
        bookingDraft,
        editingService,
        showServiceEditor
    ) { detailId, draft, editSvc, showEdit ->
        listOf(detailId, draft, editSvc, showEdit)
    }

    private val overlayPartB = combine(
        quickPriceService,
        showPortfolioAdder,
        showWorkHoursSheet,
        previewPortfolioItem
    ) { quickPrice, showAdd, showHours, previewItem ->
        listOf(quickPrice, showAdd, showHours, previewItem)
    }

    private val overlayFlow = combine(overlayPartA, overlayPartB) { a, b ->
        OverlaySnapshot(
            selectedMasterDetailId = a[0] as String?,
            bookingDraft = a[1] as BookingDraft?,
            editingService = a[2] as ServiceEntity?,
            showServiceEditor = a[3] as Boolean,
            quickPriceService = b[0] as ServiceEntity?,
            showPortfolioAdder = b[1] as Boolean,
            showWorkHoursSheet = b[2] as Boolean,
            previewPortfolioItem = b[3] as PortfolioItemEntity?
        )
    }

    private val metaFlow = combine(isInitialized, isMasterUser, streamError) { ready, master, err ->
        Triple(ready, master, err)
    }

    val uiState: StateFlow<SalonUiState> = combine(
        metaFlow,
        catalogFlow,
        bookingsFlow,
        navFilterFlow,
        overlayFlow
    ) { meta, catalog, bookings, nav, overlay ->
        val (ready, master, err) = meta
        SalonUiState(
            isLoading = !ready,
            isMasterUser = master,
            userDisplayName = currentUserName,
            userEmail = currentUserEmail,
            appMode = if (master) nav.appMode else AppMode.CLIENT,
            clientTab = nav.clientTab,
            masterTab = nav.masterTab,
            services = catalog.services,
            masters = catalog.masters,
            portfolioItems = catalog.portfolio,
            bookings = bookings,
            busySlots = catalog.busySlots,
            daySchedules = catalog.daySchedules,
            blockedSlots = catalog.blockedSlots,
            serviceSearchQuery = nav.serviceSearch,
            serviceCategoryFilter = nav.serviceCategory,
            masterSpecialtyFilter = nav.masterSpecialty,
            selectedMasterModeId = nav.selectedMasterModeId ?: catalog.masters.firstOrNull()?.id,
            selectedScheduleDateIso = nav.selectedScheduleDateIso,
            selectedMasterDetailId = overlay.selectedMasterDetailId,
            bookingDraft = overlay.bookingDraft,
            editingService = overlay.editingService,
            showServiceEditor = overlay.showServiceEditor,
            quickPriceService = overlay.quickPriceService,
            showPortfolioAdder = overlay.showPortfolioAdder,
            showWorkHoursSheet = overlay.showWorkHoursSheet,
            previewPortfolioItem = overlay.previewPortfolioItem,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SalonUiState()
    )

    init {
        viewModelScope.launch {
            val master = repository.checkIsMaster(
                uid = currentUserId,
                email = currentUserEmail,
                emailVerified = isEmailVerified
            )
            isMasterUser.value = master
            if (master) {
                repository.seedInitialCatalogIfEmpty()
                appMode.value = AppMode.MASTER
            } else {
                appMode.value = AppMode.CLIENT
            }
            isInitialized.value = true
        }
    }

    fun requestModeSwitch(mode: AppMode) {
        if (mode == AppMode.MASTER && !isMasterUser.value) {
            emitMessage("Режим мастера доступен только сотрудникам салона")
            return
        }
        appMode.value = mode
    }

    fun selectClientTab(tab: ClientTab) {
        clientTab.value = tab
    }

    fun selectMasterTab(tab: MasterTab) {
        if (!isMasterUser.value) return
        masterTab.value = tab
    }

    fun updateServiceSearch(query: String) {
        serviceSearch.value = query
    }

    fun selectServiceCategory(category: String) {
        serviceCategory.value = category
    }

    fun openServicesWithCategory(category: String) {
        serviceCategory.value = category
        clientTab.value = ClientTab.SERVICES
    }

    fun selectMasterSpecialty(specialty: String) {
        masterSpecialty.value = specialty
    }

    fun selectActiveMasterMode(masterId: String) {
        if (!isMasterUser.value) return
        selectedMasterModeId.value = masterId
    }

    fun selectScheduleDate(dateIso: String) {
        selectedScheduleDateIso.value = dateIso
    }

    fun openMasterDetail(masterId: String) {
        selectedMasterDetailId.value = masterId
    }

    fun closeMasterDetail() {
        selectedMasterDetailId.value = null
    }

    fun openPortfolioPreview(item: PortfolioItemEntity) {
        previewPortfolioItem.value = item
    }

    fun closePortfolioPreview() {
        previewPortfolioItem.value = null
    }

    fun startBooking(
        preselectedServiceId: String? = null,
        preselectedMasterId: String? = null
    ) {
        val current = uiState.value
        val resolvedServiceId = preselectedServiceId ?: current.services.firstOrNull { svc ->
            val master = current.masters.find { it.id == preselectedMasterId }
            master == null || svc.category == master.specialty
        }?.id ?: current.services.firstOrNull()?.id

        val service = current.services.find { it.id == resolvedServiceId }
        val resolvedMasterId = preselectedMasterId ?: current.masters.firstOrNull {
            service == null || it.specialty == service.category
        }?.id ?: current.masters.firstOrNull()?.id

        bookingDraft.value = BookingDraft(
            serviceId = resolvedServiceId,
            masterId = resolvedMasterId,
            dateIso = SalonUtils.todayIso(),
            startMinutes = null,
            clientName = currentUserName
        )
    }

    fun updateBookingDraft(transform: (BookingDraft) -> BookingDraft) {
        bookingDraft.value = bookingDraft.value?.let(transform)
    }

    fun closeBookingSheet() {
        bookingDraft.value = null
    }

    fun submitBooking() {
        val draft = bookingDraft.value ?: return
        val current = uiState.value
        val service = current.services.find { it.id == draft.serviceId }
        val master = current.masters.find { it.id == draft.masterId }
        val start = draft.startMinutes

        if (service == null || master == null) {
            emitMessage("Выберите услугу и мастера")
            return
        }
        if (start == null) {
            emitMessage("Выберите свободное время")
            return
        }
        if (draft.clientName.trim().length < 2) {
            emitMessage("Укажите ваше имя")
            return
        }
        if (draft.clientPhone.filter { it.isDigit() }.length < 6) {
            emitMessage("Введите корректный номер телефона")
            return
        }

        viewModelScope.launch {
            val result = repository.createClientBooking(
                clientUserId = currentUserId,
                masterId = master.id,
                service = service,
                clientName = draft.clientName,
                clientPhone = draft.clientPhone,
                dateIso = draft.dateIso,
                startMinutes = start
            )
            result.onSuccess {
                bookingDraft.value = null
                selectedMasterDetailId.value = null
                appMode.value = AppMode.CLIENT
                clientTab.value = ClientTab.BOOKINGS
                emitMessage(
                    "Вы записаны к ${master.name.substringBefore(' ')} на ${SalonUtils.formatMinutes(start)}"
                )
            }.onFailure { error ->
                emitMessage(error.message ?: "Не удалось создать запись")
            }
        }
    }

    // --- Действия только для авторизованного мастера ---
    fun updateBookingStatus(bookingId: String, status: BookingStatus) {
        if (!isMasterUser.value) return
        viewModelScope.launch {
            repository.updateBookingStatus(bookingId, status)
                .onSuccess {
                    val msg = when (status) {
                        BookingStatus.CONFIRMED -> "Запись подтверждена"
                        BookingStatus.COMPLETED -> "Визит отмечен как выполненный"
                        BookingStatus.CANCELLED -> "Запись отменена, окно снова свободно"
                    }
                    emitMessage(msg)
                }
                .onFailure { emitMessage("Не удалось обновить статус записи") }
        }
    }

    fun openAddService() {
        if (!isMasterUser.value) return
        editingService.value = null
        showServiceEditor.value = true
    }

    fun openEditService(service: ServiceEntity) {
        if (!isMasterUser.value) return
        editingService.value = service
        showServiceEditor.value = true
    }

    fun closeServiceEditor() {
        showServiceEditor.value = false
        editingService.value = null
    }

    fun openQuickPriceEditor(service: ServiceEntity) {
        if (!isMasterUser.value) return
        quickPriceService.value = service
    }

    fun closeQuickPriceEditor() {
        quickPriceService.value = null
    }

    fun saveQuickPrice(serviceId: String, newPriceUah: Int) {
        if (!isMasterUser.value) return
        if (newPriceUah <= 0) {
            emitMessage("Цена должна быть больше нуля")
            return
        }
        viewModelScope.launch {
            repository.updateServicePrice(serviceId, newPriceUah)
                .onSuccess {
                    quickPriceService.value = null
                    emitMessage("Цена обновлена: ${SalonUtils.formatPrice(newPriceUah)}")
                }
                .onFailure { emitMessage("Не удалось обновить цену") }
        }
    }

    fun saveService(
        id: String,
        name: String,
        category: ServiceCategory,
        description: String,
        priceUah: Int,
        durationMinutes: Int,
        popular: Boolean
    ) {
        if (!isMasterUser.value) return
        if (name.trim().length < 2) {
            emitMessage("Введите название услуги")
            return
        }
        if (priceUah <= 0) {
            emitMessage("Цена должна быть больше нуля")
            return
        }
        viewModelScope.launch {
            repository.saveService(
                id = id,
                name = name,
                category = category,
                description = description,
                priceUah = priceUah,
                durationMinutes = durationMinutes,
                popular = popular
            ).onSuccess {
                showServiceEditor.value = false
                editingService.value = null
                emitMessage(if (id.isBlank()) "Услуга добавлена в прайс" else "Прайс обновлён")
            }.onFailure {
                emitMessage("Не удалось сохранить услугу")
            }
        }
    }

    fun deleteService(service: ServiceEntity) {
        if (!isMasterUser.value) return
        viewModelScope.launch {
            repository.deleteService(service.id)
                .onSuccess {
                    showServiceEditor.value = false
                    editingService.value = null
                    emitMessage("Услуга «${service.name}» удалена")
                }
                .onFailure { emitMessage("Не удалось удалить услугу") }
        }
    }

    fun openPortfolioAdder() {
        if (!isMasterUser.value) return
        showPortfolioAdder.value = true
    }

    fun closePortfolioAdder() {
        showPortfolioAdder.value = false
    }

    fun addPortfolioWork(
        masterId: String,
        title: String,
        category: ServiceCategory,
        priceLabel: String,
        imageUri: String?,
        fallbackResKey: String
    ) {
        if (!isMasterUser.value) return
        if (title.trim().length < 2) {
            emitMessage("Добавьте название работы")
            return
        }
        viewModelScope.launch {
            repository.addPortfolioItem(
                masterId = masterId,
                title = title,
                category = category,
                priceLabel = priceLabel,
                imageResKey = if (imageUri == null) fallbackResKey else null,
                imageUri = imageUri
            ).onSuccess {
                showPortfolioAdder.value = false
                emitMessage("Работа опубликована в портфолио")
            }.onFailure {
                emitMessage("Не удалось опубликовать работу")
            }
        }
    }

    fun deletePortfolioWork(item: PortfolioItemEntity) {
        if (!isMasterUser.value) return
        viewModelScope.launch {
            repository.deletePortfolioItem(item.id)
                .onSuccess { emitMessage("Работа удалена из портфолио") }
                .onFailure { emitMessage("Не удалось удалить работу") }
        }
    }

    fun openWorkHoursSheet() {
        if (!isMasterUser.value) return
        showWorkHoursSheet.value = true
    }

    fun closeWorkHoursSheet() {
        showWorkHoursSheet.value = false
    }

    fun saveDaySchedule(
        masterId: String,
        dateIso: String,
        startMinutes: Int,
        endMinutes: Int,
        dayOff: Boolean
    ) {
        if (!isMasterUser.value) return
        if (!dayOff && endMinutes - startMinutes < 60) {
            emitMessage("Рабочий день должен быть не короче 1 часа")
            return
        }
        viewModelScope.launch {
            repository.saveDaySchedule(masterId, dateIso, startMinutes, endMinutes, dayOff)
                .onSuccess {
                    emitMessage(
                        if (dayOff) "День отмечен как выходной"
                        else "График обновлён: ${SalonUtils.formatMinutes(startMinutes)} – ${SalonUtils.formatMinutes(endMinutes)}"
                    )
                }
                .onFailure { emitMessage("Не удалось сохранить график") }
        }
    }

    fun toggleBlockedSlot(masterId: String, dateIso: String, startMinutes: Int) {
        if (!isMasterUser.value) return
        viewModelScope.launch {
            repository.toggleBlockedSlot(masterId, dateIso, startMinutes)
                .onSuccess { isNowBlocked ->
                    val timeLabel = SalonUtils.formatMinutes(startMinutes)
                    emitMessage(if (isNowBlocked) "Окно $timeLabel закрыто" else "Окно $timeLabel снова открыто")
                }
                .onFailure { emitMessage("Не удалось обновить окно") }
        }
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }
}
