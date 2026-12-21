package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AppMode
import com.example.data.FirestoreSalonRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutGoogle
import com.example.ui.client.BookingSheet
import com.example.ui.client.ClientBookingsScreen
import com.example.ui.client.ClientHomeScreen
import com.example.ui.client.ClientMastersScreen
import com.example.ui.client.ClientServicesScreen
import com.example.ui.client.MasterDetailSheet
import com.example.ui.client.PortfolioPreviewDialog
import com.example.ui.components.ModeTogglePill
import com.example.ui.master.MasterPortfolioScreen
import com.example.ui.master.MasterScheduleScreen
import com.example.ui.master.MasterServicesScreen
import com.example.ui.master.PortfolioAddSheet
import com.example.ui.master.QuickPriceDialog
import com.example.ui.master.ServiceEditorSheet
import com.example.ui.master.WorkHoursSheet
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavEntry(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun SalonApp() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen()
    } else {
        key(user.uid) {
            AuthenticatedSalonShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedSalonShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) {
        val dbId = context.getString(R.string.firestore_database_id)
        FirestoreSalonRepository(FirebaseFirestore.getInstance(dbId))
    }

    val viewModel: SalonViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                SalonViewModel(
                    repository = repository,
                    currentUserId = user.uid,
                    currentUserEmail = user.email.orEmpty(),
                    currentUserName = user.displayName.orEmpty(),
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
        }
    }

    BackHandler(
        enabled = (state.appMode == AppMode.CLIENT && state.clientTab != ClientTab.HOME) ||
            state.appMode == AppMode.MASTER
    ) {
        if (state.appMode == AppMode.MASTER) {
            if (state.masterTab != MasterTab.SCHEDULE) {
                viewModel.selectMasterTab(MasterTab.SCHEDULE)
            } else {
                viewModel.requestModeSwitch(AppMode.CLIENT)
            }
        } else {
            viewModel.selectClientTab(ClientTab.HOME)
        }
    }

    val clientNavItems = remember {
        listOf(
            NavEntry(ClientTab.HOME.label, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            NavEntry(ClientTab.SERVICES.label, Icons.Rounded.Spa, Icons.Outlined.Spa, "nav_services"),
            NavEntry(ClientTab.MASTERS.label, Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_masters"),
            NavEntry(ClientTab.BOOKINGS.label, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_bookings")
        )
    }

    val masterNavItems = remember {
        listOf(
            NavEntry(MasterTab.SCHEDULE.label, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_master_schedule"),
            NavEntry(MasterTab.SERVICES.label, Icons.Rounded.Spa, Icons.Outlined.Spa, "nav_master_services"),
            NavEntry(MasterTab.PORTFOLIO.label, Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_master_portfolio")
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (!state.isLoading && state.appMode == AppMode.CLIENT && state.clientTab != ClientTab.HOME) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.startBooking() },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Запись") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("fab_new_booking")
                    )
                }
            },
            bottomBar = {
                if (!useRail && !state.isLoading) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp
                    ) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            val items = if (state.appMode == AppMode.CLIENT) clientNavItems else masterNavItems
                            val selectedIndex = if (state.appMode == AppMode.CLIENT) {
                                state.clientTab.ordinal
                            } else {
                                state.masterTab.ordinal
                            }
                            items.forEachIndexed { index, entry ->
                                val selected = index == selectedIndex
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (state.appMode == AppMode.CLIENT) {
                                            viewModel.selectClientTab(ClientTab.entries[index])
                                        } else {
                                            viewModel.selectMasterTab(MasterTab.entries[index])
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                            contentDescription = entry.label
                                        )
                                    },
                                    label = { Text(entry.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(entry.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            val items = if (state.appMode == AppMode.CLIENT) clientNavItems else masterNavItems
                            val selectedIndex = if (state.appMode == AppMode.CLIENT) {
                                state.clientTab.ordinal
                            } else {
                                state.masterTab.ordinal
                            }
                            items.forEachIndexed { index, entry ->
                                val selected = index == selectedIndex
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (state.appMode == AppMode.CLIENT) {
                                            viewModel.selectClientTab(ClientTab.entries[index])
                                        } else {
                                            viewModel.selectMasterTab(MasterTab.entries[index])
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                            contentDescription = entry.label
                                        )
                                    },
                                    label = { Text(entry.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(entry.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            SalonTopHeader(
                                currentMode = state.appMode,
                                showModeToggle = state.isMasterUser,
                                onModeSelected = viewModel::requestModeSwitch,
                                onSignOut = {
                                    scope.launch { signOutGoogle(context) }
                                }
                            )

                            Crossfade(
                                targetState = state.appMode to if (state.appMode == AppMode.CLIENT) {
                                    state.clientTab.name
                                } else {
                                    state.masterTab.name
                                },
                                animationSpec = tween(220),
                                label = "main_content_crossfade",
                                modifier = Modifier.weight(1f)
                            ) { (mode, tabName) ->
                                if (mode == AppMode.CLIENT) {
                                    when (ClientTab.valueOf(tabName)) {
                                        ClientTab.HOME -> ClientHomeScreen(
                                            state = state,
                                            onBookNow = { sId, mId -> viewModel.startBooking(sId, mId) },
                                            onOpenCategory = viewModel::openServicesWithCategory,
                                            onSeeAllServices = { viewModel.selectClientTab(ClientTab.SERVICES) },
                                            onSeeAllMasters = { viewModel.selectClientTab(ClientTab.MASTERS) },
                                            onOpenMasterDetail = viewModel::openMasterDetail,
                                            onPreviewPortfolio = viewModel::openPortfolioPreview
                                        )
                                        ClientTab.SERVICES -> ClientServicesScreen(
                                            state = state,
                                            onSearchChange = viewModel::updateServiceSearch,
                                            onCategorySelected = viewModel::selectServiceCategory,
                                            onBookService = { sId -> viewModel.startBooking(preselectedServiceId = sId) }
                                        )
                                        ClientTab.MASTERS -> ClientMastersScreen(
                                            state = state,
                                            onSpecialtySelected = viewModel::selectMasterSpecialty,
                                            onOpenMasterDetail = viewModel::openMasterDetail,
                                            onBookMaster = { mId -> viewModel.startBooking(preselectedMasterId = mId) },
                                            onPreviewPortfolio = viewModel::openPortfolioPreview
                                        )
                                        ClientTab.BOOKINGS -> ClientBookingsScreen(
                                            state = state,
                                            onNewBooking = { viewModel.startBooking() }
                                        )
                                    }
                                } else {
                                    when (MasterTab.valueOf(tabName)) {
                                        MasterTab.SCHEDULE -> MasterScheduleScreen(
                                            state = state,
                                            onSelectMaster = viewModel::selectActiveMasterMode,
                                            onSelectDate = viewModel::selectScheduleDate,
                                            onUpdateStatus = viewModel::updateBookingStatus,
                                            onConfigureHours = viewModel::openWorkHoursSheet
                                        )
                                        MasterTab.SERVICES -> MasterServicesScreen(
                                            state = state,
                                            onAddService = viewModel::openAddService,
                                            onEditService = viewModel::openEditService,
                                            onQuickEditPrice = viewModel::openQuickPriceEditor,
                                            onDeleteService = viewModel::deleteService
                                        )
                                        MasterTab.PORTFOLIO -> MasterPortfolioScreen(
                                            state = state,
                                            onSelectMaster = viewModel::selectActiveMasterMode,
                                            onAddWork = viewModel::openPortfolioAdder,
                                            onDeleteWork = viewModel::deletePortfolioWork,
                                            onPreviewWork = viewModel::openPortfolioPreview
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val detailMaster = state.detailMaster
    if (detailMaster != null) {
        MasterDetailSheet(
            master = detailMaster,
            portfolio = state.portfolioItems.filter { it.masterId == detailMaster.id },
            onDismiss = viewModel::closeMasterDetail,
            onBookMaster = { viewModel.startBooking(preselectedMasterId = detailMaster.id) },
            onPreviewPortfolio = viewModel::openPortfolioPreview
        )
    }

    val draft = state.bookingDraft
    if (draft != null) {
        BookingSheet(
            state = state,
            draft = draft,
            onUpdateDraft = viewModel::updateBookingDraft,
            onDismiss = viewModel::closeBookingSheet,
            onConfirm = viewModel::submitBooking
        )
    }

    val previewItem = state.previewPortfolioItem
    if (previewItem != null) {
        val owner = state.masters.find { it.id == previewItem.masterId }
        PortfolioPreviewDialog(
            item = previewItem,
            master = owner,
            onDismiss = viewModel::closePortfolioPreview,
            onBookMaster = {
                viewModel.closePortfolioPreview()
                viewModel.startBooking(preselectedMasterId = previewItem.masterId)
            }
        )
    }

    val quickPriceSvc = state.quickPriceService
    if (quickPriceSvc != null) {
        QuickPriceDialog(
            service = quickPriceSvc,
            onDismiss = viewModel::closeQuickPriceEditor,
            onSave = { newPrice -> viewModel.saveQuickPrice(quickPriceSvc.id, newPrice) }
        )
    }

    if (state.showServiceEditor) {
        ServiceEditorSheet(
            editingService = state.editingService,
            onDismiss = viewModel::closeServiceEditor,
            onSave = viewModel::saveService,
            onDelete = viewModel::deleteService
        )
    }

    val activeMaster = state.activeMaster
    if (state.showPortfolioAdder && activeMaster != null) {
        PortfolioAddSheet(
            master = activeMaster,
            onDismiss = viewModel::closePortfolioAdder,
            onPublish = { title, cat, priceLabel, uri, fallback ->
                viewModel.addPortfolioWork(activeMaster.id, title, cat, priceLabel, uri, fallback)
            }
        )
    }

    if (state.showWorkHoursSheet && activeMaster != null) {
        val dateIso = state.selectedScheduleDateIso
        WorkHoursSheet(
            master = activeMaster,
            dateIso = dateIso,
            daySchedule = state.getScheduleFor(activeMaster.id, dateIso),
            blockedSlots = state.getBlockedFor(activeMaster.id, dateIso),
            dayBookings = state.bookings.filter {
                it.masterId == activeMaster.id && it.dateIso == dateIso
            },
            onDismiss = viewModel::closeWorkHoursSheet,
            onSaveSchedule = { start, end, dayOff ->
                viewModel.saveDaySchedule(activeMaster.id, dateIso, start, end, dayOff)
            },
            onToggleBlockedSlot = { start ->
                viewModel.toggleBlockedSlot(activeMaster.id, dateIso, start)
            }
        )
    }
}

@Composable
private fun SalonTopHeader(
    currentMode: AppMode,
    showModeToggle: Boolean,
    onModeSelected: (AppMode) -> Unit,
    onSignOut: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                com.example.ui.theme.ChocolatePrimaryDark,
                                com.example.ui.theme.GoldHighlight
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Логотип Коралл Бьюти",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Коралл Бьюти",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Text(
                    text = if (currentMode == AppMode.CLIENT) "Студия красоты" else "Режим мастера",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showModeToggle) {
                ModeTogglePill(
                    currentMode = currentMode,
                    onModeSelected = onModeSelected
                )
            }
            IconButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Выйти из аккаунта",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
