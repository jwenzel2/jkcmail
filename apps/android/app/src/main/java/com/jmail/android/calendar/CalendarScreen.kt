package com.jmail.android.calendar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jmail.android.cleanString
import com.jmail.android.data.JmailApi
import com.jmail.android.objects
import com.jmail.android.push.MailEvents
import com.jmail.android.reminders.ReminderScheduler
import com.jmail.android.runOnMain
import com.jmail.android.shareAttachment
import com.jmail.android.ui.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal enum class CalendarView { Month, Week, Day, Agenda }

private fun parseEvent(json: JSONObject): CalendarEvent? = runCatching {
    CalendarEvent(
        id = json.getString("id"),
        title = json.cleanString("title") ?: "Untitled event",
        description = json.cleanString("description").orEmpty(),
        location = json.cleanString("location").orEmpty(),
        startsAt = Instant.parse(json.getString("startsAt")),
        endsAt = Instant.parse(json.getString("endsAt")),
        allDay = json.optBoolean("allDay"),
        recurrence = json.cleanString("recurrence"),
        reminderMinutes = if (json.isNull("reminderMinutes")) null else json.getInt("reminderMinutes"),
    )
}.getOrNull()

/** The events of the months from [from] up to, not including, [to]. */
private class LoadedEvents(val from: YearMonth, val to: YearMonth, val events: List<PlacedEvent>)

/** What is being created or changed. */
private class Editing(val event: CalendarEvent?, val draft: EventDraft)

// ---- Pages ----------------------------------------------------------------------

private val FIRST_MONTH: YearMonth = YearMonth.of(1970, 1)
private const val MONTHS = 200 * 12

/** The days a view shows at once, as numbered pages to swipe through. */
private class Pages(val view: CalendarView, val first: DayOfWeek) {
    private val origin = startOfWeek(FIRST_MONTH.atDay(1), first)
    val count: Int = if (view == CalendarView.Month) MONTHS else pageOf(FIRST_MONTH.plusMonths(MONTHS.toLong()).atDay(1))

    fun pageOf(day: LocalDate): Int = when (view) {
        CalendarView.Month -> ChronoUnit.MONTHS.between(FIRST_MONTH, YearMonth.from(day)).toInt()
        CalendarView.Week -> Math.floorDiv(ChronoUnit.DAYS.between(origin, day), 7L).toInt()
        else -> ChronoUnit.DAYS.between(origin, day).toInt()
    }

    fun month(page: Int): YearMonth = FIRST_MONTH.plusMonths(page.toLong())

    fun days(page: Int): List<LocalDate> =
        if (view == CalendarView.Week) weekOf(origin.plusWeeks(page.toLong()), first) else listOf(origin.plusDays(page.toLong()))

    /** The day to select on a page that was swiped to. */
    fun dayOn(page: Int, previous: LocalDate, today: LocalDate): LocalDate = when {
        pageOf(today) == page -> today
        view == CalendarView.Month -> month(page).let { it.atDay(minOf(previous.dayOfMonth, it.lengthOfMonth())) }
        else -> previous.plusDays((page - pageOf(previous)) * if (view == CalendarView.Week) 7L else 1L)
    }
}

// ---- Screen -----------------------------------------------------------------------

@Composable
internal fun CalendarScreen(api: JmailApi) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    var view by remember { mutableStateOf(CalendarView.entries.firstOrNull { it.name == api.calendarView } ?: CalendarView.Month) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var loaded by remember { mutableStateOf<LoadedEvents?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var opened by remember { mutableStateOf<PlacedEvent?>(null) }
    var choosingDate by remember { mutableStateOf(false) }
    val timeScroll = with(LocalDensity.current) {
        // Late in the day, the working hours still say more than the night.
        rememberScrollState((HOUR_HEIGHT * (now.hour - 1).coerceIn(0, 8)).roundToPx())
    }

    // Load again only when the months in view, and those next to them, aren't there yet.
    val month = YearMonth.from(selected)
    val covered = loaded?.let { it.from <= month.minusMonths(1) && it.to >= month.plusMonths(3) } ?: false
    var loadedNonce by remember { mutableIntStateOf(-1) }
    LaunchedEffect(if (covered) null else month, reload) {
        if (covered && loadedNonce == reload) return@LaunchedEffect
        val nonce = reload
        loading = true
        error = null
        val from = month.minusMonths(3)
        val to = month.plusMonths(13)
        try {
            val events = withContext(Dispatchers.IO) {
                // All-day events start up to 14 hours off local midnight.
                fun edge(at: YearMonth, slack: Long) = at.atDay(1).plusDays(slack).atStartOfDay(zone).toInstant().toString()
                api.events(edge(from, -1), edge(to, 1)).objects().mapNotNull(::parseEvent).map { place(it, zone) }
            }
            loaded = LoadedEvents(from, to, events)
            loadedNonce = nonce
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            error = failure.message ?: "The calendar could not be loaded."
        }
        loading = false
    }
    LaunchedEffect(Unit) { MailEvents.calendarChanged.collect { reload++ } }
    LifecycleResumeEffect(Unit) {
        // Not the first time: it is being loaded anyway.
        if (loaded != null) reload++
        onPauseOrDispose {}
    }

    fun exportAll() {
        Thread {
            val result = runCatching { api.exportCalendar() }
            runOnMain {
                result.mapCatching { shareAttachment(context, "jmail-calendar.ics", "text/calendar", it) }.onFailure { error = it.message }
            }
        }.start()
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        notice = "Importing..."
        Thread {
            val result = runCatching {
                val content = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: error("Could not read this file.")
                api.importCalendar(content).optInt("imported")
            }
            result.onSuccess { ReminderScheduler.syncAsync(context) }
            runOnMain {
                notice = null
                result.onSuccess {
                    notice = "Imported $it event${if (it == 1) "" else "s"}."
                    reload++
                }.onFailure { error = "Could not import this calendar file. ${it.message.orEmpty()}" }
            }
        }.start()
    }
    LaunchedEffect(notice) {
        if (notice?.startsWith("Imported") == true) {
            delay(5_000)
            notice = null
        }
    }

    fun show(next: CalendarView) {
        view = next
        api.calendarView = next.name
    }
    val create = { draft: EventDraft -> editing = Editing(null, draft) }

    editing?.let { target ->
        EventEditor(api, target.event, target.draft, close = { editing = null }) { day ->
            editing = null
            selected = day
            reload++
        }
        return
    }

    val first = weekStartDay(CalendarSettings.weekStart)
    val pages = remember(view, first) { Pages(view, first) }
    val events = loaded?.events.orEmpty()
    Column(Modifier.fillMaxSize()) {
        CalendarHeader(
            title = selected.format(DateTimeFormatter.ofPattern(if (view == CalendarView.Day) "EEE, MMM d, yyyy" else "MMMM yyyy")),
            view = view,
            onView = ::show,
            onTitle = { choosingDate = true },
            onStep = if (view == CalendarView.Agenda) null else { step -> selected = pages.dayOn(pages.pageOf(selected) + step, selected, today) },
            onToday = { selected = LocalDate.now() },
            onRefresh = { reload++ },
            onImport = { importer.launch(arrayOf("text/calendar", "text/x-vcalendar", "application/octet-stream", "*/*")) },
            onExport = ::exportAll,
        )
        Box(Modifier.height(2.dp)) { if (loading) LinearProgressIndicator(Modifier.fillMaxWidth()) }
        notice?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary) }
        error?.let {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { reload++ }) { Text("Try again") }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (view == CalendarView.Agenda) {
                key(selected) { Agenda(selected, today, events, loaded != null, { opened = it }, { create(draftOn(it, LocalDateTime.now())) }) }
            } else {
                key(view, first) {
                    Pager(pages, selected, today, { selected = it }) { page ->
                        if (view == CalendarView.Month) {
                            MonthPage(
                                pages.month(page),
                                first,
                                selected,
                                today,
                                events,
                                onSelect = { selected = it },
                                onOpenDay = {
                                    selected = it
                                    show(CalendarView.Day)
                                },
                                onCreate = { create(draftOn(it, LocalDateTime.now())) },
                                onEvent = { opened = it },
                            )
                        } else {
                            TimeGrid(
                                remember(page) { pages.days(page) },
                                events,
                                now,
                                timeScroll,
                                onDay = {
                                    selected = it
                                    show(CalendarView.Day)
                                },
                                onEvent = { opened = it },
                                onCreate = create,
                            )
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = { create(draftOn(selected, LocalDateTime.now())) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) { Icon(Icons.Default.Add, "New event") }
        }
    }

    opened?.let { placed ->
        EventSheet(
            api,
            placed,
            close = { opened = null },
            edit = {
                opened = null
                editing = Editing(placed.event, draftOn(placed.firstDay, now))
            },
            changed = {
                opened = null
                reload++
            },
        )
    }
    if (choosingDate) {
        DatePickerModal(selected, { choosingDate = false }) {
            selected = it
            choosingDate = false
        }
    }
}

/** Swipes between pages, keeping the page and the selected day in step. */
@Composable
private fun Pager(pages: Pages, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit, content: @Composable (Int) -> Unit) {
    val target = pages.pageOf(selected).coerceIn(0, pages.count - 1)
    val state = rememberPagerState(target) { pages.count }
    val current by rememberUpdatedState(selected)
    val currentToday by rememberUpdatedState(today)
    val select by rememberUpdatedState(onSelect)
    LaunchedEffect(target) {
        if (state.currentPage == target) return@LaunchedEffect
        if (kotlin.math.abs(state.currentPage - target) == 1) state.animateScrollToPage(target) else state.scrollToPage(target)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.settledPage }.collect { page ->
            if (page != pages.pageOf(current)) select(pages.dayOn(page, current, currentToday))
        }
    }
    HorizontalPager(state, Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) { content(it) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarHeader(
    title: String,
    view: CalendarView,
    onView: (CalendarView) -> Unit,
    onTitle: () -> Unit,
    onStep: ((Int) -> Unit)?,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Go to a date", onClick = onTitle)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Default.ArrowDropDown, null)
            }
            if (onStep != null) {
                IconButton(onClick = { onStep(-1) }) { Icon(Icons.Default.ChevronLeft, "Previous ${view.name.lowercase()}") }
                IconButton(onClick = { onStep(1) }) { Icon(Icons.Default.ChevronRight, "Next ${view.name.lowercase()}") }
            }
            IconButton(onClick = onToday) { Icon(Icons.Default.Today, "Jump to today") }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Calendar options") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    listOf(
                        Triple("Refresh", Icons.Default.Refresh, onRefresh),
                        Triple("Import .ics", Icons.Default.FileUpload, onImport),
                        Triple("Export calendar", Icons.Default.FileDownload, onExport),
                    ).forEach { (label, icon, action) ->
                        DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) }, onClick = {
                            menuOpen = false
                            action()
                        })
                    }
                }
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 6.dp)) {
            CalendarView.entries.forEachIndexed { index, entry ->
                SegmentedButton(
                    selected = view == entry,
                    onClick = { onView(entry) },
                    shape = SegmentedButtonDefaults.itemShape(index, CalendarView.entries.size),
                    icon = {},
                ) { Text(entry.name, maxLines = 1) }
            }
        }
    }
}

// ---- Month --------------------------------------------------------------------------

private val LANE_HEIGHT = 17.dp
private val NUMBER_HEIGHT = 28.dp

/** A month, with the selected day's events below it where there is room. */
@Composable
private fun MonthPage(
    month: YearMonth,
    first: DayOfWeek,
    selected: LocalDate,
    today: LocalDate,
    events: List<PlacedEvent>,
    onSelect: (LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onCreate: (LocalDate) -> Unit,
    onEvent: (PlacedEvent) -> Unit,
) {
    val weeks = remember(month, first) { weeksOf(month, first) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val withList = maxHeight >= 460.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                weeks.first().forEach {
                    Text(
                        it.format(DateTimeFormatter.ofPattern("EEE")),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(Modifier.fillMaxWidth().weight(1.9f)) {
                weeks.forEach { week ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MonthWeek(week, month, selected, today, events, Modifier.weight(1f), if (withList) onSelect else onOpenDay, onCreate)
                }
            }
            if (withList) {
                HorizontalDivider()
                DayList(selected, today, events, Modifier.weight(1f), onOpenDay, onCreate, onEvent)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthWeek(
    week: List<LocalDate>,
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    events: List<PlacedEvent>,
    modifier: Modifier,
    onSelect: (LocalDate) -> Unit,
    onCreate: (LocalDate) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val bars = remember(week, events) { layoutBars(events, week) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth / 7
        val lanes = ((maxHeight - NUMBER_HEIGHT) / LANE_HEIGHT).toInt().coerceAtLeast(0)
        Row(Modifier.fillMaxSize()) {
            week.forEach { day ->
                val count = bars.count { day in it.event.firstDay..it.event.lastDay }
                val label = day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) +
                    if (count == 0) "" else ", $count event${if (count == 1) "" else "s"}"
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .combinedClickable(
                            onClickLabel = "Show events",
                            onLongClickLabel = "New event",
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCreate(day)
                            },
                            onClick = { onSelect(day) },
                        )
                        .semantics { contentDescription = label }
                        .padding(top = 1.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    DayNumber(day, day == today, day == selected, faded = YearMonth.from(day) != month)
                    // Too little room for any title, as in landscape: a dot still tells there is something.
                    if (lanes == 0 && count > 0) {
                        Box(Modifier.offset(x = 18.dp, y = 10.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
        // Drawn above the days but not touchable, so that a tap or hold always means the day.
        week.forEachIndexed { index, day ->
            val here = bars.filter { index in it.from..it.to }
            // The last line tells how many more there are, unless they all fit.
            val fits = (here.maxOfOrNull { it.lane } ?: -1) < lanes
            val hidden = if (fits) 0 else here.count { it.lane >= lanes - 1 }
            if (hidden > 0 && lanes > 0) {
                Text(
                    "+$hidden",
                    Modifier.offset(x = width * index, y = NUMBER_HEIGHT + LANE_HEIGHT * (lanes - 1)).width(width),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (YearMonth.from(day) == month) 1f else 0.6f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        bars.forEach { bar ->
            val crowded = (bar.from..bar.to).any { index -> bars.any { index in it.from..it.to && it.lane >= lanes } }
            if (bar.lane >= (if (crowded) lanes - 1 else lanes)) return@forEach
            val outside = YearMonth.from(week[bar.from]) != month && YearMonth.from(week[bar.to]) != month
            EventBar(
                bar.event,
                Modifier
                    .offset(x = width * bar.from, y = NUMBER_HEIGHT + LANE_HEIGHT * bar.lane)
                    .width(width * (bar.to - bar.from + 1))
                    .height(LANE_HEIGHT)
                    .padding(horizontal = 1.dp, vertical = 0.5.dp)
                    .alpha(if (outside) 0.5f else 1f),
            )
        }
    }
}

// ---- Lists of events --------------------------------------------------------------------

@Composable
private fun DayList(
    day: LocalDate,
    today: LocalDate,
    events: List<PlacedEvent>,
    modifier: Modifier,
    onOpenDay: (LocalDate) -> Unit,
    onCreate: (LocalDate) -> Unit,
    onEvent: (PlacedEvent) -> Unit,
) {
    val onDay = remember(events, day) { eventsOn(events, day) }
    // Room at the end for the button that floats above the list.
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                dayTitle(day, today),
                Modifier.fillMaxWidth().clickable(onClickLabel = "Show day") { onOpenDay(day) }.padding(vertical = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = if (day == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (onDay.isEmpty()) {
            item {
                Text(
                    "Nothing planned. Hold a day to add an event.",
                    Modifier.fillMaxWidth().combinedClickable(onLongClick = { onCreate(day) }, onClick = {}),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(onDay, key = { it.event.id }) { EventRow(it, onEvent, eventTimeOn(it, day, TimeFormat.use24Hour)) }
    }
}

private fun dayTitle(day: LocalDate, today: LocalDate): String {
    val date = day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEEE, MMMM d" else "EEEE, MMMM d, yyyy"))
    return when (ChronoUnit.DAYS.between(today, day)) {
        0L -> "Today · $date"
        1L -> "Tomorrow · $date"
        -1L -> "Yesterday · $date"
        else -> date
    }
}

@Composable
private fun EventRow(placed: PlacedEvent, onEvent: (PlacedEvent) -> Unit, time: String) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = { onEvent(placed) }, shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(width = 4.dp, height = 36.dp), shape = RoundedCornerShape(2.dp), color = colors.primary) {}
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(placed.event.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val location = placed.event.location.ifBlank { null }?.let { " · $it" }.orEmpty()
                Text(
                    time + location,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (placed.event.recurrence != null) Icon(Icons.Default.Repeat, "Repeats", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            if (placed.event.reminderMinutes != null) {
                Icon(Icons.Default.Notifications, "Has a reminder", Modifier.padding(start = 6.dp).size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
    }
}

/** Everything from a day on, by day. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Agenda(
    from: LocalDate,
    today: LocalDate,
    events: List<PlacedEvent>,
    ready: Boolean,
    onEvent: (PlacedEvent) -> Unit,
    onCreate: (LocalDate) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // An event of several days is listed once, on the first of them that is shown.
    val days = remember(events, from) {
        events.filter { it.lastDay >= from }.sortedWith(EVENT_ORDER).groupBy { maxOf(it.firstDay, from) }.toSortedMap().toList()
    }
    if (days.isEmpty()) {
        if (ready) {
            Text(
                "No events from ${from.format(DateTimeFormatter.ofPattern("MMMM d"))} on.",
                Modifier.fillMaxWidth().padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEach { (day, onDay) ->
            item(key = day.toString()) {
                Text(
                    dayTitle(day, today),
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onLongClickLabel = "New event",
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCreate(day)
                            },
                            onClick = {},
                        )
                        .padding(top = 10.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (day == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            items(onDay, key = { it.event.id }) { placed ->
                EventRow(
                    placed,
                    onEvent,
                    if (placed.firstDay == placed.lastDay) eventTimeOn(placed, day, TimeFormat.use24Hour) else eventTimeText(placed, TimeFormat.use24Hour),
                )
            }
        }
    }
}
