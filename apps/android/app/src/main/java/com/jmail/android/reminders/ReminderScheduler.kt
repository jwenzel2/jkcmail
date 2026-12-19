package com.jmail.android.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jmail.android.JmailApplication
import com.jmail.android.MainActivity
import com.jmail.android.data.JmailApi
import com.jmail.android.data.SessionStore
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * Keeps calendar reminders on the phone in step with the server.
 *
 * [sync] fetches the reminders due in the next 24 hours (or already showing),
 * sets an exact alarm for each one still ahead, shows the ones whose time has
 * come, and removes alarms and notifications for reminders that were
 * dismissed, snoozed or deleted elsewhere (for example in the web app). It
 * runs when the app opens, after an event is saved, when the server pushes a
 * calendar change, every 30 minutes, after a reboot and when the clock or
 * timezone changes.
 */
object ReminderScheduler {
    private const val TAG = "JmailReminders"
    private const val PREFS = "jmail_reminders"
    private const val KEY_SCHEDULED = "scheduled"
    private const val KEY_SHOWN = "shown"
    private const val KEY_DUE = "due"
    private const val PERIODIC_REQUEST = 0x52454d
    private const val PERIODIC_INTERVAL_MS = 30 * 60 * 1000L

    const val ACTION_FIRE = "com.jmail.android.reminders.FIRE"
    const val ACTION_DISMISS = "com.jmail.android.reminders.DISMISS"
    const val ACTION_SNOOZE = "com.jmail.android.reminders.SNOOZE"
    const val ACTION_SYNC = "com.jmail.android.reminders.SYNC"
    const val EXTRA_REMINDER = "reminder"
    const val EXTRA_EVENT_ID = "eventId"
    const val EXTRA_MINUTES = "minutes"

    /** Intent extra asking MainActivity to show the reminder sheet. */
    const val EXTRA_OPEN_REMINDERS = "com.jmail.android.OPEN_REMINDERS"

    private val lock = Any()

    /** Fetches due reminders and reschedules. Blocking; call off the main thread. */
    fun sync(context: Context) {
        val session = SessionStore(context)
        if (session.serverUrl == null || !session.isSignedIn) return
        val reminders = runCatching { JmailApi(session).dueReminders().toReminders() }
            .onFailure { Log.w(TAG, "fetching due reminders failed", it) }
            .getOrNull() ?: return
        apply(context, reminders)
    }

    fun syncAsync(context: Context, then: (() -> Unit)? = null) {
        val app = context.applicationContext
        Thread {
            sync(app)
            then?.invoke()
        }.start()
    }

    /** The reminders from the last sync whose time has come, for the in-app sheet. */
    fun showing(context: Context): List<DueReminder> {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val raw = prefs(context).getString(KEY_DUE, null) ?: return emptyList()
        return runCatching { JSONArray(raw).toReminders() }.getOrDefault(emptyList())
            .filter { it.fireAt(zone) <= now && it.end(zone) > now }
            .sortedBy { it.fireAt(zone) }
    }

    /** Forgets a reminder locally right away (after dismiss/snooze), before the next sync confirms it. */
    fun forget(context: Context, eventId: String) {
        synchronized(lock) {
            val prefs = prefs(context)
            val due = runCatching { JSONArray(prefs.getString(KEY_DUE, "[]")) }.getOrDefault(JSONArray())
            val kept = JSONArray()
            for (i in 0 until due.length()) {
                val item = due.optJSONObject(i) ?: continue
                if (item.optString("eventId") != eventId) kept.put(item)
            }
            prefs.edit().putString(KEY_DUE, kept.toString()).apply()
        }
        NotificationManagerCompat.from(context).cancel(notificationId(eventId))
    }

    private fun apply(context: Context, reminders: List<DueReminder>) = synchronized(lock) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val prefs = prefs(context)
        val previouslyScheduled = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty()
        val previouslyShown = prefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty()
        val scheduled = mutableSetOf<String>()
        val shown = mutableSetOf<String>()
        val active = reminders.filter { it.end(zone) > now }

        for (reminder in active) {
            val fireAt = reminder.fireAt(zone)
            val key = reminder.key(zone)
            if (fireAt <= now) {
                cancelAlarm(context, reminder.eventId)
                if (key !in previouslyShown) showNotification(context, reminder)
                shown += key
            } else {
                // Snoozed (or moved) since it was shown: hide it until the new time.
                if (previouslyShown.any { it.startsWith("${reminder.eventId}|") }) {
                    NotificationManagerCompat.from(context).cancel(notificationId(reminder.eventId))
                }
                scheduleAlarm(context, reminder, fireAt)
                scheduled += reminder.eventId
            }
        }

        val activeIds = active.map { it.eventId }.toSet()
        previouslyScheduled.filter { it !in scheduled }.forEach { cancelAlarm(context, it) }
        previouslyShown.map { it.substringBefore('|') }.filter { it !in activeIds }.forEach {
            // Dismissed elsewhere, deleted, or over.
            NotificationManagerCompat.from(context).cancel(notificationId(it))
        }

        prefs.edit()
            .putStringSet(KEY_SCHEDULED, scheduled)
            .putStringSet(KEY_SHOWN, shown)
            .putString(KEY_DUE, JSONArray().apply { active.forEach { put(it.toJson()) } }.toString())
            .apply()
    }

    /** Called by the alarm: show the reminder and remember it was shown. */
    fun fire(context: Context, reminder: DueReminder) = synchronized(lock) {
        val zone = ZoneId.systemDefault()
        val prefs = prefs(context)
        val shown = prefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty().toMutableSet()
        val key = reminder.key(zone)
        if (key !in shown) showNotification(context, reminder)
        shown += key
        prefs.edit()
            .putStringSet(KEY_SHOWN, shown)
            .putStringSet(KEY_SCHEDULED, prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty() - reminder.eventId)
            .apply()
    }

    /** Repeating background sync, so reminders set on the web reach the phone even without a push. */
    fun schedulePeriodicSync(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        alarms.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + PERIODIC_INTERVAL_MS,
            PERIODIC_INTERVAL_MS,
            receiverIntent(context, ACTION_SYNC, PERIODIC_REQUEST),
        )
    }

    private fun scheduleAlarm(context: Context, reminder: DueReminder, fireAt: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_REMINDER, reminder.toJson().toString())
        val pending = PendingIntent.getBroadcast(
            context,
            alarmRequestCode(reminder.eventId),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        if (exact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pending)
        }
    }

    private fun cancelAlarm(context: Context, eventId: String) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
        val pending = PendingIntent.getBroadcast(
            context,
            alarmRequestCode(eventId),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }

    private fun showNotification(context: Context, reminder: DueReminder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val start = reminder.start(zone)
        val text = listOfNotNull(relativeStart(start, now, reminder.allDay), reminder.location).joinToString(" · ")
        val id = notificationId(reminder.eventId)

        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_REMINDERS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, JmailApplication.REMINDER_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(reminder.title.ifBlank { "Untitled event" })
            .setContentText(text)
            .setWhen(start)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .addAction(0, "Dismiss", actionIntent(context, ACTION_DISMISS, reminder.eventId, id))
            .addAction(0, "Snooze 10 min", actionIntent(context, ACTION_SNOOZE, reminder.eventId, id, minutes = 10))
            // More snooze choices (5 min to 1 h, until it starts) live in the app's reminder sheet.
            .addAction(0, "Snooze…", open)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun actionIntent(context: Context, action: String, eventId: String, id: Int, minutes: Int = 0): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_EVENT_ID, eventId)
            .putExtra(EXTRA_MINUTES, minutes)
        // Distinct request codes per event and action keep the PendingIntents apart.
        val requestCode = id * 31 + action.hashCode()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun receiverIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun notificationId(eventId: String): Int = ("reminder:$eventId").hashCode()
    private fun alarmRequestCode(eventId: String): Int = ("alarm:$eventId").hashCode()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

fun JSONObject.toReminder(): DueReminder? {
    val eventId = optString("eventId").takeIf { it.isNotBlank() } ?: return null
    val startsAt = optString("startsAt").takeIf { it.isNotBlank() } ?: return null
    return DueReminder(
        eventId = eventId,
        title = optString("title"),
        location = if (isNull("location")) null else optString("location").takeIf { it.isNotBlank() },
        startsAt = startsAt,
        endsAt = optString("endsAt").ifBlank { startsAt },
        allDay = optBoolean("allDay"),
        reminderMinutes = optInt("reminderMinutes"),
        snoozedUntil = if (isNull("snoozedUntil")) null else optString("snoozedUntil").takeIf { it.isNotBlank() },
    )
}

fun JSONArray.toReminders(): List<DueReminder> =
    (0 until length()).mapNotNull { optJSONObject(it)?.toReminder() }
        .filter { runCatching { it.fireAt(ZoneId.systemDefault()) }.isSuccess }

fun DueReminder.toJson(): JSONObject =
    JSONObject()
        .put("eventId", eventId)
        .put("title", title)
        .put("location", location ?: JSONObject.NULL)
        .put("startsAt", startsAt)
        .put("endsAt", endsAt)
        .put("allDay", allDay)
        .put("reminderMinutes", reminderMinutes)
        .put("snoozedUntil", snoozedUntil ?: JSONObject.NULL)

/**
 * Alarm and notification-action receiver. Dismiss and Snooze tell the server
 * (so the web app's popup closes too), then resync.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            ReminderScheduler.ACTION_FIRE -> {
                val reminder = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER)
                    ?.let { runCatching { JSONObject(it).toReminder() }.getOrNull() } ?: return
                ReminderScheduler.fire(app, reminder)
            }
            ReminderScheduler.ACTION_DISMISS, ReminderScheduler.ACTION_SNOOZE -> {
                val eventId = intent.getStringExtra(ReminderScheduler.EXTRA_EVENT_ID) ?: return
                val minutes = intent.getIntExtra(ReminderScheduler.EXTRA_MINUTES, 10)
                val dismiss = intent.action == ReminderScheduler.ACTION_DISMISS
                ReminderScheduler.forget(app, eventId)
                val pending = goAsync()
                Thread {
                    try {
                        val api = JmailApi(SessionStore(app))
                        runCatching {
                            if (dismiss) api.dismissReminder(eventId)
                            else api.snoozeReminder(eventId, Instant.now().plusSeconds(minutes * 60L))
                        }.onFailure { Log.w("JmailReminders", "reminder action failed", it) }
                        ReminderScheduler.sync(app)
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ReminderScheduler.ACTION_SYNC -> syncInBackground(this, app)
        }
    }
}

/**
 * System broadcasts (exported): alarms don't survive a reboot, and a clock or
 * timezone change moves when reminders fire, so reschedule everything.
 */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                val app = context.applicationContext
                ReminderScheduler.schedulePeriodicSync(app)
                syncInBackground(this, app)
            }
        }
    }
}

private fun syncInBackground(receiver: BroadcastReceiver, context: Context) {
    val pending = receiver.goAsync()
    Thread {
        try {
            ReminderScheduler.sync(context)
        } finally {
            pending.finish()
        }
    }.start()
}
