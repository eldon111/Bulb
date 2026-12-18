package com.emathias.bulb.db.dao

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.emathias.bulb.db.converters.ScheduleConverter
import com.emathias.bulb.db.converters.InstantConverter
import com.emathias.bulb.db.converters.LocalDateConverter
import com.emathias.bulb.db.entities.ScheduledItem
import com.emathias.bulb.db.entities.ScheduledItemHistory
import com.emathias.bulb.db.entities.ScheduledItemProcessHistory
import com.emathias.bulb.db.entities.TodoItem

@Database(
    entities = [
        TodoItem::class,
        ScheduledItem::class,
        ScheduledItemHistory::class,
        ScheduledItemProcessHistory::class,
    ],
    version = 12,
    exportSchema = true,
//    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@TypeConverters(InstantConverter::class, LocalDateConverter::class, ScheduleConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun todoItemDao(): TodoItemDao
    abstract fun scheduledItemDao(): ScheduledItemDao
    abstract fun scheduledItemHistoryDao(): ScheduledItemHistoryDao
    abstract fun scheduledItemProcessHistoryDao(): ScheduledItemProcessHistoryDao
}