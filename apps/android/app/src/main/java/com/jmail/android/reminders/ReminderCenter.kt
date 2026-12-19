package com.jmail.android.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jmail.android.data.JmailApi
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

/**
 * In-app reminder popup, like the web app's ReminderCenter: when the app is
 * opened or brought back while reminders are due, it lists them with Snooze
 * (5 minutes to 1 hour, or until the event starts) and Dismiss.
 */
@Composable
fun ReminderCenter(api: JmailApi, openRequested: Boolean, onOpenHandled: () -> Unit) {
    val context = LocalContext.current
    var reminders by remember { mutableStateOf<List<DueReminder>>(emptyList()) }
    var hidden by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    fun refresh(show: Boolean) {
        ReminderScheduler.syncAsync(context) {
            val showing = ReminderScheduler.showing(context)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                reminders = showing
                if (show) hidden = false
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh(show = true)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(openRequested) {
        if (openRequested) {
            refresh(show = true)
            onOpenHandled()
        }
    }
    // Keep "Starts in N min" current and pick up reminders that come due while the app is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
            val showing = ReminderScheduler.showing(context)
            if (showing.map { it.eventId }.toSet() != reminders.map { it.eventId }.toSet()) {
                if (showing.any { r -> reminders.none { it.eventId == r.eventId } }) hidden = false
                reminders = showing
            }
        }
    }

    if (reminders.isEmpty() || hidden) return

    fun act(reminder: DueReminder, dismiss: Boolean, until: Instant? = null) {
        busy = reminder.eventId
        error = null
        Thread {
            val result = runCatching {
                if (dismiss) api.dismissReminder(reminder.eventId) else api.snoozeReminder(reminder.eventId, until!!)
            }
            if (result.isSuccess) ReminderScheduler.forget(context, reminder.eventId)
            ReminderScheduler.sync(context)
            val showing = ReminderScheduler.showing(context)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = null
                result.exceptionOrNull()?.let { error = it.message }
                reminders = if (result.isSuccess) showing.filter { it.eventId != reminder.eventId } else showing
            }
        }.start()
    }

    val zone = ZoneId.systemDefault()
    AlertDialog(
        onDismissRequest = { hidden = true },
        icon = { Icon(Icons.Default.NotificationsActive, null) },
        title = { Text(if (reminders.size == 1) "Reminder" else "${reminders.size} reminders") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                reminders.forEachIndexed { index, reminder ->
                    if (index > 0) HorizontalDivider()
                    val start = reminder.start(zone)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            reminder.title.ifBlank { "Untitled event" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            relativeStart(start, now, reminder.allDay),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        reminder.location?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            var snoozeOpen by remember(reminder.eventId) { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { snoozeOpen = true }, enabled = busy == null) { Text("Snooze") }
                                DropdownMenu(expanded = snoozeOpen, onDismissRequest = { snoozeOpen = false }) {
                                    SNOOZE_MINUTES.forEach { minutes ->
                                        DropdownMenuItem(
                                            text = { Text(snoozeLabel(minutes)) },
                                            onClick = {
                                                snoozeOpen = false
                                                act(reminder, dismiss = false, until = Instant.now().plusSeconds(minutes * 60L))
                                            },
                                        )
                                    }
                                    val untilStart = (start - System.currentTimeMillis()) / 60_000
                                    if (!reminder.allDay && untilStart >= 1) {
                                        DropdownMenuItem(
                                            text = { Text("Until it starts") },
                                            onClick = {
                                                snoozeOpen = false
                                                act(reminder, dismiss = false, until = Instant.ofEpochMilli(start))
                                            },
                                        )
                                    }
                                }
                            }
                            Button(onClick = { act(reminder, dismiss = true) }, enabled = busy == null) {
                                Text(if (busy == reminder.eventId) "Working..." else "Dismiss")
                            }
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { hidden = true }) { Text("Later") } },
    )
}
