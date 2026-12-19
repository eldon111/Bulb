package com.emathias.bulb.model

import com.emathias.bulb.db.entities.ScheduledItem
import com.emathias.bulb.util.RecurrenceFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleTest {

    private val zone = ZoneId.of("America/New_York")

    // Monday, Jan 1 2024, 9:00 AM
    private val start = ZonedDateTime.of(LocalDateTime.of(2024, 1, 1, 9, 0), zone)

    private fun schedule(rrule: String?) = Schedule(start, rrule)

    private fun at(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 0) =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min), zone).toInstant()

    @Test
    fun serializeAndParse_roundTrips() {
        val original = schedule("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20271231T235959Z")
        val text = original.serialize()
        assertEquals(
            "DTSTART;TZID=America/New_York:20240101T090000\n" +
                "RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20271231T235959Z",
            text
        )
        assertEquals(original, Schedule.parse(text))
    }

    @Test
    fun serializeAndParse_roundTripsZoneIdsContainingColons() {
        listOf("+05:30", "GMT+05:30").forEach { zoneId ->
            val original = Schedule(
                ZonedDateTime.of(LocalDateTime.of(2024, 1, 1, 9, 0), ZoneId.of(zoneId))
            )
            assertEquals(original, Schedule.parse(original.serialize()))
        }
    }

    @Test
    fun parse_oneTimeAndInvalid() {
        val once = Schedule.parse("DTSTART;TZID=America/New_York:20240101T090000")
        assertNotNull(once)
        assertFalse(once!!.repeats)
        assertNull(Schedule.parse("garbage"))
        assertNull(Schedule.parse("DTSTART;TZID=America/New_York:20240101T090000\nRRULE:NOPE"))
    }

    @Test
    fun nextOccurrence_everyOtherWeek() {
        val s = schedule("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO")
        assertEquals(at(2024, 1, 15), s.nextOccurrence(at(2024, 1, 1)))
        assertEquals(at(2024, 1, 15), s.nextOccurrence(at(2024, 1, 10)))
        assertEquals(at(2024, 1, 29), s.nextOccurrence(at(2024, 1, 15)))
    }

    @Test
    fun nextOccurrence_beforeStartDoesNotFastForward() {
        val s = schedule("FREQ=DAILY")
        assertEquals(start.toInstant(), s.nextOccurrence(Instant.MIN))
    }

    @Test
    fun firstOccurrence_usesFirstOccurrenceGeneratedByRule() {
        val saturday = ZonedDateTime.of(LocalDateTime.of(2024, 1, 6, 9, 0), zone)
        val s = Schedule(saturday, "FREQ=WEEKLY;BYDAY=MO;COUNT=1")

        assertEquals(at(2024, 1, 8), s.firstOccurrence)
        assertEquals(at(2024, 1, 8), s.nextOccurrence(Instant.MIN))
        assertNull(s.nextOccurrence(at(2024, 1, 8)))
        assertEquals(
            saturday.toInstant(),
            ScheduledItem(title = "Test", description = "Test", schedule = s).startsAt
        )
    }

    @Test
    fun nextOccurrence_everyOtherMonth() {
        val s = schedule("FREQ=MONTHLY;INTERVAL=2")
        assertEquals(at(2024, 3, 1), s.nextOccurrence(at(2024, 1, 1)))
        assertEquals(at(2024, 5, 1), s.nextOccurrence(at(2024, 3, 1)))
    }

    @Test
    fun nextOccurrence_nthWeekdayOfMonth() {
        val s = schedule("FREQ=MONTHLY;BYDAY=2TU")
        assertEquals(at(2024, 1, 9), s.nextOccurrence(at(2024, 1, 1)).also { /* second Tuesday */ })
    }

    @Test
    fun nextOccurrence_respectsDstWallClockTime() {
        val s = schedule("FREQ=DAILY")
        // Mar 10 2024 is the US spring-forward day; 9 AM local stays 9 AM local.
        assertEquals(at(2024, 3, 10), s.nextOccurrence(at(2024, 3, 9)))
    }

    @Test
    fun nextOccurrence_respectsCountAndUntil() {
        val counted = schedule("FREQ=DAILY;COUNT=3")
        assertEquals(at(2024, 1, 3), counted.nextOccurrence(at(2024, 1, 2)))
        assertNull(counted.nextOccurrence(at(2024, 1, 3)))

        val until = schedule("FREQ=DAILY;UNTIL=20240102T235959Z")
        assertEquals(at(2024, 1, 2), until.nextOccurrence(at(2024, 1, 1)))
        assertNull(until.nextOccurrence(at(2024, 1, 2)))
        assertTrue(until.until != null)
    }

    @Test
    fun nextOccurrence_oneTime() {
        val s = schedule(null)
        assertEquals(start.toInstant(), s.nextOccurrence(at(2023, 12, 31)))
        assertNull(s.nextOccurrence(start.toInstant()))
    }

    @Test
    fun withEndDate_replacesAndRemovesUntilWithoutChangingOtherParts() {
        val original = schedule("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20271231T235959Z")

        val updated = original.withEndDate(
            LocalDate.of(2028, 1, 2),
            zone,
        )
        assertEquals(
            "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20280103T045959Z",
            updated.rrule
        )

        assertEquals(
            "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO",
            updated.withEndDate(null).rrule
        )
        assertEquals(original.start, updated.start)
    }

    @Test
    fun formatter_describesSupportedRules() {
        fun d(rule: String?) = RecurrenceFormatter.describe(schedule(rule))
        assertEquals("Once on Jan 1, 2024", d(null))
        assertEquals("Every day", d("FREQ=DAILY"))
        assertEquals("Every 3 days", d("FREQ=DAILY;INTERVAL=3"))
        assertEquals("Every other week on Monday, Wednesday", d("FREQ=WEEKLY;INTERVAL=2;BYDAY=WE,MO"))
        assertEquals("Every weekday", d("FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR"))
        assertEquals("Every other month on day 15", d("FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=15"))
        assertEquals("Every month on days 1 and 15", d("FREQ=MONTHLY;BYMONTHDAY=1,15"))
        assertEquals("Every month on days 3, 5, and last day", d("FREQ=MONTHLY;BYMONTHDAY=3,5,-1"))
        assertEquals("Every month on the last day", d("FREQ=MONTHLY;BYMONTHDAY=-1"))
        assertEquals("Every month on the second Tuesday", d("FREQ=MONTHLY;BYDAY=2TU"))
        assertEquals("Every month on the last Friday", d("FREQ=MONTHLY;BYDAY=-1FR"))
        assertEquals("Every year on March 5", d("FREQ=YEARLY;BYMONTH=3;BYMONTHDAY=5"))
        assertEquals("Every year on February 29", d("FREQ=YEARLY;BYMONTH=2;BYMONTHDAY=29"))
        assertEquals("Every week on Monday, 10 times", d("FREQ=WEEKLY;BYDAY=MO;COUNT=10"))
        assertEquals(
            "Every week on Monday, until Dec 31, 2027",
            d("FREQ=WEEKLY;BYDAY=MO;UNTIL=20271231T235959Z")
        )
        assertEquals(
            "Every week on Monday",
            RecurrenceFormatter.describe(
                schedule("FREQ=WEEKLY;BYDAY=MO;UNTIL=20271231T235959Z"),
                includeUntil = false,
            )
        )
    }

    @Test
    fun formatter_fallsBackToCustom() {
        fun d(rule: String) = RecurrenceFormatter.describe(schedule(rule))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=HOURLY"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=MONTHLY;BYDAY=MO,TU;BYSETPOS=-1"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=YEARLY;RSCALE=ISLAMIC-CIVIL"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=YEARLY;SKIP=BACKWARD"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=YEARLY;SKIP=FORWARD"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=YEARLY;BYMONTHDAY=15"))
        assertEquals(RecurrenceFormatter.CUSTOM, d("FREQ=YEARLY;BYMONTH=2;BYMONTHDAY=31"))
        assertEquals(
            "Every year on January 1",
            d("FREQ=YEARLY;RSCALE=GREGORIAN;SKIP=OMIT")
        )
    }

    @Test
    fun editingRepeatSetsRescheduledAtOnlyWhenTheRuleChanges() {
        val now = Instant.parse("2026-12-18T20:00:00Z")
        val item = ScheduledItem(
            title = "Filter",
            description = "",
            schedule = Schedule(ZonedDateTime.of(2026, 1, 15, 0, 0, 0, 0, zone), "FREQ=MONTHLY;BYMONTHDAY=15"),
        )

        val endOnly = item.edited("Filter", "", LocalDate.of(2027, 6, 1), null, now)
        assertNull(endOnly.rescheduledAt)
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=15", endOnly.schedule.repeatRule)
        assertNotNull(endOnly.expiration)

        val sameRule = item.edited("Filter", "", null, Repetition(RepeatUnit.MONTH), now)
        assertNull(sameRule.rescheduledAt)

        val changed = item.edited("Filter", "", null, Repetition(RepeatUnit.MONTH, 3), now)
        assertEquals(now, changed.rescheduledAt)
        // Still anchored to the original start date: day 15, every 3 months.
        assertEquals("FREQ=MONTHLY;INTERVAL=3;BYMONTHDAY=15", changed.schedule.rrule)
        assertEquals(item.schedule.start, changed.schedule.start)

        val oneTime = item.copy(schedule = Schedule(item.schedule.start))
        val nowRepeats = oneTime.edited("Filter", "", null, Repetition(RepeatUnit.WEEK), now)
        assertEquals(now, nowRepeats.rescheduledAt)
        assertTrue(nowRepeats.repeats)
    }

    @Test
    fun repeatsSameAs_comparesMeaningNotRuleText() {
        // Jan 15 2024 is a Monday.
        val start = ZonedDateTime.of(2024, 1, 15, 0, 0, 0, 0, zone)
        fun s(rule: String?) = Schedule(start, rule)

        assertTrue(s("FREQ=WEEKLY").repeatsSameAs(s("FREQ=WEEKLY;BYDAY=MO")))
        assertTrue(s("FREQ=MONTHLY").repeatsSameAs(s("FREQ=MONTHLY;BYMONTHDAY=15")))
        assertTrue(s("FREQ=DAILY").repeatsSameAs(s("FREQ=DAILY;UNTIL=20250101T000000Z")))
        assertFalse(s("FREQ=WEEKLY").repeatsSameAs(s("FREQ=WEEKLY;BYDAY=TU")))
        assertFalse(s("FREQ=MONTHLY").repeatsSameAs(s("FREQ=MONTHLY;INTERVAL=2")))
        assertFalse(s(null).repeatsSameAs(s("FREQ=DAILY")))
        assertTrue(s(null).repeatsSameAs(s(null)))
        assertFalse(s("FREQ=WEEKLY").repeatsSameAs(s("FREQ=WEEKLY;COUNT=400")))
        assertTrue(s("FREQ=MONTHLY;BYMONTHDAY=-1").repeatsSameAs(s("FREQ=MONTHLY;BYMONTHDAY=-1;UNTIL=20300101T000000Z")))
        // Rules outside the editor's subset only match by text: they could diverge later.
        assertFalse(
            s("FREQ=DAILY").repeatsSameAs(
                s("FREQ=YEARLY;BYYEARDAY=" + (1..365).joinToString(","))
            )
        )
    }

    @Test
    fun editingToAnEquivalentRepeatKeepsRescheduledAt() {
        val now = Instant.parse("2026-12-18T20:00:00Z")
        val item = ScheduledItem(
            title = "Trash",
            description = "",
            // Monday start, plain weekly rule.
            schedule = Schedule(ZonedDateTime.of(2024, 1, 15, 0, 0, 0, 0, zone), "FREQ=WEEKLY"),
        )
        val sameDays = item.edited(
            "Trash", "", null,
            Repetition(RepeatUnit.WEEK, weekdays = setOf(java.time.DayOfWeek.MONDAY)), now,
        )
        assertNull(sameDays.rescheduledAt)
    }

    @Test
    fun ruleWithNoDates_isDetectedAndDoesNotThrow() {
        // Monday start, Fridays only, ending that Wednesday: no dates at all.
        val start = ZonedDateTime.of(2026, 12, 21, 0, 0, 0, 0, zone)
        val empty = Schedule(start, "FREQ=WEEKLY;BYDAY=FR;UNTIL=20261224T045959Z")
        assertFalse(empty.hasOccurrences)
        assertEquals(start.toInstant(), empty.firstOccurrence)

        assertTrue(Schedule(start, "FREQ=WEEKLY;BYDAY=FR").hasOccurrences)
        assertTrue(Schedule(start).hasOccurrences)
    }
}
