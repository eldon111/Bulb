package com.emathias.bulb.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class RepetitionTest {
    private val start = LocalDate.of(2026, 10, 14) // second Wednesday

    @Test
    fun dailyEveryOtherDay() {
        assertEquals("FREQ=DAILY;INTERVAL=2", Repetition(RepeatUnit.DAY, 2).toRrule(start))
    }

    @Test
    fun weeklyWithDays() {
        val rule = Repetition(RepeatUnit.WEEK, weekdays = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)).toRrule(start)
        assertEquals("FREQ=WEEKLY;BYDAY=MO,FR", rule)
    }

    @Test
    fun monthlyModes() {
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=14", Repetition(RepeatUnit.MONTH).toRrule(start))
        assertEquals(
            "FREQ=MONTHLY;BYDAY=2WE",
            Repetition(RepeatUnit.MONTH, monthlyMode = MonthlyMode.NTH_WEEKDAY).toRrule(start),
        )
        assertEquals(
            "FREQ=MONTHLY;BYMONTHDAY=-1",
            Repetition(RepeatUnit.MONTH, monthlyMode = MonthlyMode.LAST_DAY).toRrule(start),
        )
    }

    @Test
    fun monthlySpecificDays() {
        assertEquals(listOf(3, 5, 6, 7, 8, 26, -1), Repetition.parseMonthDays("26, 3,5-8,last,3"))
        assertEquals(null, Repetition.parseMonthDays("0,40"))
        assertEquals(null, Repetition.parseMonthDays("8-5"))
        assertEquals(
            "FREQ=MONTHLY;BYMONTHDAY=1,15,-1",
            Repetition(RepeatUnit.MONTH, monthlyMode = MonthlyMode.DAYS_OF_MONTH, monthDays = listOf(1, 15, -1))
                .toRrule(start),
        )
    }

    @Test
    fun endDateAndValidity() {
        val rule = Repetition(RepeatUnit.YEAR, endDate = LocalDate.of(2030, 1, 1)).toRrule(start, ZoneOffset.UTC)
        assertEquals("FREQ=YEARLY;UNTIL=20300101T235959Z", rule)
        assertTrue(Schedule.isValidRule(rule))
    }

    private val zone = java.time.ZoneId.of("America/Chicago")

    private fun scheduleFor(rule: String?) = Schedule(start.atStartOfDay(zone), rule)

    @Test
    fun fromScheduleRoundTripsEveryEditorChoice() {
        val choices = listOf(
            Repetition(RepeatUnit.DAY, 3),
            Repetition(RepeatUnit.WEEK),
            Repetition(RepeatUnit.WEEK, 2, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            Repetition(RepeatUnit.MONTH),
            Repetition(RepeatUnit.MONTH, 2, monthlyMode = MonthlyMode.NTH_WEEKDAY),
            Repetition(RepeatUnit.MONTH, monthlyMode = MonthlyMode.LAST_DAY),
            Repetition(RepeatUnit.MONTH, monthlyMode = MonthlyMode.DAYS_OF_MONTH, monthDays = listOf(1, 15, -1)),
            Repetition(RepeatUnit.YEAR, endDate = LocalDate.of(2030, 6, 30)),
            Repetition(RepeatUnit.WEEK, weekdays = setOf(DayOfWeek.TUESDAY), endDate = LocalDate.of(2027, 1, 5)),
        )
        for (choice in choices) {
            val schedule = scheduleFor(choice.toRrule(start, zone))
            assertEquals(choice.toString(), choice, Repetition.fromSchedule(schedule))
        }
    }

    @Test
    fun fromScheduleReadsEquivalentRulesWrittenElsewhere() {
        assertEquals(Repetition(RepeatUnit.MONTH), Repetition.fromSchedule(scheduleFor("FREQ=MONTHLY")))
        assertEquals(
            Repetition(RepeatUnit.WEEK, weekdays = setOf(DayOfWeek.MONDAY)),
            Repetition.fromSchedule(scheduleFor("byday=MO;freq=weekly")),
        )
        assertEquals(
            Repetition(RepeatUnit.YEAR),
            Repetition.fromSchedule(scheduleFor("FREQ=YEARLY;BYMONTH=10;BYMONTHDAY=14")),
        )
        assertEquals(
            Repetition(RepeatUnit.DAY, endDate = LocalDate.of(2027, 3, 1)),
            Repetition.fromSchedule(scheduleFor("FREQ=DAILY;UNTIL=20270301")),
        )
    }

    @Test
    fun fromScheduleRejectsWhatTheEditorCannotShow() {
        assertNull(Repetition.fromSchedule(scheduleFor(null)))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=DAILY;COUNT=5")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=MONTHLY;BYDAY=-1FR")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=MONTHLY;BYDAY=1WE")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=YEARLY;BYMONTH=3")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=WEEKLY;WKST=SU;INTERVAL=2")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=HOURLY")))
        assertNull(Repetition.fromSchedule(scheduleFor("FREQ=DAILY;BYDAY=MO")))
    }

    @Test
    fun formatMonthDaysMatchesParse() {
        val days = listOf(3, 5, 26, -1)
        assertEquals("3, 5, 26, last", Repetition.formatMonthDays(days))
        assertEquals(days, Repetition.parseMonthDays(Repetition.formatMonthDays(days)))
    }
}
