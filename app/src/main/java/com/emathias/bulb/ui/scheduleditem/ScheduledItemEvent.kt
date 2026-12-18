package com.emathias.bulb.ui.scheduleditem

import com.emathias.bulb.model.Repetition
import com.emathias.bulb.db.entities.ScheduledItem
import java.time.LocalDate

sealed interface ScheduledItemEvent {
    object ShowAddDialog : ScheduledItemEvent
    object HideAddDialog : ScheduledItemEvent
    data class ShowEditDialog(val scheduledItem: ScheduledItem) : ScheduledItemEvent
    object HideEditDialog : ScheduledItemEvent

    data class CreateItem(
        val title: String,
        val description: String,
        val startDate: LocalDate,
        val repetition: Repetition?,
    ) : ScheduledItemEvent

    data class UpdateItem(
        val scheduledItem: ScheduledItem,
        val title: String,
        val description: String,
        val endDate: LocalDate?,
        /** The new repeat, or null to keep the current rule and only apply [endDate]. */
        val repetition: Repetition? = null,
    ) : ScheduledItemEvent

    data class ShowDeleteConfirmation(val scheduledItem: ScheduledItem) : ScheduledItemEvent
    object HideDeleteConfirmation : ScheduledItemEvent
    data class ArchiveItem(val scheduledItem: ScheduledItem) : ScheduledItemEvent

    object RefreshScheduledItems : ScheduledItemEvent
}
