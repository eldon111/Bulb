package com.emathias.bulb.model

import org.junit.Assert.assertEquals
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
}
