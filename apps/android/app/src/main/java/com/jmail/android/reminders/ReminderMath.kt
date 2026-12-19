package com.jmail.android.reminders

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToLong

/** A reminder the server reports as due soon or showing (GET /api/calendar/reminders/due). */
data class DueReminder(
    val eventId: String,
    val title: String,
    val location: String?,
    val startsAt: String,
    val endsAt: String,
    val allDay: Boolean,
    val reminderMinutes: Int,
    val snoozedUntil: String?,
) {
    fun start(zone: ZoneId): Long = localTime(startsAt, allDay, zone)
    fun end(zone: ZoneId): Long = localTime(endsAt, allDay, zone)

    /** When the reminder fires: the snooze time if snoozed, else `reminderMinutes` before the start. */
    fun fireAt(zone: ZoneId): Long =
        snoozedUntil?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: (start(zone) - reminderMinutes * 60_000L)

    /** Identifies one firing; a snooze or a moved event gives a new key, so it reminds again. */
    fun key(zone: ZoneId): String = "$eventId|${fireAt(zone)}"
}

/** All-day events are stored at UTC midnight but start at local midnight (same as the web app). */
fun localTime(iso: String, allDay: Boolean, zone: ZoneId): Long {
    if (!allDay) return Instant.parse(iso).toEpochMilli()
    return LocalDate.parse(iso.take(10)).atStartOfDay(zone).toInstant().toEpochMilli()
}

/** "15 minutes before", "1 hour before", "At start of event", … as the web app labels them. */
fun reminderLabel(minutes: Int): String {
    if (minutes == 0) return "At start of event"
    fun unit(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"} before"
    return when {
        minutes % 10080 == 0 -> unit(minutes / 10080, "week")
        minutes % 1440 == 0 -> unit(minutes / 1440, "day")
        minutes % 60 == 0 -> unit(minutes / 60, "hour")
        else -> unit(minutes, "minute")
    }
}

/** "Starts in 15 min", "Started 5 min ago", … as the web app's reminder popup words it. */
fun relativeStart(start: Long, now: Long, allDay: Boolean): String {
    if (allDay) return if (start <= now) "Today, all day" else "All day, starting soon"
    val minutes = ((start - now) / 60_000.0).roundToLong()
    if (minutes == 0L) return "Starting now"
    if (minutes > 0) {
        if (minutes < 60) return "Starts in $minutes min"
        val hours = (minutes / 60.0).roundToLong()
        if (hours < 24) return "Starts in $hours h"
        return "Starts in ${(hours / 24.0).roundToLong()} days"
    }
    return if (-minutes < 60) "Started ${-minutes} min ago" else "In progress"
}

/** Reminder offsets offered when editing an event (shared REMINDER_MINUTES_OPTIONS on the server). */
val REMINDER_MINUTES_OPTIONS = listOf(0, 5, 10, 15, 30, 60, 120, 1440, 10080)

/** Snooze choices, as in the web app's reminder popup. */
val SNOOZE_MINUTES = listOf(5, 10, 15, 30, 60)

fun snoozeLabel(minutes: Int): String = if (minutes < 60) "$minutes minutes" else "${minutes / 60} hour"
