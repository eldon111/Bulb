package com.emathias.bulb.ui.scheduleditem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emathias.bulb.db.dao.ScheduledItemDao
import com.emathias.bulb.db.dao.TodoItemDao
import com.emathias.bulb.db.entities.ScheduledItem
import com.emathias.bulb.model.Schedule
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.ArchiveItem
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.CreateItem
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.HideAddDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.HideDeleteConfirmation
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.HideEditDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.ShowDeleteConfirmation
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.ShowEditDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.RefreshScheduledItems
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.ShowAddDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.UpdateItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

class ScheduledItemViewModel(
    private val scheduledItemDao: ScheduledItemDao,
    private val todoItemDao: TodoItemDao,
) : ViewModel() {

    private val _state = MutableStateFlow(ScheduledItemState())
    private val _scheduledItems =
        scheduledItemDao.getAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val state = combine(_state, _scheduledItems) { state, scheduledItems ->
        state.copy(scheduledItems = scheduledItems)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduledItemState())

    fun onEvent(event: ScheduledItemEvent) {
        when (event) {
            ShowAddDialog -> _state.update {
                it.copy(showingAddDialog = true, editingItem = null)
            }

            HideAddDialog -> _state.update { it.copy(showingAddDialog = false) }

            is ShowEditDialog -> _state.update {
                it.copy(showingAddDialog = false, editingItem = event.scheduledItem)
            }

            HideEditDialog -> _state.update { it.copy(editingItem = null) }

            is CreateItem -> viewModelScope.launch {
                val zone = ZoneId.systemDefault()
                val start = event.startDate.atStartOfDay(zone)
                val schedule = Schedule(start, event.repetition?.toRrule(event.startDate, zone))
                val title = event.title.trim()
                scheduledItemDao.insert(
                    ScheduledItem(
                        title = title,
                        description = event.description.trim(),
                        schedule = schedule,
                    )
                )
                onEvent(HideAddDialog)
            }

            is UpdateItem -> viewModelScope.launch {
                val title = event.title.trim()
                val description = event.description.trim()
                scheduledItemDao.update(
                    event.scheduledItem.edited(
                        title = title,
                        description = description,
                        endDate = event.endDate,
                        repetition = event.repetition,
                    )
                )
                todoItemDao.updateOpenContent(event.scheduledItem.id, title, description)
                onEvent(HideEditDialog)
            }

            is ShowDeleteConfirmation -> _state.update {
                it.copy(itemToDelete = event.scheduledItem)
            }

            HideDeleteConfirmation -> _state.update { it.copy(itemToDelete = null) }

            is ArchiveItem -> viewModelScope.launch {
                scheduledItemDao.update(
                    event.scheduledItem.copy(archivedAt = java.time.Instant.now())
                )
                _state.update { it.copy(itemToDelete = null, editingItem = null) }
            }

            RefreshScheduledItems -> Unit
        }
    }
}
