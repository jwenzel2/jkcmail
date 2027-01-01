package com.jmail.android.calendar

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jmail.android.data.EventInput
import com.jmail.android.data.JmailApi
import com.jmail.android.mail.timePattern
import com.jmail.android.reminders.REMINDER_MINUTES_OPTIONS
import com.jmail.android.reminders.ReminderScheduler
import com.jmail.android.reminders.reminderLabel
import com.jmail.android.runOnMain
import com.jmail.android.ui.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val RECURRENCE_OPTIONS = listOf(
    null to "Does not repeat",
    "daily" to "Daily",
    "weekly" to "Weekly",
    "monthly" to "Monthly",
    "yearly" to "Yearly",
)

internal fun recurrenceLabel(value: String): String =
    when (value) {
        "daily" -> "Repeats daily"
        "weekly" -> "Repeats weekly"
        "monthly" -> "Repeats monthly"
        "yearly" -> "Repeats yearly"
        else -> "Repeats"
    }

/** All-day events are stored at UTC midnight of their date, as the web app does. */
private fun allDayIso(date: LocalDate): String = "${date}T00:00:00.000Z"

private enum class EventPicker { StartDate, StartTime, EndDate, EndTime }

/** Creates an event from [draft], or changes [event]. Calls [done] once it is saved. */
@Composable
internal fun EventEditor(api: JmailApi, event: CalendarEvent?, draft: EventDraft, close: () -> Unit, done: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val series = event?.recurrence
    val initial = remember {
        if (event == null) {
            draft
        } else {
            val placed = place(event, zone)
            if (event.allDay) {
                // Times to start from if it stops being an all-day event.
                EventDraft(placed.firstDay.atTime(9, 0), placed.lastDay.atTime(10, 0), allDay = true)
            } else {
                EventDraft(placed.start, placed.end)
            }
        }
    }
    var title by remember { mutableStateOf(event?.title.orEmpty()) }
    var start by remember { mutableStateOf(initial.start.truncatedTo(ChronoUnit.MINUTES)) }
    var end by remember { mutableStateOf(initial.end.truncatedTo(ChronoUnit.MINUTES)) }
    var allDay by remember { mutableStateOf(initial.allDay) }
    var location by remember { mutableStateOf(event?.location.orEmpty()) }
    var description by remember { mutableStateOf(event?.description.orEmpty()) }
    var recurrence by remember { mutableStateOf(series) }
    var reminderMinutes by remember { mutableStateOf(if (event == null) 15 else event.reminderMinutes) }
    var reminderChosen by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<EventPicker?>(null) }
    val titleFocus = remember { FocusRequester() }
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }
    val timeFormat = remember(TimeFormat.use24Hour) { DateTimeFormatter.ofPattern(timePattern(TimeFormat.use24Hour)) }
    val valid = if (allDay) end.toLocalDate() >= start.toLocalDate() else end > start

    BackHandler { if (!saving) close() }

    // New events start with the user's preferred reminder (Settings in the web app).
    LaunchedEffect(Unit) {
        if (event != null) return@LaunchedEffect
        runCatching { titleFocus.requestFocus() }
        runCatching { withContext(Dispatchers.IO) { api.prefs() } }.onSuccess { prefs ->
            val notifications = prefs.optJSONObject("notifications") ?: return@onSuccess
            if (!reminderChosen && notifications.has("defaultReminderMinutes")) {
                reminderMinutes =
                    if (notifications.isNull("defaultReminderMinutes")) null else notifications.optInt("defaultReminderMinutes")
            }
        }
    }

    /** Moving the start takes the end along, so the event keeps its length. */
    fun moveStart(next: LocalDateTime) {
        end = end.plus(ChronoUnit.MINUTES.between(start, next), ChronoUnit.MINUTES)
        start = next
    }

    fun run(progress: String, failure: String, work: () -> Unit) {
        saving = true
        status = progress
        Thread {
            runCatching(work)
                .onSuccess {
                    ReminderScheduler.syncAsync(context)
                    runOnMain { done(start.toLocalDate()) }
                }
                .onFailure {
                    runOnMain {
                        saving = false
                        status = "$failure${it.message.orEmpty()}"
                    }
                }
        }.start()
    }

    fun save() {
        if (title.isBlank()) {
            status = "Enter an event title."
            return
        }
        if (!valid) {
            status = if (allDay) "End date must not be before the start date." else "End time must be after the start time."
            return
        }
        val input = EventInput(
            title = title.trim(),
            description = description.trim(),
            location = location.trim(),
            startsAt = if (allDay) allDayIso(start.toLocalDate()) else start.atZone(zone).toInstant().toString(),
            // The stored end is exclusive: the day after the last one.
            endsAt = if (allDay) allDayIso(end.toLocalDate().plusDays(1)) else end.atZone(zone).toInstant().toString(),
            allDay = allDay,
            recurrence = recurrence,
            reminderMinutes = reminderMinutes,
            keepRecurrence = series != null,
        )
        run("Saving...", "") { if (event == null) api.createEvent(input) else api.updateEvent(event.id, input) }
    }

    fun stopRepeating() {
        val id = event?.id ?: return
        run("Stopping repetition...", "Could not update recurrence: ") {
            api.stopRecurrence(id)
            runOnMain { Toast.makeText(context, "Repetition stopped from this event onward.", Toast.LENGTH_SHORT).show() }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = close, enabled = !saving) { Icon(Icons.Default.Close, "Cancel") }
            Text(
                if (event == null) "New event" else "Edit event",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { save() }, enabled = !saving) { Text(if (saving) "Saving..." else "Save") }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            status?.let { Text(it, color = if (saving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
            OutlinedTextField(
                title,
                { title = it },
                Modifier.fillMaxWidth().focusRequester(titleFocus),
                enabled = !saving,
                singleLine = true,
                label = { Text("Title") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("All day", Modifier.weight(1f))
                        Switch(checked = allDay, onCheckedChange = { allDay = it }, enabled = !saving)
                    }
                    ScheduleRow(
                        "Starts",
                        start.format(dateFormat),
                        if (allDay) null else start.format(timeFormat),
                        !saving,
                        onDate = { picker = EventPicker.StartDate },
                        onTime = { picker = EventPicker.StartTime },
                    )
                    ScheduleRow(
                        "Ends",
                        end.format(dateFormat),
                        if (allDay) null else end.format(timeFormat),
                        !saving,
                        error = !valid,
                        onDate = { picker = EventPicker.EndDate },
                        onTime = { picker = EventPicker.EndTime },
                    )
                }
            }
            if (series != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Repeat, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text(recurrenceLabel(series))
                        Text(
                            "Changes apply to this event only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { stopRepeating() }, enabled = !saving) { Text("Stop after this") }
                }
            } else {
                ChoiceField("Repeat", Icons.Default.Repeat, RECURRENCE_OPTIONS, recurrence, !saving) { recurrence = it }
            }
            // Keep an imported, non-standard offset selectable.
            val reminders = (REMINDER_MINUTES_OPTIONS + listOfNotNull(reminderMinutes)).distinct().sorted()
            ChoiceField(
                "Reminder",
                Icons.Default.Notifications,
                listOf<Pair<Int?, String>>(null to "No reminder") + reminders.map { it to reminderLabel(it) },
                reminderMinutes,
                !saving,
            ) {
                reminderMinutes = it
                reminderChosen = true
            }
            OutlinedTextField(
                location,
                { location = it },
                Modifier.fillMaxWidth(),
                enabled = !saving,
                singleLine = true,
                label = { Text("Location") },
                leadingIcon = { Icon(Icons.Default.Place, null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            OutlinedTextField(
                description,
                { description = it },
                Modifier.fillMaxWidth().heightIn(min = 120.dp),
                enabled = !saving,
                minLines = 4,
                label = { Text("Description") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }

    val dismiss = { picker = null }
    when (picker) {
        EventPicker.StartDate -> DatePickerModal(start.toLocalDate(), dismiss) {
            moveStart(start.with(it))
            dismiss()
        }
        EventPicker.StartTime -> TimePickerModal(start.toLocalTime(), dismiss) {
            moveStart(start.with(it))
            dismiss()
        }
        EventPicker.EndDate -> DatePickerModal(end.toLocalDate(), dismiss) {
            end = end.with(it)
            dismiss()
        }
        EventPicker.EndTime -> TimePickerModal(end.toLocalTime(), dismiss) {
            end = end.with(it)
            dismiss()
        }
        null -> {}
    }
}

@Composable
private fun ScheduleRow(
    label: String,
    date: String,
    time: String?,
    enabled: Boolean,
    error: Boolean = false,
    onDate: () -> Unit,
    onTime: () -> Unit,
) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onDate, enabled = enabled) { Text(date, color = color) }
        if (time != null) TextButton(onClick = onTime, enabled = enabled) { Text(time, color = color) }
    }
}

@Composable
private fun <T> ChoiceField(label: String, icon: ImageVector, options: List<Pair<T, String>>, value: T, enabled: Boolean, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            enabled = enabled,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(options.firstOrNull { it.first == value }?.second.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                }
                Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (option, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    open = false
                    onChange(option)
                })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerModal(initial: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis == null) onDismiss()
                else onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = TimeFormat.use24Hour,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
    )
}
