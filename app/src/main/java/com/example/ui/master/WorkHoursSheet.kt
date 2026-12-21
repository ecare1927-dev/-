package com.example.ui.master

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BookingEntity
import com.example.data.BookingStatus
import com.example.data.MasterBlockedSlotEntity
import com.example.data.MasterDayScheduleEntity
import com.example.data.MasterEntity
import com.example.util.SalonUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkHoursSheet(
    master: MasterEntity,
    dateIso: String,
    daySchedule: MasterDayScheduleEntity?,
    blockedSlots: List<MasterBlockedSlotEntity>,
    dayBookings: List<BookingEntity>,
    onDismiss: () -> Unit,
    onSaveSchedule: (startMinutes: Int, endMinutes: Int, isDayOff: Boolean) -> Unit,
    onToggleBlockedSlot: (startMinutes: Int) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isDayOff by remember(master.id, dateIso, daySchedule) {
        mutableStateOf(daySchedule?.dayOff ?: false)
    }
    var startMinutes by remember(master.id, dateIso, daySchedule) {
        mutableIntStateOf(daySchedule?.startInt ?: SalonUtils.WORK_START_MINUTES)
    }
    var endMinutes by remember(master.id, dateIso, daySchedule) {
        mutableIntStateOf(daySchedule?.endInt ?: SalonUtils.WORK_END_MINUTES)
    }

    val blockedSet = remember(blockedSlots) { blockedSlots.map { it.startInt }.toSet() }
    val activeBookingIntervals = remember(dayBookings) {
        dayBookings.filter { it.status != BookingStatus.CANCELLED.name }
            .map { it.startInt to it.endInt }
    }

    val allSlots = remember(startMinutes, endMinutes) {
        val list = mutableListOf<Int>()
        var t = startMinutes
        while (t < endMinutes) {
            list.add(t)
            t += SalonUtils.SLOT_STEP_MINUTES
        }
        list
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Время работы",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${master.name} • ${SalonUtils.formatDateHuman(dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Выходной день", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Полностью закрывает запись на эту дату",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDayOff,
                            onCheckedChange = { isDayOff = it },
                            modifier = Modifier.testTag("day_off_switch")
                        )
                    }
                }

                if (!isDayOff) {
                    // Выбор начала и конца рабочего дня
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Часы приёма", style = MaterialTheme.typography.titleMedium)
                            TimeStepperRow(
                                label = "Начало работы",
                                minutes = startMinutes,
                                onDecrease = {
                                    if (startMinutes >= 7 * 60 + 30) startMinutes -= 30
                                },
                                onIncrease = {
                                    if (startMinutes + 60 < endMinutes) startMinutes += 30
                                },
                                tagPrefix = "work_start"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            TimeStepperRow(
                                label = "Конец работы",
                                minutes = endMinutes,
                                onDecrease = {
                                    if (endMinutes - 60 > startMinutes) endMinutes -= 30
                                },
                                onIncrease = {
                                    if (endMinutes <= 22 * 60 + 30) endMinutes += 30
                                },
                                tagPrefix = "work_end"
                            )
                        }
                    }

                    // Точечное закрытие и открытие отдельных 30-минутных окон
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Отдельные окна (нажмите, чтобы закрыть или открыть)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Серые — закрыты вручную • Розовые — есть запись клиента",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allSlots.forEach { slotStart ->
                                val isBooked = activeBookingIntervals.any { (bStart, bEnd) ->
                                    SalonUtils.intervalsOverlap(
                                        slotStart,
                                        slotStart + SalonUtils.SLOT_STEP_MINUTES,
                                        bStart,
                                        bEnd
                                    )
                                }
                                val isBlocked = blockedSet.contains(slotStart)
                                val bg = when {
                                    isBooked -> MaterialTheme.colorScheme.secondaryContainer
                                    isBlocked -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val fg = when {
                                    isBooked -> MaterialTheme.colorScheme.secondary
                                    isBlocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Box(
                                    modifier = Modifier
                                        .testTag("toggle_slot_$slotStart")
                                        .height(48.dp)
                                        .width(76.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(bg)
                                        .border(
                                            width = 1.dp,
                                            color = if (isBlocked || isBooked) Color.Transparent
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = !isBooked) {
                                            onToggleBlockedSlot(slotStart)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = SalonUtils.formatMinutes(slotStart),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Button(
                    onClick = {
                        onSaveSchedule(startMinutes, endMinutes, isDayOff)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_work_hours_button")
                ) {
                    Text(if (isDayOff) "Сохранить выходной" else "Сохранить график")
                }
            }
        }
    }
}

@Composable
private fun TimeStepperRow(
    label: String,
    minutes: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onDecrease,
                modifier = Modifier.testTag("${tagPrefix}_minus")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Уменьшить время",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = SalonUtils.formatMinutes(minutes),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            IconButton(
                onClick = onIncrease,
                modifier = Modifier.testTag("${tagPrefix}_plus")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Увеличить время",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
