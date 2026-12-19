package com.emathias.bulb.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    /**
     * The same repeat in one canonical form: weekly on just the start's weekday is plain weekly,
     * and specific day [start day] or [last] is the matching monthly mode.
     */
    fun normalized(startDate: LocalDate): Repetition = when (unit) {
        RepeatUnit.WEEK -> copy(
            weekdays = if (weekdays == setOf(startDate.dayOfWeek)) emptySet() else weekdays,
            monthlyMode = MonthlyMode.DAY_OF_MONTH,
            monthDays = emptyList(),
        )

        RepeatUnit.MONTH -> when {
            monthlyMode == MonthlyMode.DAYS_OF_MONTH && monthDays == listOf(startDate.dayOfMonth) ->
                copy(monthlyMode = MonthlyMode.DAY_OF_MONTH, monthDays = emptyList(), weekdays = emptySet())

            monthlyMode == MonthlyMode.DAYS_OF_MONTH && monthDays == listOf(-1) ->
                copy(monthlyMode = MonthlyMode.LAST_DAY, monthDays = emptyList(), weekdays = emptySet())

            monthlyMode != MonthlyMode.DAYS_OF_MONTH -> copy(monthDays = emptyList(), weekdays = emptySet())
            else -> copy(weekdays = emptySet())
        }

        else -> copy(weekdays = emptySet(), monthlyMode = MonthlyMode.DAY_OF_MONTH, monthDays = emptyList())
    }

    companion object {
        private val UNTIL_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

        /**
         * The UI choices that produce [schedule]'s rule, or null when the schedule doesn't repeat
         * or its rule is outside what the editor can express (COUNT, WKST, a monthly weekday that
         * isn't the start date's, and so on). Inverse of [toRrule] for the supported subset.
         */
        fun fromSchedule(schedule: Schedule): Repetition? {
            val rule = schedule.rrule ?: return null
            val parts = mutableMapOf<String, String>()
            for (part in rule.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
                val pieces = part.split('=', limit = 2)
                if (pieces.size != 2) return null
                val key = pieces[0].trim().uppercase(Locale.US)
                if (key !in SUPPORTED_KEYS || key in parts) return null
                parts[key] = pieces[1].trim().uppercase(Locale.US)
            }
            val startDate = schedule.start.toLocalDate()
            val interval = parts["INTERVAL"]?.let { it.toIntOrNull() ?: return null } ?: 1
            if (interval !in 1..99) return null
            val endDate = parts["UNTIL"]?.let { until ->
                if (until.length == 8) {
                    // Date-only UNTIL is a floating date, not an instant.
                    runCatching { LocalDate.parse(until, DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
                } else {
                    schedule.until?.atZone(schedule.start.zone)?.toLocalDate()
                } ?: return null
            }
            val byDay = parts["BYDAY"]?.split(',')?.map { it.trim() }
            val byMonthDay = parts["BYMONTHDAY"]?.split(',')?.map { it.trim().toIntOrNull() ?: return null }
            val byMonth = parts["BYMONTH"]?.split(',')?.map { it.trim().toIntOrNull() ?: return null }

            return when (parts["FREQ"]) {
                "DAILY" -> {
                    if (byDay != null || byMonthDay != null || byMonth != null) return null
                    Repetition(RepeatUnit.DAY, interval, endDate = endDate)
                }

                "WEEKLY" -> {
                    if (byMonthDay != null || byMonth != null) return null
                    val days = byDay?.map { dayOfWeek(it) ?: return null }?.toSet().orEmpty()
                    Repetition(RepeatUnit.WEEK, interval, weekdays = days, endDate = endDate)
                }

                "MONTHLY" -> {
                    if (byMonth != null) return null
                    val mode: MonthlyMode
                    var monthDays = emptyList<Int>()
                    when {
                        byDay != null -> {
                            if (byMonthDay != null || byDay.size != 1) return null
                            val code = byDay[0]
                            val nth = code.dropLast(2).toIntOrNull() ?: return null
                            val startNth = (startDate.dayOfMonth - 1) / 7 + 1
                            if (nth != startNth || dayOfWeek(code.takeLast(2)) != startDate.dayOfWeek) {
                                return null
                            }
                            mode = MonthlyMode.NTH_WEEKDAY
                        }

                        byMonthDay == null || byMonthDay == listOf(startDate.dayOfMonth) ->
                            mode = MonthlyMode.DAY_OF_MONTH

                        byMonthDay == listOf(-1) -> mode = MonthlyMode.LAST_DAY

                        else -> {
                            if (byMonthDay.any { it != -1 && it !in 1..31 }) return null
                            mode = MonthlyMode.DAYS_OF_MONTH
                            monthDays = byMonthDay.distinct().sortedBy { if (it < 0) 100 else it }
                        }
                    }
                    Repetition(
                        RepeatUnit.MONTH, interval,
                        monthlyMode = mode, monthDays = monthDays, endDate = endDate,
                    )
                }

                "YEARLY" -> {
                    if (byDay != null) return null
                    // Only "same date as the start" can be edited; BYMONTH/BYMONTHDAY must match it.
                    if (byMonth != null && byMonth != listOf(startDate.monthValue)) return null
                    if (byMonthDay != null && (byMonth == null || byMonthDay != listOf(startDate.dayOfMonth))) {
                        return null
                    }
                    Repetition(RepeatUnit.YEAR, interval, endDate = endDate)
                }

                else -> null
            }
        }

        /** Month days as the editor's text field shows them, e.g. "3, 5, last". */
        fun formatMonthDays(days: List<Int>): String =
            days.joinToString(", ") { if (it == -1) "last" else it.toString() }

        private val SUPPORTED_KEYS = setOf("FREQ", "INTERVAL", "BYDAY", "BYMONTHDAY", "BYMONTH", "UNTIL")

        private fun dayOfWeek(code: String): DayOfWeek? =
            DayOfWeek.values().firstOrNull { it.code() == code }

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
