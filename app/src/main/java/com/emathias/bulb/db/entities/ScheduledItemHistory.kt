package com.emathias.bulb.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

@Entity
data class ScheduledItemHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduledItemId: Long,
    val processedAt: Instant,
)
