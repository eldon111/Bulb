package com.emathias.bulb.db.entities

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import com.emathias.bulb.model.Repetition
import com.emathias.bulb.model.Schedule
import java.time.Instant
import java.time.LocalDate

@Entity
data class ScheduledItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val schedule: Schedule,
    val archivedAt: Instant? = null,
    /**
     * When the repeat rule was last changed. Occurrences that fell before the day of the change
     * don't create to-dos: the new rule takes effect from that day on.
     */
    val rescheduledAt: Instant? = null,
) {
    @get:Ignore
    val startsAt: Instant get() = schedule.start.toInstant()

    @get:Ignore
    val repeats: Boolean get() = schedule.repeats

    @get:Ignore
    val expiration: Instant? get() = schedule.until

    @get:Ignore
    val firstOccurrence: Instant get() = schedule.firstOccurrence

    /**
     * This item after an edit. With a [repetition] the rule is replaced (its end date comes from
     * the repetition); without one only the end date changes. When the repeat itself changes,
     * [rescheduledAt] is set to [now] so the new rule only applies from today on.
     */
    fun edited(
        title: String,
        description: String,
        endDate: LocalDate?,
        repetition: Repetition?,
        now: Instant = Instant.now(),
    ): ScheduledItem {
        val newSchedule = repetition?.let { schedule.withRepetition(it) }
            ?: schedule.withEndDate(endDate)
        val repeatChanged = newSchedule.repeatRule != schedule.repeatRule
        return copy(
            title = title,
            description = description,
            schedule = newSchedule,
            rescheduledAt = if (repeatChanged) now else rescheduledAt,
        )
    }
}
