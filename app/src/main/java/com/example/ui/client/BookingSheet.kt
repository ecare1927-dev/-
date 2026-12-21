package com.example.ui.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BookingStatus
import com.example.ui.BookingDraft
import com.example.ui.SalonUiState
import com.example.ui.components.MasterAvatar
import com.example.util.SalonUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookingSheet(
    state: SalonUiState,
    draft: BookingDraft,
    onUpdateDraft: ((BookingDraft) -> BookingDraft) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedService = state.services.find { it.id == draft.serviceId } ?: state.services.firstOrNull()
    val eligibleMasters = remember(state.masters, selectedService) {
        if (selectedService == null) state.masters
        else state.masters.filter { it.specialty == selectedService.category }.ifEmpty { state.masters }
    }
    val selectedMaster = eligibleMasters.find { it.id == draft.masterId } ?: eligibleMasters.firstOrNull()
    val upcomingDates = remember { SalonUtils.buildUpcomingDates(14) }

    val selectedDaySchedule = remember(state.daySchedules, selectedMaster?.id, draft.dateIso) {
        selectedMaster?.let { state.getScheduleFor(it.id, draft.dateIso) }
    }
    val isDayOff = selectedDaySchedule?.dayOff == true

    val timeSlots = remember(
        state.busySlots,
        state.blockedSlots,
        selectedDaySchedule,
        selectedMaster?.id,
        selectedService?.durationMinutes,
        draft.dateIso
    ) {
        if (selectedMaster == null || selectedService == null) emptyList()
        else {
            val occupiedFromBookings = state.busySlots
                .filter {
                    it.masterId == selectedMaster.id &&
                        it.dateIso == draft.dateIso &&
                        it.status != BookingStatus.CANCELLED.name
                }
                .map { it.startInt to it.endInt }
            val blockedIntervals = state.getBlockedFor(selectedMaster.id, draft.dateIso)
                .map { it.startInt to it.endInt }

            SalonUtils.buildTimeSlots(
                serviceDurationMinutes = selectedService.durationInt,
                occupiedIntervals = occupiedFromBookings + blockedIntervals,
                workStartMinutes = selectedDaySchedule?.startInt ?: SalonUtils.WORK_START_MINUTES,
                workEndMinutes = selectedDaySchedule?.endInt ?: SalonUtils.WORK_END_MINUTES,
                isDayOff = isDayOff
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Онлайн-запись",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Шаг 1: Услуга
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Выберите услугу", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.services.forEach { service ->
                            val selected = service.id == selectedService?.id
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(196.dp)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        val matchingMaster = state.masters.firstOrNull { it.specialty == service.category }
                                        onUpdateDraft { prev ->
                                            prev.copy(
                                                serviceId = service.id,
                                                masterId = if (state.masters.find { it.id == prev.masterId }?.specialty == service.category) {
                                                    prev.masterId
                                                } else {
                                                    matchingMaster?.id
                                                },
                                                startMinutes = null
                                            )
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = service.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.height(40.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = SalonUtils.formatDuration(service.durationInt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = SalonUtils.formatPrice(service.priceInt),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Шаг 2: Мастер
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. Выберите мастера", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        eligibleMasters.forEach { master ->
                            val selected = master.id == selectedMaster?.id
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onUpdateDraft { prev ->
                                            prev.copy(masterId = master.id, startMinutes = null)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MasterAvatar(
                                        initials = master.initials,
                                        accentHex = master.accentColorHex,
                                        size = 40.dp
                                    )
                                    Column {
                                        Text(
                                            text = master.name.substringBefore(' '),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = master.roleTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Шаг 3: Дата
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("3. Дата визита", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        upcomingDates.forEach { dateOption ->
                            val selected = draft.dateIso == dateOption.dateIso
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(74.dp)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onUpdateDraft { prev ->
                                            prev.copy(dateIso = dateOption.dateIso, startMinutes = null)
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (dateOption.isToday) "Сег" else dateOption.dayShort,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = dateOption.dayNumber,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = dateOption.monthShort,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Шаг 4: Свободное время
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4. Свободное время", style = MaterialTheme.typography.titleMedium)
                        val freeCount = timeSlots.count { it.isAvailable }
                        Text(
                            text = "Свободно: $freeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (timeSlots.none { it.isAvailable }) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isDayOff) {
                                    "В этот день мастер не работает. Выберите другую дату или мастера."
                                } else {
                                    "На эту дату все окна заняты. Выберите другой день или мастера."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            timeSlots.forEach { slot ->
                                val selected = draft.startMinutes == slot.startMinutes && slot.isAvailable
                                val bg = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    slot.isAvailable -> MaterialTheme.colorScheme.surface
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                }
                                val fg = when {
                                    selected -> Color.White
                                    slot.isAvailable -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                                Box(
                                    modifier = Modifier
                                        .testTag("time_slot_${slot.startMinutes}")
                                        .height(48.dp)
                                        .width(76.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(bg)
                                        .border(
                                            width = 1.dp,
                                            color = if (selected || !slot.isAvailable) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = slot.isAvailable) {
                                            onUpdateDraft { it.copy(startMinutes = slot.startMinutes) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = slot.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }

                // Шаг 5: Контакты
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("5. Ваши контакты", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = draft.clientName,
                        onValueChange = { v -> onUpdateDraft { it.copy(clientName = v) } },
                        label = { Text("Ваше имя") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("booking_name_input")
                    )
                    OutlinedTextField(
                        value = draft.clientPhone,
                        onValueChange = { v -> onUpdateDraft { it.copy(clientPhone = v) } },
                        label = { Text("Телефон") },
                        placeholder = { Text("+380 (67) 000-00-00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("booking_phone_input")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = selectedService?.let { SalonUtils.formatPrice(it.priceInt) } ?: "—",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = draft.startMinutes?.let {
                            "${SalonUtils.formatDateHuman(draft.dateIso)}, ${SalonUtils.formatMinutes(it)}"
                        } ?: "Выберите время",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                    modifier = Modifier.testTag("booking_confirm_button")
                ) {
                    Text("Подтвердить")
                }
            }
        }
    }
}
