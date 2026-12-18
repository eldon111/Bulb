package com.emathias.bulb.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

enum class RepeatUnit(val label: String) { DAY("day"), WEEK("week"), MONTH("month"), YEAR("year") }

enum class MonthlyMode { DAY_OF_MONTH, NTH_WEEKDAY, LAST_DAY, DAYS_OF_MONTH }

/**
 * The repetition choices offered by the UI. Converts to the RRULE subset the app supports
 * (see RecurrenceFormatter): DAILY/WEEKLY/MONTHLY/YEARLY with INTERVAL, BYDAY, BYMONTHDAY, UNTIL.
 */
data class Repetition(
    val unit: RepeatUnit = RepeatUnit.DAY,
    val interval: Int = 1,
    /** Weekly only; empty means the weekday of the start date. */
    val weekdays: Set<DayOfWeek> = emptySet(),
    val monthlyMode: MonthlyMode = MonthlyMode.DAY_OF_MONTH,
    /** Monthly [MonthlyMode.DAYS_OF_MONTH] only; days 1..31, or -1 for the last day. */
    val monthDays: List<Int> = emptyList(),
    val endDate: LocalDate? = null,
) {
    fun toRrule(startDate: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
        val parts = mutableListOf<String>()
        parts += "FREQ=" + when (unit) {
            RepeatUnit.DAY -> "DAILY"
            RepeatUnit.WEEK -> "WEEKLY"
            RepeatUnit.MONTH -> "MONTHLY"
            RepeatUnit.YEAR -> "YEARLY"
        }
        if (interval > 1) parts += "INTERVAL=$interval"
        when (unit) {
            RepeatUnit.WEEK -> if (weekdays.isNotEmpty()) {
                parts += "BYDAY=" + weekdays.sorted().joinToString(",") { it.code() }
            }

            RepeatUnit.MONTH -> when (monthlyMode) {
                MonthlyMode.DAY_OF_MONTH -> parts += "BYMONTHDAY=${startDate.dayOfMonth}"
                MonthlyMode.NTH_WEEKDAY -> {
                    val nth = (startDate.dayOfMonth - 1) / 7 + 1
                    parts += "BYDAY=$nth${startDate.dayOfWeek.code()}"
                }

                MonthlyMode.LAST_DAY -> parts += "BYMONTHDAY=-1"
                MonthlyMode.DAYS_OF_MONTH ->
                    parts += "BYMONTHDAY=" + monthDays.ifEmpty { listOf(startDate.dayOfMonth) }.joinToString(",")
            }

            else -> Unit
        }
        endDate?.let {
            val endOfDay = it.plusDays(1).atStartOfDay(zone).minusSeconds(1).withZoneSameInstant(ZoneOffset.UTC)
            parts += "UNTIL=" + endOfDay.format(UNTIL_FORMAT)
        }
        return parts.joinToString(";")
    }

    companion object {
        private val UNTIL_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

        /**
         * Parses text like "3,5-8,26,last" into sorted distinct days (1..31, -1 for last day).
         * Returns null if the text is empty or invalid.
         */
        fun parseMonthDays(text: String): List<Int>? {
            val days = sortedSetOf<Int>(compareBy { if (it < 0) 100 else it })
            for (token in text.split(',').map { it.trim().lowercase() }) {
                when {
                    token == "last" || token == "l" -> days += -1
                    token.contains('-') -> {
                        val (a, b) = token.split('-', limit = 2).map { it.trim().toIntOrNull() ?: return null }
                        if (a !in 1..31 || b !in a..31) return null
                        days += (a..b)
                    }
                    else -> days += token.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
                }
            }
            return days.toList().takeIf { it.isNotEmpty() }
        }

        /** Label such as "second Tuesday" for the start date. */
        fun nthWeekdayLabel(date: LocalDate): String {
            val nth = (date.dayOfMonth - 1) / 7 + 1
            val ordinal = listOf("first", "second", "third", "fourth", "fifth")[nth - 1]
            return "$ordinal ${date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.US)}"
        }

        private fun DayOfWeek.code() = name.take(2)
    }
}
