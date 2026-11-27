package com.example.util

import java.util.Calendar
import java.util.Locale

data class DeliverySlot(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isAsap: Boolean
)

object DeliverySlotHelper {
    private val hoursRegex = Regex("(\\d{1,2})[h:](\\d{2})\\s*-\\s*(\\d{1,2})[h:](\\d{2})")

    fun parseOpeningWindowMinutes(openingHours: String): Pair<Int, Int> {
        val match = hoursRegex.find(openingHours) ?: return (9 * 60) to (22 * 60)
        val openH = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 9
        val openM = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        val closeH = match.groupValues[3].toIntOrNull()?.coerceIn(0, 23) ?: 22
        val closeM = match.groupValues[4].toIntOrNull()?.coerceIn(0, 59) ?: 0
        val openMin = openH * 60 + openM
        val closeMin = closeH * 60 + closeM
        return if (closeMin > openMin) openMin to closeMin else (9 * 60) to (22 * 60)
    }

    fun generateSlots(
        openingHours: String,
        isOpen: Boolean,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<DeliverySlot> {
        val (openMin, closeMin) = parseOpeningWindowMinutes(openingHours)
        val cal = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val slots = mutableListOf<DeliverySlot>()
        if (isOpen) {
            slots += DeliverySlot(
                id = "asap",
                label = "Dès que possible (25-40 min)",
                shortLabel = "Dès que possible",
                isAsap = true
            )
        }

        // Start candidate scheduled slots at least 45 minutes from now (or from restaurant opening)
        val minStart = maxOf(openMin + 30, nowMinutes + 45)
        var roundedStart = ((minStart + 29) / 30) * 30
        var count = 0
        while (roundedStart + 30 <= closeMin && count < 5) {
            val startStr = formatMinutes(roundedStart)
            val endStr = formatMinutes(roundedStart + 30)
            slots += DeliverySlot(
                id = "today_${roundedStart}",
                label = "Aujourd'hui • $startStr - $endStr",
                shortLabel = "$startStr - $endStr",
                isAsap = false
            )
            roundedStart += 30
            count++
        }

        // Tomorrow opening slot so pre-ordering is always available even late at night or while closed
        val tomorrowStart = (openMin + 30).coerceAtMost(closeMin - 30)
        val tomorrowEnd = (tomorrowStart + 30).coerceAtMost(closeMin)
        if (tomorrowEnd > tomorrowStart) {
            val range = "${formatMinutes(tomorrowStart)} - ${formatMinutes(tomorrowEnd)}"
            slots += DeliverySlot(
                id = "tomorrow_${tomorrowStart}",
                label = "Demain dès l'ouverture • $range",
                shortLabel = "Demain $range",
                isAsap = false
            )
        }

        return slots
    }

    private fun formatMinutes(totalMin: Int): String {
        val h = (totalMin / 60).coerceIn(0, 23)
        val m = (totalMin % 60).coerceIn(0, 59)
        return String.format(Locale.FRANCE, "%02dh%02d", h, m)
    }
}
