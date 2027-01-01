package com.jmail.android.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jmail.android.mail.timePattern
import com.jmail.android.ui.TimeFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal val HOUR_HEIGHT = 56.dp
private val GUTTER = 52.dp
private val BAR_HEIGHT = 22.dp
private const val MAX_BAR_LANES = 4
private val NOW_COLOR = Color(0xFFE53935)

private val minuteHeight = HOUR_HEIGHT / 60

/** The days of a week, or a single one, by the hour. Hold an empty spot to add an event there. */
@Composable
internal fun TimeGrid(
    days: List<LocalDate>,
    events: List<PlacedEvent>,
    now: LocalDateTime,
    /** Shared, so that other weeks show the same hours. */
    scroll: ScrollState,
    onDay: (LocalDate) -> Unit,
    onEvent: (PlacedEvent) -> Unit,
    onCreate: (EventDraft) -> Unit,
) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxSize()) {
        if (days.size > 1) {
            Row(Modifier.fillMaxWidth().padding(start = GUTTER)) {
                days.forEach { DayHeading(it, it == now.toLocalDate(), Modifier.weight(1f)) { onDay(it) } }
            }
        }
        AllDayBars(days, events, onDay, onEvent, onCreate)
        HorizontalDivider(color = line)
        // Room at the end for the button that floats above the grid.
        Row(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 88.dp)) {
            Hours()
            days.forEach { day ->
                DayColumn(
                    day,
                    remember(events, day) { layoutDay(events, day) },
                    if (day == now.toLocalDate()) now.toLocalTime() else null,
                    compact = days.size > 1,
                    Modifier.weight(1f),
                    onEvent,
                    onCreate,
                )
            }
        }
    }
}

@Composable
private fun DayHeading(day: LocalDate, today: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Show day", onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            day.format(DateTimeFormatter.ofPattern("EEE")),
            style = MaterialTheme.typography.labelSmall,
            color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DayNumber(day, today, selected = false)
    }
}

@Composable
internal fun DayNumber(day: LocalDate, today: Boolean, selected: Boolean, faded: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(
            when {
                today -> colors.primary
                selected -> colors.primaryContainer
                else -> Color.Transparent
            },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Normal,
            color = when {
                today -> colors.onPrimary
                selected -> colors.onPrimaryContainer
                faded -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                else -> colors.onSurface
            },
        )
    }
}

/** An event drawn as a colored bar with its title. All-day ones stand out from those at a time. */
@Composable
internal fun EventBar(placed: PlacedEvent, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        placed.event.title,
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (placed.isBar) colors.primary else colors.primaryContainer)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        color = if (placed.isBar) colors.onPrimary else colors.onPrimaryContainer,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AllDayBars(
    days: List<LocalDate>,
    events: List<PlacedEvent>,
    onDay: (LocalDate) -> Unit,
    onEvent: (PlacedEvent) -> Unit,
    onCreate: (EventDraft) -> Unit,
) {
    val bars = remember(events, days) { layoutBars(events.filter { it.isBar }, days) }
    val lanes = (bars.maxOfOrNull { it.lane } ?: -1) + 1
    // A single day has nowhere else to show the rest.
    val shown = if (days.size == 1) lanes else minOf(lanes, MAX_BAR_LANES)
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth()) {
        Text(
            "All day",
            Modifier.width(GUTTER).padding(top = 5.dp, end = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        BoxWithConstraints(Modifier.weight(1f).height(BAR_HEIGHT * (shown + if (shown < lanes) 1 else 0).coerceAtLeast(1) + 4.dp)) {
            val width = maxWidth / days.size
            Row(Modifier.fillMaxSize()) {
                days.forEach { day ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().combinedClickable(
                            onClickLabel = "Show day",
                            onLongClickLabel = "New all-day event",
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCreate(draftOn(day, day.minusDays(1).atStartOfDay()).copy(allDay = true))
                            },
                            onClick = { onDay(day) },
                        ).semantics { contentDescription = "All day, ${day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))}" },
                    )
                }
            }
            bars.filter { it.lane < shown }.forEach { bar ->
                EventBar(
                    bar.event,
                    Modifier
                        .offset(x = width * bar.from, y = BAR_HEIGHT * bar.lane + 2.dp)
                        .width(width * (bar.to - bar.from + 1))
                        .height(BAR_HEIGHT)
                        .padding(1.dp)
                        .clickable { onEvent(bar.event) },
                )
            }
            days.forEachIndexed { index, _ ->
                val hidden = bars.count { it.lane >= shown && index in it.from..it.to }
                if (hidden > 0) {
                    Text(
                        "+$hidden",
                        Modifier.offset(x = width * index, y = BAR_HEIGHT * shown + 2.dp).width(width),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun Hours() {
    val format = remember(TimeFormat.use24Hour) { DateTimeFormatter.ofPattern(if (TimeFormat.use24Hour) "HH:mm" else "h a") }
    Box(Modifier.width(GUTTER).height(HOUR_HEIGHT * 24)) {
        for (hour in 1..23) {
            Text(
                LocalTime.of(hour, 0).format(format),
                Modifier.fillMaxWidth().offset(y = HOUR_HEIGHT * hour - 8.dp).padding(end = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate,
    slots: List<Slot>,
    now: LocalTime?,
    compact: Boolean,
    modifier: Modifier,
    onEvent: (PlacedEvent) -> Unit,
    onCreate: (EventDraft) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val create by rememberUpdatedState(onCreate)
    // The new event being drawn by holding and dragging.
    var drawn by remember { mutableStateOf<IntRange?>(null) }
    val time = remember(TimeFormat.use24Hour) { DateTimeFormatter.ofPattern(timePattern(TimeFormat.use24Hour)) }

    BoxWithConstraints(modifier.height(HOUR_HEIGHT * 24)) {
        val width = maxWidth
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    for (hour in 0..23) {
                        val y = (HOUR_HEIGHT * hour).toPx()
                        drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y))
                    }
                    drawLine(colors.outlineVariant, Offset.Zero, Offset(0f, size.height))
                }
                .pointerInput(day) {
                    fun minuteAt(y: Float): Int = (y / minuteHeight.toPx()).toInt()
                    var anchor = 0
                    var moved = false
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            anchor = minuteAt(it.y)
                            moved = false
                            drawn = dragRange(anchor, null)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, _ ->
                            val minute = minuteAt(change.position.y)
                            // A finger is never perfectly still: keep the hour until it clearly moves.
                            if (moved || kotlin.math.abs(minute - anchor) >= 15) {
                                moved = true
                                drawn = dragRange(anchor, minute)
                            }
                        },
                        onDragEnd = {
                            drawn?.let { create(draftAt(day, it)) }
                            drawn = null
                        },
                        onDragCancel = { drawn = null },
                    )
                }
                .semantics { contentDescription = "${day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))}. Hold to add an event." },
        )
        slots.forEach { slot ->
            val column = (width - 2.dp) / slot.columns
            Column(
                Modifier
                    .offset(x = column * slot.column + 1.dp, y = minuteHeight * slot.startMinute)
                    .width(column)
                    .height(minuteHeight * (slot.endMinute - slot.startMinute))
                    .padding(1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primaryContainer)
                    .clickable { onEvent(slot.event) }
                    .padding(horizontal = if (compact) 3.dp else 8.dp, vertical = 2.dp),
            ) {
                Text(
                    slot.event.event.title,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    color = colors.onPrimaryContainer,
                    maxLines = if (slot.endMinute - slot.startMinute < 60) 1 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact && slot.endMinute - slot.startMinute >= 60) {
                    val location = slot.event.event.location.ifBlank { null }?.let { " · $it" }.orEmpty()
                    Text(
                        eventTimeOn(slot.event, day, TimeFormat.use24Hour) + location,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        drawn?.let { range ->
            val draft = draftAt(day, range)
            Box(
                Modifier
                    .offset(y = minuteHeight * range.first)
                    .fillMaxWidth()
                    .height(minuteHeight * (range.last - range.first))
                    .padding(1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primary.copy(alpha = 0.85f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    if (compact) draft.start.format(time) else "${draft.start.format(time)} – ${draft.end.format(time)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimary,
                )
            }
        }
        now?.let {
            val y = minuteHeight * (it.toSecondOfDay() / 60)
            Box(Modifier.offset(y = y - 1.dp).fillMaxWidth().height(2.dp).background(NOW_COLOR))
            Box(Modifier.offset(x = (-4).dp, y = y - 4.dp).size(8.dp).clip(CircleShape).background(NOW_COLOR))
        }
    }
}
