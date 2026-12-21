package com.example.ui.master

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BookingEntity
import com.example.data.BookingStatus
import com.example.data.MasterEntity
import com.example.data.ServiceEntity
import com.example.ui.SalonUiState
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MasterAvatar
import com.example.ui.theme.SuccessMint
import com.example.util.SalonUtils

@Composable
fun MasterScheduleScreen(
    state: SalonUiState,
    onSelectMaster: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onUpdateStatus: (String, BookingStatus) -> Unit,
    onConfigureHours: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMaster = state.activeMaster
    val upcomingDates = remember { SalonUtils.buildUpcomingDates(7) }
    val daySchedule = remember(state.daySchedules, activeMaster?.id, state.selectedScheduleDateIso) {
        activeMaster?.let { state.getScheduleFor(it.id, state.selectedScheduleDateIso) }
    }
    val blockedSlots = remember(state.blockedSlots, activeMaster?.id, state.selectedScheduleDateIso) {
        activeMaster?.let { state.getBlockedFor(it.id, state.selectedScheduleDateIso) } ?: emptyList()
    }
    val isDayOff = daySchedule?.dayOff == true
    val workStart = daySchedule?.startInt ?: SalonUtils.WORK_START_MINUTES
    val workEnd = daySchedule?.endInt ?: SalonUtils.WORK_END_MINUTES

    val dayBookings = remember(state.bookings, activeMaster?.id, state.selectedScheduleDateIso) {
        if (activeMaster == null) emptyList()
        else state.bookings
            .filter { it.masterId == activeMaster.id && it.dateIso == state.selectedScheduleDateIso }
            .sortedBy { it.startMinutes }
    }
    val activeDayBookings = dayBookings.filter { it.status != BookingStatus.CANCELLED.name }
    val expectedRevenue = activeDayBookings.sumOf { booking ->
        state.services.find { it.id == booking.serviceId }?.priceInt ?: 0
    }
    val freeSlots = remember(activeDayBookings, blockedSlots, workStart, workEnd, isDayOff) {
        val occupied = activeDayBookings.map { it.startInt to it.endInt } +
            blockedSlots.map { it.startInt to it.endInt }
        SalonUtils.buildTimeSlots(60, occupied, workStart, workEnd, isDayOff).count { it.isAvailable }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Кабинет мастера",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Расписание записей и загрузка на день",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            MasterSelectorStrip(
                masters = state.masters,
                selectedMasterId = activeMaster?.id,
                onSelectMaster = onSelectMaster
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                upcomingDates.forEach { dateOption ->
                    val selected = state.selectedScheduleDateIso == dateOption.dateIso
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(72.dp)
                            .border(
                                width = 1.dp,
                                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectDate(dateOption.dateIso) }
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
                                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isDayOff) {
                                "Выходной день"
                            } else {
                                "График: ${SalonUtils.formatMinutes(workStart)} – ${SalonUtils.formatMinutes(workEnd)}"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isDayOff) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                isDayOff -> "Запись клиентов закрыта"
                                blockedSlots.isNotEmpty() -> "Закрыто вручную окон: ${blockedSlots.size}"
                                else -> "Можно добавлять часы или закрывать окна"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onConfigureHours,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("configure_work_hours_button")
                    ) {
                        Text("Настроить")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScheduleStatCard(
                    label = "Записей",
                    value = activeDayBookings.size.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                ScheduleStatCard(
                    label = "План выручки",
                    value = SalonUtils.formatPrice(expectedRevenue),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1.3f)
                )
                ScheduleStatCard(
                    label = "Свободно",
                    value = "$freeSlots ок.",
                    accent = SuccessMint,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text(
                text = SalonUtils.formatDateHuman(state.selectedScheduleDateIso),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (dayBookings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.EventAvailable,
                    title = "Свободный день",
                    subtitle = "На выбранную дату у ${activeMaster?.name?.substringBefore(' ') ?: "мастера"} пока нет записей."
                )
            }
        } else {
            items(dayBookings, key = { it.id }) { booking ->
                MasterAppointmentCard(
                    booking = booking,
                    service = state.services.find { it.id == booking.serviceId },
                    onUpdateStatus = { status -> onUpdateStatus(booking.id, status) }
                )
            }
        }
    }
}

@Composable
fun MasterSelectorStrip(
    masters: List<MasterEntity>,
    selectedMasterId: String?,
    onSelectMaster: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        masters.forEach { master ->
            val selected = master.id == selectedMasterId
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .testTag("select_master_mode_${master.id}")
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelectMaster(master.id) }
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MasterAvatar(
                        initials = master.initials,
                        accentHex = master.accentColorHex,
                        size = 36.dp
                    )
                    Column {
                        Text(
                            text = master.name.substringBefore(' '),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (master.specialty == "HAIR") "Волосы" else "Маникюр",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MasterAppointmentCard(
    booking: BookingEntity,
    service: ServiceEntity?,
    onUpdateStatus: (BookingStatus) -> Unit
) {
    val status = runCatching { BookingStatus.valueOf(booking.status) }.getOrDefault(BookingStatus.CONFIRMED)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("master_booking_${booking.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${SalonUtils.formatMinutes(booking.startInt)} – ${SalonUtils.formatMinutes(booking.endInt)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                BookingStatusBadge(statusRaw = booking.status)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = service?.name ?: "Услуга",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = booking.clientName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = booking.clientPhone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (service != null) {
                    Text(
                        text = SalonUtils.formatPrice(service.priceInt),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (status) {
                    BookingStatus.CONFIRMED -> {
                        TextButton(onClick = { onUpdateStatus(BookingStatus.CANCELLED) }) {
                            Text("Отменить", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onUpdateStatus(BookingStatus.COMPLETED) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                            modifier = Modifier.testTag("complete_booking_${booking.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Выполнено")
                        }
                    }
                    BookingStatus.CANCELLED -> {
                        OutlinedButton(
                            onClick = { onUpdateStatus(BookingStatus.CONFIRMED) },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Восстановить")
                        }
                    }
                    BookingStatus.COMPLETED -> {
                        Text(
                            text = "Визит завершён",
                            style = MaterialTheme.typography.labelMedium,
                            color = SuccessMint
                        )
                    }
                }
            }
        }
    }
}
