package com.emathias.bulb.ui.scheduleditem.createdialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Dialog
import com.emathias.bulb.db.entities.ScheduledItem
import com.emathias.bulb.model.MonthlyMode
import com.emathias.bulb.model.RepeatUnit
import com.emathias.bulb.model.Repetition
import com.emathias.bulb.model.Schedule
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.HideEditDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.CreateItem
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.HideAddDialog
import com.emathias.bulb.ui.scheduleditem.ScheduledItemEvent.UpdateItem
import com.emathias.bulb.util.RecurrenceFormatter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScheduledItemCreationDialog(
    onEvent: (ScheduledItemEvent) -> Unit,
    scheduledItem: ScheduledItem? = null,
) {
    val isEditing = scheduledItem != null
    val itemKey = scheduledItem?.id
    val itemZone = scheduledItem?.schedule?.start?.zone ?: ZoneId.systemDefault()
    val initialStartDate = scheduledItem?.schedule?.start?.toLocalDate() ?: LocalDate.now()
    val initialEndDate = scheduledItem?.expiration
        ?.atZone(itemZone)
        ?.toLocalDate()
    // The current repeat as editor choices; null for a one-time item or a rule the editor
    // can't express, which stays as it is unless the user chooses to replace it.
    val initialRepetition = remember(itemKey) {
        scheduledItem?.let { Repetition.fromSchedule(it.schedule) }
    }
    val seed = initialRepetition ?: Repetition(unit = RepeatUnit.WEEK)
    var title by remember(itemKey) {
        mutableStateOf(scheduledItem?.title.orEmpty())
    }
    var description by remember(itemKey) {
        mutableStateOf(scheduledItem?.description.orEmpty())
    }
    var startDate by remember(itemKey) {
        mutableStateOf(initialStartDate)
    }
    var editingRepeat by remember(itemKey) {
        mutableStateOf(!isEditing || initialRepetition != null)
    }
    var unit by remember(itemKey) { mutableStateOf(seed.unit) }
    var intervalText by remember(itemKey) { mutableStateOf(seed.interval.toString()) }
    val interval = intervalText.toIntOrNull() ?: 1
    val intervalValid = intervalText.toIntOrNull()?.let { it in 1..99 } == true
    var weekdays by remember(itemKey) { mutableStateOf(seed.weekdays) }
    var monthlyMode by remember(itemKey) { mutableStateOf(seed.monthlyMode) }
    var monthDaysText by remember(itemKey) {
        mutableStateOf(Repetition.formatMonthDays(seed.monthDays))
    }
    val parsedMonthDays = Repetition.parseMonthDays(monthDaysText)
    val monthDaysValid = monthlyMode != MonthlyMode.DAYS_OF_MONTH ||
        unit != RepeatUnit.MONTH || parsedMonthDays != null
    var endDate by remember(itemKey) {
        mutableStateOf(initialEndDate)
    }

    val selectedEndDate = endDate
    val endDateChanged = selectedEndDate != initialEndDate
    val endValid = selectedEndDate?.isBefore(startDate) != true &&
        (!endDateChanged || selectedEndDate == null || selectedEndDate.isAfter(LocalDate.now()))
    val canSubmitFields = title.isNotBlank() &&
        (!editingRepeat || (intervalValid && monthDaysValid)) && endValid
    val dismissEvent = if (isEditing) HideEditDialog else HideAddDialog

    // Only the choices that apply to the selected unit, so switching units back and forth
    // doesn't count as a change.
    val repetition = Repetition(
        unit = unit,
        interval = interval,
        weekdays = if (unit == RepeatUnit.WEEK) weekdays else emptySet(),
        monthlyMode = if (unit == RepeatUnit.MONTH) monthlyMode else MonthlyMode.DAY_OF_MONTH,
        monthDays = if (unit == RepeatUnit.MONTH && monthlyMode == MonthlyMode.DAYS_OF_MONTH) {
            parsedMonthDays.orEmpty()
        } else {
            emptyList()
        },
        endDate = endDate,
    )
    // Compared by meaning (Schedule.repeatsSameAs), so an equivalent choice (such as specific day 15
    // instead of "on day 15") isn't treated as a new repeat.
    val repeatChanged = remember(scheduledItem, editingRepeat, repetition) {
        scheduledItem != null && editingRepeat &&
            !scheduledItem.schedule.withRepetition(repetition).repeatsSameAs(scheduledItem.schedule)
    }
    // Save whatever the user picked once it differs from what the editor started with, so an
    // explicit choice is never dropped. Whether it counts as a new repeat (and resets which past
    // dates count) is decided by Schedule.repeatsSameAs, in ScheduledItem.edited.
    val repeatEdited = scheduledItem != null && editingRepeat &&
        repetition.copy(endDate = null) != initialRepetition?.copy(endDate = null)
    // A repeat that ends before its first matching date has no dates at all; don't save it.
    val hasDates = remember(scheduledItem, startDate, repetition, repeatEdited, editingRepeat) {
        when {
            repetition.endDate == null && editingRepeat -> true
            scheduledItem == null ->
                Schedule(startDate.atStartOfDay(itemZone), repetition.toRrule(startDate, itemZone))
                    .hasOccurrences
            repeatEdited -> scheduledItem.schedule.withRepetition(repetition).hasOccurrences
            else -> scheduledItem.schedule.withEndDate(endDate).hasOccurrences
        }
    }
    val endDateDefault = (if (isEditing) maxOf(startDate, LocalDate.now()) else startDate)
        .plusMonths(1)

    Dialog(onDismissRequest = { onEvent(dismissEvent) }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (isEditing) "Edit scheduled item" else "New scheduled item")
                TextField(
                    value = title,
                    singleLine = true,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                DateField(
                    "Start Date",
                    startDate,
                    enabled = !isEditing,
                    onPick = { startDate = it },
                )

                Text("Repeats")
                if (!editingRepeat && scheduledItem != null) {
                    Text(
                        text = RecurrenceFormatter.describe(
                            scheduledItem.schedule,
                            includeUntil = false,
                        ),
                        style = LocalTextStyle.current,
                    )
                    TextButton(onClick = { editingRepeat = true }) { Text("Change repeat") }
                } else {
                    RepeatEditor(
                        startDate = startDate,
                        unit = unit,
                        onUnitChange = { unit = it },
                        intervalText = intervalText,
                        intervalValid = intervalValid,
                        onIntervalTextChange = { intervalText = it },
                        weekdays = weekdays,
                        onWeekdaysChange = { weekdays = it },
                        monthlyMode = monthlyMode,
                        onMonthlyModeChange = { monthlyMode = it },
                        monthDaysText = monthDaysText,
                        monthDaysValid = monthDaysValid,
                        onMonthDaysTextChange = { monthDaysText = it },
                    )
                    if (repeatChanged) {
                        Text(
                            "The new repeat applies from today on. Earlier dates " +
                                "won't add to-dos.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (isEditing && initialRepetition == null) {
                        TextButton(onClick = {
                            editingRepeat = false
                            endDate = initialEndDate
                        }) { Text("Keep current repeat") }
                    }
                }

                if (editingRepeat || scheduledItem?.repeats == true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = endDate != null,
                                onValueChange = {
                                    endDate = if (it) endDateDefault else null
                                },
                                role = Role.Checkbox,
                            ),
                    ) {
                        Checkbox(checked = endDate != null, onCheckedChange = null)
                        Text("Ends", modifier = Modifier.padding(start = 8.dp))
                    }
                    endDate?.let {
                        DateField(
                            "End date",
                            it,
                            isError = !endValid || !hasDates,
                            errorText = when {
                                it.isBefore(startDate) -> " (before start)"
                                endDateChanged && !it.isAfter(LocalDate.now()) ->
                                    " (must be in the future)"
                                !hasDates -> " (no repeat dates before this)"
                                else -> null
                            },
                            onPick = { d -> endDate = d },
                        )
                    }
                }

                Button(
                    onClick = {
                        if (scheduledItem != null) {
                            onEvent(
                                UpdateItem(
                                    scheduledItem,
                                    title,
                                    description,
                                    endDate,
                                    repetition.takeIf { repeatEdited },
                                )
                            )
                        } else {
                            onEvent(CreateItem(title, description, startDate, repetition))
                        }
                    },
                    enabled = canSubmitFields && hasDates,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(if (isEditing) "Save" else "Create")
                }
            }
        }
    }
}

/** Interval, unit and unit-specific choices for a repeat. The end date is handled separately. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RepeatEditor(
    startDate: LocalDate,
    unit: RepeatUnit,
    onUnitChange: (RepeatUnit) -> Unit,
    intervalText: String,
    intervalValid: Boolean,
    onIntervalTextChange: (String) -> Unit,
    weekdays: Set<DayOfWeek>,
    onWeekdaysChange: (Set<DayOfWeek>) -> Unit,
    monthlyMode: MonthlyMode,
    onMonthlyModeChange: (MonthlyMode) -> Unit,
    monthDaysText: String,
    monthDaysValid: Boolean,
    onMonthDaysTextChange: (String) -> Unit,
) {
    var unitMenuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Every")
        OutlinedTextField(
            value = intervalText,
            onValueChange = { onIntervalTextChange(it.filter(Char::isDigit).take(2)) },
            singleLine = true,
            isError = !intervalValid,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(64.dp),
        )
        ExposedDropdownMenuBox(
            expanded = unitMenuOpen,
            onExpandedChange = { unitMenuOpen = it },
            modifier = Modifier.weight(1f),
        ) {
            OutlinedTextField(
                value = unit.label + "s",
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuOpen)
                },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .widthIn(max = 160.dp),
            )
            ExposedDropdownMenu(
                expanded = unitMenuOpen,
                onDismissRequest = { unitMenuOpen = false },
            ) {
                RepeatUnit.values().forEach {
                    DropdownMenuItem(
                        text = { Text(it.label + "s") },
                        onClick = {
                            onUnitChange(it)
                            unitMenuOpen = false
                        },
                    )
                }
            }
        }
    }
    when (unit) {
        RepeatUnit.WEEK -> {
            Text("On")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.values().forEach { day ->
                    FilterChip(
                        selected = day in weekdays,
                        onClick = {
                            onWeekdaysChange(if (day in weekdays) weekdays - day else weekdays + day)
                        },
                        label = { Text(day.getDisplayName(TextStyle.NARROW, Locale.US)) },
                    )
                }
            }
            if (weekdays.isEmpty()) {
                Text(
                    "Repeats on ${
                        startDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
                    } unless days are selected."
                )
            }
        }

        RepeatUnit.MONTH -> Column {
            MonthlyOption(
                "On day ${startDate.dayOfMonth}",
                monthlyMode == MonthlyMode.DAY_OF_MONTH
            ) {
                onMonthlyModeChange(MonthlyMode.DAY_OF_MONTH)
            }
            MonthlyOption(
                "On the ${Repetition.nthWeekdayLabel(startDate)}",
                monthlyMode == MonthlyMode.NTH_WEEKDAY
            ) {
                onMonthlyModeChange(MonthlyMode.NTH_WEEKDAY)
            }
            MonthlyOption(
                "On the last day of the month",
                monthlyMode == MonthlyMode.LAST_DAY
            ) {
                onMonthlyModeChange(MonthlyMode.LAST_DAY)
            }
            MonthlyOption(
                "On specific days",
                monthlyMode == MonthlyMode.DAYS_OF_MONTH
            ) {
                onMonthlyModeChange(MonthlyMode.DAYS_OF_MONTH)
            }
            if (monthlyMode == MonthlyMode.DAYS_OF_MONTH) {
                OutlinedTextField(
                    value = monthDaysText,
                    onValueChange = {
                        onMonthDaysTextChange(it.filter { c -> c.isDigit() || c in ",- lastLAST" })
                    },
                    singleLine = true,
                    isError = !monthDaysValid,
                    label = { Text("Days, e.g. 3,5-8,26,last") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        else -> Unit
    }
}

@Composable
private fun MonthlyOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    date: LocalDate,
    isError: Boolean = false,
    errorText: String? = null,
    enabled: Boolean = true,
    onPick: (LocalDate) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    Column {
        Text(label)
        OutlinedButton(
            enabled = enabled,
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(date.format(DATE_FORMAT) + (errorText ?: if (isError) " (before start)" else ""))
        }
    }
    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Preview(showBackground = true)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduledItemCreationDialogPreview() {
    ScheduledItemCreationDialog(onEvent = { })
}
