package com.emathias.bulb.ui.scheduleditem

import com.emathias.bulb.db.entities.ScheduledItem

data class ScheduledItemState(
    val scheduledItems: List<ScheduledItem> = emptyList(),
    val showingAddDialog: Boolean = false,
    val editingItem: ScheduledItem? = null,
    val itemToDelete: ScheduledItem? = null,
)
