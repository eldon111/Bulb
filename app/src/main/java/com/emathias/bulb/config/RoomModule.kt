package com.emathias.bulb.config

import android.content.Context
import androidx.room.Room
import com.emathias.bulb.db.dao.AppDatabase
import com.emathias.bulb.db.dao.MIGRATION_8_9
import com.emathias.bulb.db.dao.MIGRATION_9_10
import com.emathias.bulb.db.dao.MIGRATION_10_11
import com.emathias.bulb.db.dao.MIGRATION_11_12
import com.emathias.bulb.db.dao.ScheduledItemDao
import com.emathias.bulb.db.dao.ScheduledItemHistoryDao
import com.emathias.bulb.db.dao.ScheduledItemProcessHistoryDao
import com.emathias.bulb.db.dao.TodoItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class RoomModule {

    // Single instance so Room invalidation (used to refresh the widget) sees every write.
    @Provides
    @Singleton
    fun providesAppDatabase(@ApplicationContext applicationContext: Context): AppDatabase {
        return Room
            .databaseBuilder(
                applicationContext,
                AppDatabase::class.java,
                "todolist.db"
            )
            .addMigrations(MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
            .build()
    }

    @Provides
    fun providesScheduledItemDao(appDatabase: AppDatabase): ScheduledItemDao {
        return appDatabase.scheduledItemDao()
    }

    @Provides
    fun providesScheduledItemHistoryDao(appDatabase: AppDatabase): ScheduledItemHistoryDao {
        return appDatabase.scheduledItemHistoryDao()
    }

    @Provides
    fun providesScheduledItemProcessHistoryDao(appDatabase: AppDatabase): ScheduledItemProcessHistoryDao {
        return appDatabase.scheduledItemProcessHistoryDao()
    }

    @Provides
    fun todoItemDao(appDatabase: AppDatabase): TodoItemDao {
        return appDatabase.todoItemDao()
    }
}