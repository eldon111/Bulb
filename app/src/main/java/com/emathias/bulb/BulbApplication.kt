package com.emathias.bulb

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.room.InvalidationTracker
import androidx.glance.appwidget.updateAll
import androidx.work.Configuration
import com.emathias.bulb.db.dao.AppDatabase
import com.emathias.bulb.widget.TodoWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent


@HiltAndroidApp
class BulbApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var db: AppDatabase

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Keep the home-screen widget in sync with any change to the to-do table.
        appScope.launch(Dispatchers.IO) {
            db.invalidationTracker.addObserver(object : InvalidationTracker.Observer("TodoItem") {
                override fun onInvalidated(tables: Set<String>) {
                    appScope.launch { TodoWidget().updateAll(this@BulbApplication) }
                }
            })
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HiltWorkerFactoryEntryPoint {
        fun workerFactory(): HiltWorkerFactory
    }

    override val workManagerConfiguration: Configuration =
        Configuration.Builder()
            .setWorkerFactory(
                EntryPoints.get(this, HiltWorkerFactoryEntryPoint::class.java).workerFactory()
            )
            .build()
}