package com.jmail.android.calendar

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

// What goes where in the calendar, without any drawing.

data class CalendarEvent(
    val id: String,
    val title: String,
    val description: String,
    val location: String,
    /** As the server stores them: all-day events run from UTC midnight to UTC midnight. */
    val startsAt: Instant,
    val endsAt: Instant,
    val allDay: Boolean,
    val recurrence: String?,
    val reminderMinutes: Int?,
)

/** An event in local time. */
class PlacedEvent(val event: CalendarEvent, val start: LocalDateTime, val end: LocalDateTime) {
    val firstDay: LocalDate = start.toLocalDate()

    /** An event that ends at midnight isn't on the day that starts then. */
    val lastDay: LocalDate = maxOf(firstDay, end.minusNanos(1).toLocalDate())

    /** Shown as a bar across days rather than at its time. */
    val isBar: Boolean = event.allDay || ChronoUnit.MINUTES.between(start, end) >= MINUTES_PER_DAY

    fun occursOn(day: LocalDate): Boolean = day in firstDay..lastDay
}

fun place(event: CalendarEvent, zone: ZoneId): PlacedEvent {
    // An all-day event is on its date wherever the phone is.
    val local = if (event.allDay) ZoneOffset.UTC else zone
    val start = LocalDateTime.ofInstant(event.startsAt, local)
    return PlacedEvent(event, start, maxOf(start, LocalDateTime.ofInstant(event.endsAt, local)))
}

/** Bars first, then by time. */
val EVENT_ORDER: Comparator<PlacedEvent> =
    compareBy<PlacedEvent> { !it.isBar }.thenBy { it.start }.thenByDescending { it.end }.thenBy { it.event.title }

fun eventsOn(events: List<PlacedEvent>, day: LocalDate): List<PlacedEvent> = events.filter { it.occursOn(day) }.sortedWith(EVENT_ORDER)

// ---- Days and weeks ------------------------------------------------------------

/** The first day of the week, from the preference shared with the web app: 0 is Sunday. */
fun weekStartDay(preference: Int): DayOfWeek = if (preference == 0) DayOfWeek.SUNDAY else DayOfWeek.of(preference.coerceIn(1, 7))

fun startOfWeek(day: LocalDate, first: DayOfWeek): LocalDate = day.minusDays(((day.dayOfWeek.value - first.value + 7) % 7).toLong())

fun weekOf(day: LocalDate, first: DayOfWeek): List<LocalDate> = startOfWeek(day, first).let { start -> List(7) { start.plusDays(it.toLong()) } }

/** The weeks that have a day of the month in them. */
fun weeksOf(month: YearMonth, first: DayOfWeek): List<List<LocalDate>> =
    generateSequence(startOfWeek(month.atDay(1), first)) { it.plusWeeks(1) }
        .takeWhile { it <= month.atEndOfMonth() }
        .map { weekOf(it, first) }
        .toList()

// ---- Bars across a row of days ---------------------------------------------------

/** An event in a row of days: columns [from] to [to], in the row's line [lane]. */
class Bar(val event: PlacedEvent, val from: Int, val to: Int, val lane: Int)

/** Gives every event of these consecutive days a line, so that none overlap and each keeps its line across days. */
fun layoutBars(events: List<PlacedEvent>, days: List<LocalDate>): List<Bar> {
    val taken = mutableListOf<BooleanArray>()
    return events
        .filter { it.firstDay <= days.last() && it.lastDay >= days.first() }
        // The ones already running come first, then the longest.
        .sortedWith(
            compareBy<PlacedEvent> { maxOf(it.firstDay, days.first()) }
                .thenByDescending { ChronoUnit.DAYS.between(it.firstDay, it.lastDay) }
                .then(EVENT_ORDER),
        )
        .map { event ->
            val from = maxOf(0, ChronoUnit.DAYS.between(days.first(), event.firstDay).toInt())
            val to = minOf(days.lastIndex, ChronoUnit.DAYS.between(days.first(), event.lastDay).toInt())
            var lane = taken.indexOfFirst { line -> (from..to).none { line[it] } }
            if (lane == -1) {
                lane = taken.size
                taken += BooleanArray(days.size)
            }
            (from..to).forEach { taken[lane][it] = true }
            Bar(event, from, to, lane)
        }
}

// ---- Times of a day ----------------------------------------------------------------

const val MINUTES_PER_DAY = 24 * 60

/** An event at its time of a day, sharing the width with [columns] - 1 others. */
class Slot(val event: PlacedEvent, val startMinute: Int, val endMinute: Int, val column: Int, val columns: Int)

/** Places a day's timed events; ones that overlap go side by side. */
fun layoutDay(events: List<PlacedEvent>, day: LocalDate, minimumMinutes: Int = 30): List<Slot> {
    class Piece(val event: PlacedEvent, val start: Int, val end: Int, var column: Int = 0)

    val pieces = events.filter { !it.isBar && it.occursOn(day) }.map { event ->
        val start = if (event.firstDay < day) 0 else event.start.toLocalTime().toSecondOfDay() / 60
        val end = if (event.lastDay > day) MINUTES_PER_DAY else ChronoUnit.MINUTES.between(day.atStartOfDay(), event.end).toInt()
        // A short event still needs room for its title.
        val shownStart = minOf(start, MINUTES_PER_DAY - minimumMinutes)
        Piece(event, shownStart, maxOf(end, shownStart + minimumMinutes))
    }.sortedWith(compareBy<Piece> { it.start }.thenByDescending { it.end })

    val slots = mutableListOf<Slot>()
    val group = mutableListOf<Piece>()
    fun finishGroup() {
        val columns = (group.maxOfOrNull { it.column } ?: 0) + 1
        group.forEach { slots += Slot(it.event, it.start, it.end, it.column, columns) }
        group.clear()
    }
    for (piece in pieces) {
        if (group.isNotEmpty() && group.maxOf { it.end } <= piece.start) finishGroup()
        val busy = group.filter { it.end > piece.start }.map { it.column }.toSet()
        piece.column = generateSequence(0) { it + 1 }.first { it !in busy }
        group += piece
    }
    finishGroup()
    return slots
}

/** The times chosen by holding at minute [anchor] of a day and dragging to [current]; an hour without dragging. */
fun dragRange(anchor: Int, current: Int?): IntRange {
    val step = 15
    val start = (anchor / 30 * 30).coerceIn(0, MINUTES_PER_DAY - 30)
    if (current == null) return start..minOf(start + 60, MINUTES_PER_DAY)
    val at = Math.round(current.coerceIn(0, MINUTES_PER_DAY) / step.toFloat()) * step
    return if (at < start) at..start + 30 else start..maxOf(at, start + 30)
}

// ---- New events ----------------------------------------------------------------------

/** What a new event starts out as. */
data class EventDraft(val start: LocalDateTime, val end: LocalDateTime, val allDay: Boolean = false)

/** A new event on a day: at the next full hour if that is today, else at 9. */
fun draftOn(day: LocalDate, now: LocalDateTime): EventDraft {
    val next = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
    val start = if (day == now.toLocalDate() && next.toLocalDate() == day) next else day.atTime(LocalTime.of(9, 0))
    return EventDraft(start, start.plusHours(1))
}

fun draftAt(day: LocalDate, minutes: IntRange): EventDraft =
    day.atStartOfDay().let { EventDraft(it.plusMinutes(minutes.first.toLong()), it.plusMinutes(minutes.last.toLong())) }
