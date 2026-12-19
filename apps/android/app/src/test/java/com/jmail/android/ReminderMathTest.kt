package com.jmail.android

import com.jmail.android.reminders.DueReminder
import com.jmail.android.reminders.reminderLabel
import com.jmail.android.reminders.relativeStart
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderMathTest {
    private val chicago = ZoneId.of("America/Chicago")

    private fun reminder(startsAt: String, allDay: Boolean = false, minutes: Int = 15, snoozed: String? = null) =
        DueReminder("e1", "Standup", null, startsAt, startsAt, allDay, minutes, snoozed)

    @Test
    fun firesMinutesBeforeStart() {
        val r = reminder("2026-12-18T15:00:00.000Z")
        assertEquals(Instant.parse("2026-12-18T14:45:00Z").toEpochMilli(), r.fireAt(chicago))
    }

    @Test
    fun snoozeOverridesOffset() {
        val r = reminder("2026-12-18T15:00:00.000Z", snoozed = "2026-12-18T14:55:00.000Z")
        assertEquals(Instant.parse("2026-12-18T14:55:00Z").toEpochMilli(), r.fireAt(chicago))
    }

    @Test
    fun allDayStartsAtLocalMidnightOfItsDate() {
        // Stored at UTC midnight; in Chicago that instant is the previous evening.
        val r = reminder("2026-12-25T00:00:00.000Z", allDay = true, minutes = 0)
        val localMidnight = LocalDateTime.of(2026, 12, 25, 0, 0).atZone(chicago).toInstant().toEpochMilli()
        assertEquals(localMidnight, r.fireAt(chicago))
    }

    @Test
    fun labelsMatchWebApp() {
        assertEquals("At start of event", reminderLabel(0))
        assertEquals("15 minutes before", reminderLabel(15))
        assertEquals("1 hour before", reminderLabel(60))
        assertEquals("2 hours before", reminderLabel(120))
        assertEquals("1 day before", reminderLabel(1440))
        assertEquals("1 week before", reminderLabel(10080))
    }

    @Test
    fun relativeWording() {
        val start = 10_000_000L
        assertEquals("Starts in 15 min", relativeStart(start, start - 15 * 60_000, false))
        assertEquals("Starting now", relativeStart(start, start, false))
        assertEquals("Started 5 min ago", relativeStart(start, start + 5 * 60_000, false))
        assertEquals("Starts in 2 h", relativeStart(start, start - 120 * 60_000, false))
        assertEquals("Today, all day", relativeStart(start, start, true))
    }
}
