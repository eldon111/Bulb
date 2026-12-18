package com.emathias.bulb.service

import com.emathias.bulb.db.dao.FakeScheduledItemDao
import com.emathias.bulb.db.dao.FakeScheduledItemHistoryDao
import com.emathias.bulb.db.dao.FakeTodoItemDao
import com.emathias.bulb.db.entities.ScheduledItem
import com.emathias.bulb.model.Schedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

class ScheduledItemProcessorTest {

    private val now: Instant = Instant.now().truncatedTo(ChronoUnit.SECONDS)

    // Daily item whose most recent occurrence was one hour ago and next one is ~23 hours away.
    private val start: Instant = now.minus(3, ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS)
    private val mostRecentOccurrence: Instant = now.minus(1, ChronoUnit.HOURS)

    private val dailyItem = ScheduledItem(
        id = Random.nextLong(),
        title = "daily item",
        description = "daily item",
        schedule = Schedule.of(start, "FREQ=DAILY")!!,
    )

    private lateinit var processor: ScheduledItemProcessor

    @Before
    fun before() {
        FakeTodoItemDao.map.clear()
        FakeScheduledItemHistoryDao.map.clear()
        processor = ScheduledItemProcessor(
            FakeScheduledItemDao,
            FakeScheduledItemHistoryDao,
            FakeTodoItemDao
        )
    }

    @Test
    fun itFindsNextProcessTime() {
        val cutoff = mostRecentOccurrence.minus(2, ChronoUnit.HOURS)
        val result = processor.findNextProcessTime(dailyItem, cutoff, cutoff)

        Assert.assertEquals(mostRecentOccurrence, result)
    }

    @Test
    fun itFindsNextProcessTimeUsingMoreRecentProcessTime() {
        val result = processor.findNextProcessTime(
            dailyItem,
            now.minus(10, ChronoUnit.DAYS),
            mostRecentOccurrence.minus(1, ChronoUnit.DAYS).plusSeconds(1),
        )

        Assert.assertEquals(mostRecentOccurrence, result)
    }

    @Test
    fun itFindsNextProcessTimeUsingMoreRecentSince() {
        val since = mostRecentOccurrence.minus(1, ChronoUnit.DAYS).plusSeconds(1)
        val result = processor.findNextProcessTime(
            dailyItem,
            since,
            now.minus(10, ChronoUnit.DAYS),
        )

        Assert.assertEquals(mostRecentOccurrence, result)
    }

    @Test
    fun itDoesNotFindProcessTimeIfAlreadyProcessedRecently() {
        val result = processor.findNextProcessTime(
            dailyItem,
            now.minus(3, ChronoUnit.DAYS),
            mostRecentOccurrence,
        )

        Assert.assertNull(result)
    }

    @Test
    fun itDoesNotFindProcessTimeIfCutoffIsTooRecent() {
        val result = processor.findNextProcessTime(dailyItem, now, mostRecentOccurrence.minusSeconds(5))

        Assert.assertNull(result)
    }

    @Test
    fun itDoesNotFindProcessTimeAfterUntil() {
        val item = dailyItem.copy(
            schedule = Schedule.of(
                start,
                "FREQ=DAILY;UNTIL=" + java.time.format.DateTimeFormatter
                    .ofPattern("yyyyMMdd'T'HHmmss'Z'")
                    .withZone(java.time.ZoneOffset.UTC)
                    .format(mostRecentOccurrence.minus(1, ChronoUnit.HOURS)),
            )!!
        )
        val result = processor.findNextProcessTime(
            item,
            mostRecentOccurrence.minusSeconds(60),
            mostRecentOccurrence.minusSeconds(60),
        )

        Assert.assertNull(result)
    }

    @Test
    fun itCreatesOneTodoForMostRecentOccurrenceOnly() = runBlocking {
        processor.process(dailyItem, Instant.MIN, null)

        val todos = FakeTodoItemDao.map.values.toList()
        Assert.assertEquals(1, todos.size)
        Assert.assertEquals(dailyItem.id, todos[0].scheduledItemId)
        Assert.assertEquals(dailyItem.title, todos[0].title)
        Assert.assertEquals(
            mostRecentOccurrence.atZone(ZoneId.systemDefault()).toLocalDate(),
            todos[0].dueDate,
        )
    }

    @Test
    fun itDoesNotCreateSecondTodoWhileOneIsOpen() = runBlocking {
        processor.process(dailyItem, Instant.MIN, null)
        processor.process(dailyItem, Instant.MIN, null)

        Assert.assertEquals(1, FakeTodoItemDao.map.size)
    }

    @Test
    fun itCreatesNewTodoAfterCompletion() = runBlocking {
        processor.process(dailyItem, Instant.MIN, null)
        val first = FakeTodoItemDao.map.values.single()
        FakeTodoItemDao.update(first.copy(completedAt = now))

        // A later occurrence becomes due after the previous one was handled.
        processor.process(dailyItem, Instant.MIN, mostRecentOccurrence.minus(1, ChronoUnit.DAYS))

        Assert.assertEquals(2, FakeTodoItemDao.map.size)
        Assert.assertEquals(1, FakeTodoItemDao.countOpen())
    }

    @Test
    fun itDoesNotProcessArchivedItems() = runBlocking {
        FakeScheduledItemDao.insert(dailyItem.copy(archivedAt = now))

        processor.processAll()

        Assert.assertTrue(FakeTodoItemDao.map.isEmpty())
    }

    @Test
    fun itSkipsOccurrencesBeforeTheDayTheRepeatChanged() = runBlocking {
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        // Weekly from 8 weeks ago; under this rule the last occurrence was a week ago or less.
        val item = ScheduledItem(
            id = Random.nextLong(),
            title = "weekly",
            description = "weekly",
            schedule = Schedule(today.minusWeeks(8).plusDays(1).atStartOfDay(zone), "FREQ=WEEKLY"),
            rescheduledAt = now,
        )

        processor.process(item, Instant.MIN, null)

        Assert.assertTrue(FakeTodoItemDao.map.isEmpty())
    }

    @Test
    fun itCountsAnOccurrenceOnTheDayTheRepeatChanged() = runBlocking {
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val item = ScheduledItem(
            id = Random.nextLong(),
            title = "weekly",
            description = "weekly",
            schedule = Schedule(today.minusWeeks(8).atStartOfDay(zone), "FREQ=WEEKLY"),
            rescheduledAt = now,
        )

        processor.process(item, Instant.MIN, null)

        val todo = FakeTodoItemDao.map.values.single()
        Assert.assertEquals(today, todo.dueDate)
    }

    @Test
    fun itDoesNotRepeatTodaysOccurrenceAfterTheRepeatChanges() = runBlocking {
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val item = ScheduledItem(
            id = Random.nextLong(),
            title = "weekly",
            description = "weekly",
            schedule = Schedule(today.minusWeeks(8).atStartOfDay(zone), "FREQ=WEEKLY"),
            rescheduledAt = now,
        )

        // Today's occurrence was already handled before the edit.
        processor.process(item, Instant.MIN, today.atStartOfDay(zone).toInstant())

        Assert.assertTrue(FakeTodoItemDao.map.isEmpty())
    }

    @Test
    fun itTreatsTheEditDayAsHandledIfAnOccurrenceWasHandledThatDay() = runBlocking {
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val midnight = today.atStartOfDay(zone)
        // The new rule's occurrence today is at the current hour, after the old rule's
        // occurrence that was handled at midnight today.
        val item = ScheduledItem(
            id = Random.nextLong(),
            title = "daily",
            description = "daily",
            schedule = Schedule(
                midnight.minusDays(3).withHour(java.time.ZonedDateTime.now(zone).hour),
                "FREQ=DAILY",
            ),
            rescheduledAt = now,
        )

        processor.process(item, Instant.MIN, midnight.toInstant())

        Assert.assertTrue(FakeTodoItemDao.map.isEmpty())
    }
}
