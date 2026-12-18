package com.emathias.bulb.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.emathias.bulb.db.entities.ScheduledItem
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

@Dao
@Singleton
interface ScheduledItemDao {
    @Insert
    suspend fun insert(scheduledItem: ScheduledItem): Long

    @Update
    suspend fun update(scheduledItem: ScheduledItem)

    @Query("SELECT * FROM ScheduledItem WHERE archivedAt IS NULL")
    fun getAll(): Flow<List<ScheduledItem>>
}