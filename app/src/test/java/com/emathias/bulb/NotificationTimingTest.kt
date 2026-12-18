package com.emathias.bulb

import com.emathias.bulb.notification.NotificationHelper
import com.emathias.bulb.notification.NotificationScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationTimingTest {
    private val zone = ZoneId.of("America/New_York")

    @Test
    fun delayBeforeReminderTimeIsSameDay() {
        val now = ZonedDateTime.of(2026, 10, 19, 6, 0, 0, 0, zone)
        assertEquals(Duration.ofHours(2), NotificationScheduler.delayUntilNext(LocalTime.of(8, 0), now))
    }

    @Test
    fun delayAfterReminderTimeIsNextDay() {
        val now = ZonedDateTime.of(2026, 10, 19, 9, 0, 0, 0, zone)
        assertEquals(Duration.ofHours(23), NotificationScheduler.delayUntilNext(LocalTime.of(8, 0), now))
    }

    @Test
    fun processingRunsJustAfterMidnight() {
        assertEquals(LocalTime.of(0, 1), NotificationScheduler.PROCESSING_TIME)
    }

    @Test
    fun processingDelayAfterMidnightIsUntilNextDay() {
        val now = ZonedDateTime.of(2026, 10, 19, 0, 2, 0, 0, zone)
        assertEquals(
            Duration.ofHours(23).plusMinutes(59),
            NotificationScheduler.delayUntilNext(NotificationScheduler.PROCESSING_TIME, now),
        )
    }

    @Test
    fun summaryTextWithoutOverdue() {
        assertEquals("You have 1 open to-do", NotificationHelper.summaryText(1, 0))
    }

    @Test
    fun summaryTextWithOverdue() {
        assertEquals("You have 3 open to-dos (2 overdue)", NotificationHelper.summaryText(3, 2))
    }
}
