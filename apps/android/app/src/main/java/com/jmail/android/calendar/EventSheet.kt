package com.jmail.android.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jmail.android.data.JmailApi
import com.jmail.android.mail.timePattern
import com.jmail.android.reminders.ReminderScheduler
import com.jmail.android.reminders.reminderLabel
import com.jmail.android.runOnMain
import com.jmail.android.shareAttachment
import com.jmail.android.ui.TimeFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** When an event is, in full. */
internal fun eventTimeText(placed: PlacedEvent, use24Hour: Boolean): String {
    val day = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
    val time = DateTimeFormatter.ofPattern(timePattern(use24Hour))
    return when {
        placed.event.allDay && placed.firstDay == placed.lastDay -> "${placed.firstDay.format(day)} · All day"
        placed.event.allDay -> "${placed.firstDay.format(day)} – ${placed.lastDay.format(day)}"
        placed.firstDay == placed.lastDay -> "${placed.start.format(day)} · ${placed.start.format(time)} – ${placed.end.format(time)}"
        else -> "${placed.start.format(day)}, ${placed.start.format(time)} – ${placed.end.format(day)}, ${placed.end.format(time)}"
    }
}

/** When an event is on one of its days, in short. */
internal fun eventTimeOn(placed: PlacedEvent, day: LocalDate, use24Hour: Boolean): String {
    fun LocalDateTime.short() = format(DateTimeFormatter.ofPattern(timePattern(use24Hour)))
    val starts = placed.firstDay == day
    val ends = placed.lastDay == day
    return when {
        placed.event.allDay || !starts && !ends -> "All day"
        starts && ends -> "${placed.start.short()} – ${placed.end.short()}"
        starts -> "From ${placed.start.short()}"
        else -> "Until ${placed.end.short()}"
    }
}

/** An event's details, with what can be done to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventSheet(api: JmailApi, placed: PlacedEvent, close: () -> Unit, edit: () -> Unit, changed: () -> Unit) {
    val context = LocalContext.current
    val event = placed.event
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun run(work: () -> Unit, then: () -> Unit) {
        busy = true
        error = null
        Thread {
            val result = runCatching(work)
            runOnMain {
                busy = false
                result.onSuccess { then() }.onFailure {
                    confirming = false
                    error = it.message
                }
            }
        }.start()
    }
    fun delete(following: Boolean) = run({
        // Ends the series here, which keeps this event, so that one still has to go.
        if (following) api.stopRecurrence(event.id)
        api.deleteEvent(event.id)
        ReminderScheduler.syncAsync(context)
    }) {
        confirming = false
        changed()
    }

    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(event.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Detail(Icons.Default.Schedule, eventTimeText(placed, TimeFormat.use24Hour))
            event.recurrence?.let { Detail(Icons.Default.Repeat, recurrenceLabel(it)) }
            event.reminderMinutes?.let { Detail(Icons.Default.Notifications, reminderLabel(it)) }
            if (event.location.isNotBlank()) Detail(Icons.Default.Place, event.location)
            if (event.description.isNotBlank()) Detail(Icons.AutoMirrored.Filled.Notes, event.description)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = edit, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
                    Text("Edit", Modifier.padding(start = 8.dp))
                }
                IconButton(enabled = !busy, onClick = {
                    var file = ByteArray(0)
                    run({ file = api.exportEvent(event.id) }) { shareAttachment(context, "event.ics", "text/calendar", file) }
                }) { Icon(Icons.Default.Share, "Share as .ics") }
                IconButton(onClick = { confirming = true }, enabled = !busy) {
                    Icon(Icons.Default.Delete, "Delete event", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirming = false },
            title = { Text(if (event.recurrence == null) "Delete this event?" else "Delete repeating event?") },
            text = { Text("\"${event.title}\" will be removed from your calendar.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { delete(following = false) }, enabled = !busy) {
                        Text(if (event.recurrence == null) "Delete" else "Only this event", color = MaterialTheme.colorScheme.error)
                    }
                    if (event.recurrence != null) {
                        TextButton(onClick = { delete(following = true) }, enabled = !busy) {
                            Text("This and all following", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { confirming = false }, enabled = !busy) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun Detail(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(text) }
    }
}
