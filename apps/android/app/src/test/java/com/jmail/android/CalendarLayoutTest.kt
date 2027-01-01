package com.jmail.android

import com.jmail.android.calendar.CalendarEvent
import com.jmail.android.calendar.PlacedEvent
import com.jmail.android.calendar.draftAt
import com.jmail.android.calendar.draftOn
import com.jmail.android.calendar.dragRange
import com.jmail.android.calendar.eventsOn
import com.jmail.android.calendar.layoutBars
import com.jmail.android.calendar.layoutDay
import com.jmail.android.calendar.place
import com.jmail.android.calendar.weekOf
import com.jmail.android.calendar.weekStartDay
import com.jmail.android.calendar.weeksOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class CalendarLayoutTest {
    private val chicago = ZoneId.of("America/Chicago")
    private val day = LocalDate.of(2026, 12, 16)

    private fun event(title: String, start: String, end: String, allDay: Boolean = false): PlacedEvent =
        place(CalendarEvent(title, title, "", "", Instant.parse(start), Instant.parse(end), allDay, null, null), chicago)

    /** An event in local time, written as on a clock in Chicago. */
    private fun at(title: String, start: String, end: String): PlacedEvent {
        fun instant(value: String) = LocalDateTime.parse(value).atZone(chicago).toInstant().toString()
        return event(title, instant(start), instant(end))
    }

    @Test
    fun placesEventsOnTheirDays() {
        val allDay = event("all day", "2026-12-16T00:00:00Z", "2026-12-18T00:00:00Z", allDay = true)
        assertEquals(day, allDay.firstDay)
        assertEquals(day.plusDays(1), allDay.lastDay)
        assertTrue(allDay.isBar)

        val evening = at("until midnight", "2026-12-16T22:00", "2026-12-17T00:00")
        assertEquals(day, evening.lastDay)
        assertFalse(evening.isBar)
        assertTrue(at("night", "2026-12-16T22:00", "2026-12-17T02:00").occursOn(day.plusDays(1)))
        assertTrue(at("trip", "2026-12-16T10:00", "2026-12-18T10:00").isBar)
        assertEquals(day, at("no length", "2026-12-16T00:00", "2026-12-16T00:00").lastDay)

        val events = listOf(at("b", "2026-12-16T12:00", "2026-12-16T13:00"), at("a", "2026-12-16T09:00", "2026-12-16T10:00"), allDay)
        assertEquals(listOf("all day", "a", "b"), eventsOn(events, day).map { it.event.title })
    }

    @Test
    fun startsWeeksOnTheChosenDay() {
        assertEquals(LocalDate.of(2026, 12, 13), weekOf(day, weekStartDay(0)).first())
        assertEquals(LocalDate.of(2026, 12, 14), weekOf(day, weekStartDay(1)).first())
        assertEquals(LocalDate.of(2026, 12, 12), weekOf(day, weekStartDay(6)).first())
        assertEquals(LocalDate.of(2026, 12, 13), weekOf(LocalDate.of(2026, 12, 13), DayOfWeek.SUNDAY).first())

        // February 2026 starts on a Sunday and fills exactly four weeks.
        assertEquals(4, weeksOf(YearMonth.of(2026, 2), DayOfWeek.SUNDAY).size)
        val august = weeksOf(YearMonth.of(2026, 8), DayOfWeek.SUNDAY)
        assertEquals(6, august.size)
        assertEquals(LocalDate.of(2026, 7, 26), august.first().first())
        assertEquals(LocalDate.of(2026, 9, 5), august.last().last())
    }

    @Test
    fun keepsBarsApart() {
        val week = weekOf(day, DayOfWeek.SUNDAY)
        val long = event("long", "2026-12-10T00:00:00Z", "2026-12-17T00:00:00Z", allDay = true)
        val short = event("short", "2026-12-16T00:00:00Z", "2026-12-17T00:00:00Z", allDay = true)
        val later = event("later", "2026-12-17T00:00:00Z", "2026-12-30T00:00:00Z", allDay = true)
        val other = event("other", "2026-12-21T00:00:00Z", "2026-12-22T00:00:00Z", allDay = true)
        val bars = layoutBars(listOf(short, later, other, long), week).associateBy { it.event.event.title }
        assertEquals(setOf("long", "short", "later"), bars.keys)
        assertEquals(listOf(0, 3, 0), bars.getValue("long").run { listOf(from, to, lane) })
        assertEquals(listOf(3, 3, 1), bars.getValue("short").run { listOf(from, to, lane) })
        assertEquals(listOf(4, 6, 0), bars.getValue("later").run { listOf(from, to, lane) })
    }

    @Test
    fun putsOverlappingEventsSideBySide() {
        val slots = layoutDay(
            listOf(
                at("a", "2026-12-16T09:00", "2026-12-16T11:00"),
                at("b", "2026-12-16T10:00", "2026-12-16T12:00"),
                at("c", "2026-12-16T11:00", "2026-12-16T11:10"),
                at("alone", "2026-12-16T13:00", "2026-12-16T14:00"),
                at("night", "2026-12-15T23:00", "2026-12-16T01:30"),
                at("late", "2026-12-16T23:50", "2026-12-17T00:20"),
            ),
            day,
        ).associateBy { it.event.event.title }
        assertEquals(listOf(540, 660, 0, 2), slots.getValue("a").run { listOf(startMinute, endMinute, column, columns) })
        assertEquals(listOf(600, 720, 1, 2), slots.getValue("b").run { listOf(startMinute, endMinute, column, columns) })
        assertEquals(listOf(660, 690, 0, 2), slots.getValue("c").run { listOf(startMinute, endMinute, column, columns) })
        assertEquals(1, slots.getValue("alone").columns)
        assertEquals(listOf(0, 90), slots.getValue("night").run { listOf(startMinute, endMinute) })
        assertEquals(listOf(1410, 1440), slots.getValue("late").run { listOf(startMinute, endMinute) })
    }

    @Test
    fun turnsAHoldIntoTimes() {
        assertEquals(600..660, dragRange(617, null))
        assertEquals(600..705, dragRange(617, 707))
        assertEquals(600..630, dragRange(617, 612))
        assertEquals(540..630, dragRange(617, 541))
        assertEquals(1410..1440, dragRange(1439, null))
        assertEquals(0..30, dragRange(-5, -20))

        val late = draftAt(day, 1410..1440)
        assertEquals(LocalDateTime.of(2026, 12, 17, 0, 0), late.end)
    }

    @Test
    fun startsNewEventsAtASensibleTime() {
        val now = LocalDateTime.of(2026, 12, 16, 14, 20)
        assertEquals(now.withHour(15).withMinute(0), draftOn(day, now).start)
        assertEquals(day.plusDays(1).atTime(9, 0), draftOn(day.plusDays(1), now).start)
        assertEquals(day.atTime(9, 0), draftOn(day, now.withHour(23)).start)
    }
}
