package com.emathias.bulb.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The date the widget's due labels are measured against. It is held as state so that a widget
 * session that is still running recomposes when the day changes, rather than keeping the date it
 * read when it started.
 */
object TodoWidgetDate {
    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    fun refresh(today: LocalDate = LocalDate.now()) {
        _today.value = today
    }
}

/**
 * Redraws every Bulb widget against the current date. The widget already redraws when the to-do
 * table changes; this covers the date moving on with no data change (midnight, clock or time
 * zone changes), which would otherwise leave labels such as "Due today" stale.
 */
suspend fun refreshTodoWidgets(context: Context) {
    TodoWidgetDate.refresh()
    TodoWidget().updateAll(context)
}
