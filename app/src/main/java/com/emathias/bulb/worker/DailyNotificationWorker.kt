package com.emathias.bulb.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.emathias.bulb.db.dao.TodoItemDao
import com.emathias.bulb.notification.NotificationHelper
import com.emathias.bulb.notification.NotificationScheduler
import com.emathias.bulb.service.ScheduledItemProcessor
import com.emathias.bulb.widget.refreshTodoWidgets
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate

@HiltWorker
class DailyNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val scheduledItemProcessor: ScheduledItemProcessor,
    private val todoItemDao: TodoItemDao,
    private val notificationHelper: NotificationHelper,
    private val notificationScheduler: NotificationScheduler,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val action = inputData.getString(NotificationScheduler.ACTION_KEY)
            ?: NotificationScheduler.ACTION_NOTIFY
        try {
            when (action) {
                NotificationScheduler.ACTION_PROCESS -> scheduledItemProcessor.processAll()
                NotificationScheduler.ACTION_NOTIFY -> notificationHelper.notifySummary(
                    todoItemDao.countOpen(),
                    todoItemDao.countOverdue(LocalDate.now().toEpochDay()),
                )
                else -> return Result.failure()
            }
        } finally {
            // The date has moved on since the widget last drew, even if processing changed no
            // to-dos, so redraw it against today's date.
            runCatching { refreshTodoWidgets(applicationContext) }
            when (action) {
                NotificationScheduler.ACTION_PROCESS ->
                    notificationScheduler.scheduleProcessing(replace = true)
                NotificationScheduler.ACTION_NOTIFY ->
                    notificationScheduler.scheduleNotification(replace = true)
                else -> Unit
            }
        }
        return Result.success()
    }
}
