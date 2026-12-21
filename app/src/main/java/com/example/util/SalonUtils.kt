package com.example.util

import java.util.Calendar
import java.util.Locale

data class DateOption(
    val dateIso: String,
    val dayShort: String,
    val dayNumber: String,
    val monthShort: String,
    val isToday: Boolean
)

data class TimeSlotOption(
    val startMinutes: Int,
    val label: String,
    val isAvailable: Boolean
)

object SalonUtils {
    private val ruDays = arrayOf("Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
    private val ruMonthsShort = arrayOf(
        "янв", "фев", "мар", "апр", "май", "июн",
        "июл", "авг", "сен", "окт", "ноя", "дек"
    )
    private val ruMonthsGenitive = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    const val WORK_START_MINUTES = 9 * 60 // 09:00
    const val WORK_END_MINUTES = 20 * 60  // 20:00
    const val SLOT_STEP_MINUTES = 30

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(cal)
    }

    fun offsetDateIso(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return formatIso(cal)
    }

    fun buildUpcomingDates(daysCount: Int = 14): List<DateOption> {
        val cal = Calendar.getInstance()
        return List(daysCount) { index ->
            val iso = formatIso(cal)
            val option = DateOption(
                dateIso = iso,
                dayShort = if (index == 0) "Сегодня" else ruDays[cal.get(Calendar.DAY_OF_WEEK) - 1],
                dayNumber = cal.get(Calendar.DAY_OF_MONTH).toString(),
                monthShort = ruMonthsShort[cal.get(Calendar.MONTH)],
                isToday = index == 0
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            option
        }
    }

    fun formatDateHuman(dateIso: String): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val year = parts[0].toIntOrNull() ?: return dateIso
        val month = (parts[1].toIntOrNull() ?: return dateIso) - 1
        val day = parts[2].toIntOrNull() ?: return dateIso
        if (month !in 0..11) return dateIso

        val today = todayIso()
        val tomorrow = offsetDateIso(1)
        return when (dateIso) {
            today -> "Сегодня, $day ${ruMonthsGenitive[month]}"
            tomorrow -> "Завтра, $day ${ruMonthsGenitive[month]}"
            else -> {
                val cal = Calendar.getInstance().apply { set(year, month, day) }
                val weekday = ruDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
                "$weekday, $day ${ruMonthsGenitive[month]}"
            }
        }
    }

    fun formatMinutes(totalMinutes: Int): String {
        val hours = (totalMinutes / 60).coerceIn(0, 23)
        val minutes = (totalMinutes % 60).coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", hours, minutes)
    }

    fun formatDuration(durationMinutes: Int): String {
        val hours = durationMinutes / 60
        val mins = durationMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "$hours ч $mins мин"
            hours > 0 -> "$hours ч"
            else -> "$mins мин"
        }
    }

    fun formatPrice(priceRub: Int): String {
        val raw = priceRub.toString()
        val formatted = buildString {
            raw.reversed().forEachIndexed { index, ch ->
                if (index > 0 && index % 3 == 0) append(' ')
                append(ch)
            }
        }.reversed()
        return "$formatted ₴"
    }

    fun intervalsOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean {
        return startA < endB && startB < endA
    }

    fun buildTimeSlots(
        serviceDurationMinutes: Int,
        occupiedIntervals: List<Pair<Int, Int>>,
        workStartMinutes: Int = WORK_START_MINUTES,
        workEndMinutes: Int = WORK_END_MINUTES,
        isDayOff: Boolean = false
    ): List<TimeSlotOption> {
        if (isDayOff || workEndMinutes <= workStartMinutes) return emptyList()
        val slots = mutableListOf<TimeSlotOption>()
        var current = workStartMinutes
        while (current + serviceDurationMinutes <= workEndMinutes) {
            val end = current + serviceDurationMinutes
            val conflicts = occupiedIntervals.any { (occStart, occEnd) ->
                intervalsOverlap(current, end, occStart, occEnd)
            }
            slots.add(
                TimeSlotOption(
                    startMinutes = current,
                    label = formatMinutes(current),
                    isAvailable = !conflicts
                )
            )
            current += SLOT_STEP_MINUTES
        }
        return slots
    }

    private fun formatIso(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }
}
