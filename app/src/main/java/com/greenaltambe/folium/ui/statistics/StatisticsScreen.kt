package com.greenaltambe.folium.ui.statistics

import androidx.compose.foundation.layout.windowInsetsPadding
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.greenaltambe.folium.data.goalStreak
import com.greenaltambe.folium.data.daysSoFar
import com.greenaltambe.folium.data.moon.MOON
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import com.greenaltambe.folium.ui.reader.components.SavedEmpty
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.data.backTo
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import com.greenaltambe.folium.ui.navigation.LocalMenuPages
import com.greenaltambe.folium.ui.navigation.Page
import com.greenaltambe.folium.ui.navigation.PagesMenu
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.BookTime
import com.greenaltambe.folium.data.Period
import com.greenaltambe.folium.data.Span
import com.greenaltambe.folium.data.booksIn
import com.greenaltambe.folium.data.change
import com.greenaltambe.folium.data.currentStreak
import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.dictionary.dayAfter
import com.greenaltambe.folium.data.duration
import com.greenaltambe.folium.data.finished
import com.greenaltambe.folium.data.longestStreak
import com.greenaltambe.folium.data.partsOf
import com.greenaltambe.folium.data.periodOf
import com.greenaltambe.folium.data.timeByDay
import com.greenaltambe.folium.data.timeIn
import com.greenaltambe.folium.data.wordsPerMinute
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.TitleIsland
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private fun written(pattern: String, time: Long) =
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(time))

/** What has been read, and when. [books] is null while the library is being read. */
@Composable
fun StatisticsScreen(
    books: List<ShelvedBook>?,
    onOpen: (String) -> Unit, // a book, by its address
    navigationBar: @Composable () -> Unit,
) {
    val container = (LocalContext.current.applicationContext as FoliumApplication).container
    val all by remember(container) { container.readingSessionDao.observeAll() }
        .collectAsState(null as List<ReadingSession>?)
    val preferences = container.readerPreferencesRepository
    val recording by remember(preferences) { preferences.recordReadingFlow }.collectAsState(true)
    val scope = rememberCoroutineScope()

    var span by rememberSaveable { mutableStateOf(Span.WEEK) }
    var back by rememberSaveable { mutableIntStateOf(0) }
    var day by remember { mutableStateOf<Long?>(null) } // the one opened from the calendar
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    // a new day may have begun while the app was away
    LifecycleResumeEffect(all) {
        now = System.currentTimeMillis()
        onPauseOrDispose {}
    }
    val done = remember(books) {
        books.orEmpty().filter { it.status == ReadStatus.FINISHED }
            .mapNotNull { it.book.contentHash }.toSet()
    }
    val byHash = remember(books) {
        books.orEmpty().mapNotNull { shelved -> shelved.book.contentHash?.let { it to shelved } }
            .toMap()
    }

    val scroll = rememberScrollState()
    val scrolled = remember { mutableStateOf(false) }
    LaunchedEffect(scroll) { snapshotFlow { scroll.value > 0 }.collect { scrolled.value = it } }

    Scaffold(
        bottomBar = navigationBar,
        topBar = {
            Box {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.steadyStatusBars)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                )
                CompositionLocalProvider(LocalScrolled provides scrolled) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.steadyStatusBars)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        // reached from the menu, it offers the same menu to move on from
                        val offers = Page.STATISTICS in LocalMenuPages.current
                        var choosing by remember { mutableStateOf(false) }
                        TitleIsland(
                            "Statistics",
                            caret = offers,
                            open = choosing,
                            onClick = if (offers) ({ choosing = true }) else null,
                        ) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(Ph.ChartBar, contentDescription = null)
                                PagesMenu(choosing, Page.STATISTICS, offset = (-2).dp) {
                                    choosing = false
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        val sessions = all ?: return@Scaffold
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(top = padding.calculateTopPadding())
                .padding(bottom = padding.calculateBottomPadding())
                .padding(16.dp),
        ) {
            if (!recording) Card {
                Text("Reading time is not being recorded, so nothing new is counted.")
                BouncyChip(
                    onClick = { scope.launch { preferences.setRecordReading(true) } },
                    selected = true,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Record reading time") }
            }
            if (sessions.isEmpty()) {
                Text(
                    "Nothing to show yet. Time is counted as you read.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                )
                return@Column
            }

            val goal by remember(preferences) { preferences.dailyGoalFlow }.collectAsState(null as Int?)
            goal?.let { minutes ->
                Today(sessions, minutes, now) { scope.launch { preferences.setDailyGoal(it) } }
            }

            val period = periodOf(span, back, now)
            val parts = remember(span, period) { partsOf(span, period) }
            val times = remember(sessions, parts) { parts.map { timeIn(sessions, it) } }
            // the bar in hand: today's, or for a time gone by the fullest
            var picked by remember(span, period) {
                mutableIntStateOf(
                    parts.indexOfFirst { now in it }.takeIf { it >= 0 }
                        ?: times.indices.maxByOrNull { times[it] } ?: 0
                )
            }
            SlidingTabs(
                titles = Span.entries.map { it.label },
                selected = span.ordinal,
                onSelected = {
                    // stays with what was being looked at
                    val at = parts.getOrNull(picked)?.start ?: period.start
                    span = Span.entries[it]
                    back = backTo(span, minOf(at, now), now)
                },
            )
            val first = sessions.first().startedAt
            Stepper(
                title = periodName(span, back, period),
                earlier = if (period.start > first) ({ back++ }) else null,
                later = if (back > 0) ({ back-- }) else null,
                home = if (back > 0) ({ back = 0 }) else null,
            )
            Total(sessions, span, back, now)
            Chart(span, parts, times, picked.coerceIn(parts.indices)) { picked = it }
            Tiles(sessions, done, period, parts, span, now)
            // for a year, the month touched in the chart
            val shown = if (span == Span.YEAR) parts.getOrNull(picked)?.start ?: period.start
            else minOf(now, period.end - 1)
            Month(sessions, shown, now) { day = it }
            YearPlot(sessions, shown, now) { day = it }
            Books(booksIn(sessions, period), period, byHash, onOpen)
            AllTime(sessions, done)
        }
    }

    DaySheet(
        day, all.orEmpty(), byHash,
        onOpen = {
            day = null
            onOpen(it)
        },
    ) { day = null }
}

private fun periodName(span: Span, back: Int, period: Period): String = when {
    back == 0 -> "This ${span.label.lowercase()}"
    back == 1 -> "Last ${span.label.lowercase()}"
    span == Span.WEEK -> "${written("d MMM", period.start)} – ${written("d MMM", period.end - 1)}"
    span == Span.MONTH -> written("LLLL yyyy", period.start)
    else -> written("yyyy", period.start)
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) { content() }
    }
}

@Composable
private fun Stepper(
    title: String, earlier: (() -> Unit)?, later: (() -> Unit)?, home: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // held in place when there is nowhere to go, so the name does not shift
        Box(Modifier.size(48.dp)) {
            if (earlier != null) BouncyToolbarButton(Ph.ArrowLeft, "Earlier", earlier, compact = true)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (home == null) Modifier
                    else Modifier.clickable(onClickLabel = "Go to today", onClick = home)
                )
                .padding(vertical = 12.dp)
                .semantics { heading() },
        )
        Box(Modifier.size(48.dp)) {
            if (later != null) BouncyToolbarButton(Ph.ArrowRight, "Later", later, compact = true)
        }
    }
}

@Composable
private fun Total(sessions: List<ReadingSession>, span: Span, back: Int, now: Long) {
    val total = timeIn(sessions, periodOf(span, back, now))
    val more = change(sessions, span, back, now)
    val name = span.label.lowercase()
    val than = if (back == 0) "by this point last $name" else "the $name before"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Text(
            duration(total),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            when {
                more / 60_000 == 0L -> "About the same as $than"
                more > 0 -> "▲ ${duration(more)} more than $than"
                else -> "▼ ${duration(-more)} less than $than"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// a bar to a day, or to a month of a year; the one in hand says what it stands for
@Composable
private fun Chart(
    span: Span, parts: List<Period>, times: List<Long>, picked: Int, onPick: (Int) -> Unit,
) {
    val most = times.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val read = times.filter { it > 0 }
    val usual = if (read.isEmpty()) 0L else read.sum() / read.size
    fun name(part: Period) =
        written(if (span == Span.YEAR) "LLLL" else "EEEE d MMMM", part.start)
    val pick by rememberUpdatedState(onPick)
    // wherever the finger is along the chart, however thin the bars
    fun under(x: Float, width: Int) =
        (x / width * parts.size).toInt().coerceIn(parts.indices)

    Card {
        Column {
            Text(
                "${name(parts[picked])} · ${duration(times[picked])}",
                style = MaterialTheme.typography.titleSmall,
            )
            if (usual > 0) Text(
                "Line: ${duration(usual)} on average, when read",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val gap = if (parts.size > 12) 2.dp else 8.dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(116.dp)
                .pointerInput(parts.size) { detectTapGestures { pick(under(it.x, size.width)) } }
                .pointerInput(parts.size) {
                    detectHorizontalDragGestures { change, _ ->
                        pick(under(change.position.x, size.width))
                    }
                },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxSize(),
            ) {
                parts.forEachIndexed { at, part ->
                    val said = "${name(part)}, ${duration(times[at])}"
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = said
                                selected = at == picked
                                onClick { pick(at); true }
                            },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                // a stub where there was nothing, so the day is still there
                                .height(4.dp + 112.dp * (times[at].toFloat() / most))
                                .background(
                                    when {
                                        at == picked -> MaterialTheme.colorScheme.primary
                                        times[at] > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    CircleShape,
                                )
                        )
                    }
                }
            }
            if (usual > 0) Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp + 112.dp * (usual.toFloat() / most))
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.clearAndSetSemantics {},
        ) {
            parts.forEachIndexed { at, part ->
                // a month of days has room for only some of its numbers
                val label = when (span) {
                    Span.WEEK -> written("EEEEE", part.start)
                    Span.MONTH -> if (at % 7 == 0) (at + 1).toString() else ""
                    Span.YEAR -> written("LLLLL", part.start)
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Tiles(
    sessions: List<ReadingSession>, marked: Set<String>, period: Period, parts: List<Period>,
    span: Span, now: Long,
) {
    val days = remember(sessions, period) { timeByDay(sessions).filterKeys { it in period } }
    val done = remember(sessions, marked, period) {
        finished(sessions, marked).values.count { it in period }
    }
    val long = remember(period, now) { daysSoFar(period, now) }
    val of = if (now in period) "Of $long so far" else "Of $long"
    val streak = remember(sessions, now) { currentStreak(sessions, now) }
    val longest = remember(sessions) { longestStreak(sessions) }
    fun days(many: Int) = if (many == 1) "1 day" else "$many days"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(Ph.Sun, "Current streak", days(streak), "Longest ${days(longest)}")
            Tile(Ph.Clock, "Days read", days(days.size), of)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(
                Ph.Timer, "Average a day",
                duration(if (days.isEmpty()) 0 else days.values.sum() / days.size),
                "On days you read",
            )
            Tile(Ph.Check, "Finished", if (done == 1) "1 book" else "$done books")
        }
        val speed = remember(sessions, period) { wordsPerMinute(sessions, period) }
        // time brought over from elsewhere comes without the words read in it
        val untold = remember(sessions, period) {
            val read = sessions.filter { it.startedAt in period }
            read.isNotEmpty() && read.all { it.pacedMillis == null }
        }
        Row {
            Tile(
                Ph.BookOpen, "Reading speed",
                speed?.let { "$it words a minute" }
                    ?: if (untold) "Not measured" else "Not enough yet",
                when {
                    speed != null -> "Estimated from your page turns"
                    untold -> "Not measured for this time"
                    else -> "Needs a few minutes of reading"
                },
            )
        }
    }
}

@Composable
private fun RowScope.Tile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    note: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    icon, contentDescription = null, Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            // held even when empty, so that tiles side by side stand level
            Text(
                note.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnItsOwn() {
    Text(
        "Only this card has moved; the figures above have not. Tap the title for today.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// a day is shaded against the fullest of its year, so it looks the same wherever it is shown
private fun fullest(times: Map<Long, Long>, at: Long): Long {
    val year = periodOf(Span.YEAR, 0, at)
    return times.entries.maxOfOrNull { if (it.key in year) it.value else 1L }
        ?.coerceAtLeast(1L) ?: 1L
}

// the month of the period in view, each day the darker for the longer it was read on
@Composable
private fun Month(sessions: List<ReadingSession>, of: Long, now: Long, onDay: (Long) -> Unit) {
    // follows the period in view, until stepped away from it
    val start = remember(of) { periodOf(Span.MONTH, 0, of).start }
    var at by rememberSaveable(start) { mutableStateOf(start) }
    val month = remember(at) { periodOf(Span.MONTH, 0, at) }
    val first = sessions.firstOrNull()?.startedAt ?: now
    val days = remember(month) { partsOf(Span.MONTH, month) }
    val times = remember(sessions) { timeByDay(sessions) }
    val most = remember(times, month) { fullest(times, month.start) }
    val before = Calendar.getInstance().run {
        timeInMillis = month.start
        (get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    }
    val week = periodOf(Span.WEEK, 0, now).start

    Card {
        Stepper(
            title = written("LLLL yyyy", month.start),
            earlier = if (month.start > first) ({ at = periodOf(Span.MONTH, 1, month.start).start })
            else null,
            later = if (month.end <= now) ({ at = month.end }) else null,
            home = if (now in month) null else ({ at = periodOf(Span.MONTH, 0, now).start }),
        )
        if (at != start) OnItsOwn()
        Row(Modifier.clearAndSetSemantics {}) {
            repeat(7) {
                Text(
                    written("EEEEE", dayAfter(week, it)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val cells: List<Period?> = List(before) { null } + days
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { cell ->
                        if (cell == null) Spacer(Modifier.weight(1f))
                        else Day(cell.start, times[cell.start] ?: 0L, most, now, onDay)
                    }
                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Day(day: Long, time: Long, most: Long, now: Long, onDay: (Long) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    // three shades, each with writing that can be read on it
    val shade = shadeOf(time, most)
    val today = day == dayAfter(now, 0)
    val said = "${written("EEEE d MMMM", day)}, " + if (time > 0) duration(time) else "nothing read"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(primary.copy(alpha = SHADES[shade]))
            .then(if (today) Modifier.border(2.dp, primary, CircleShape) else Modifier)
            .selectable(selected = false, enabled = day <= now) { onDay(day) }
            .semantics { contentDescription = said },
    ) {
        Text(
            written("d", day),
            style = MaterialTheme.typography.labelMedium,
            color = when {
                shade == 3 -> MaterialTheme.colorScheme.onPrimary
                day > now -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private val SQUARE = 16.dp
private val BETWEEN = 3.dp
private val SHADES = floatArrayOf(0f, 0.18f, 0.36f, 1f)

private fun shadeOf(time: Long, most: Long) = when {
    time <= 0 -> 0
    time * 3 <= most -> 1
    time * 3 <= most * 2 -> 2
    else -> 3
}

/**
 * The whole year at a glance: a column to a week, the darker the longer read. A screen reader is
 * given the sum of it; the days themselves are in the calendar above, large enough to touch.
 */
@Composable
private fun YearPlot(sessions: List<ReadingSession>, of: Long, now: Long, onDay: (Long) -> Unit) {
    val start = remember(of) { periodOf(Span.YEAR, 0, of).start }
    var at by rememberSaveable(start) { mutableStateOf(start) }
    val year = remember(at) { periodOf(Span.YEAR, 0, at) }
    val first = sessions.firstOrNull()?.startedAt ?: now
    val times = remember(sessions) { timeByDay(sessions) }
    val days = remember(year) { partsOf(Span.MONTH, year) }
    val weeks = remember(days) {
        val before = Calendar.getInstance().run {
            timeInMillis = year.start
            (get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
        }
        (List<Period?>(before) { null } + days).chunked(7)
    }
    val most = remember(times, year) { fullest(times, year.start) }
    val read = days.count { (times[it.start] ?: 0L) > 0 }
    val name = written("yyyy", year.start)
    val said = "$name at a glance: read on $read days, " + duration(timeIn(sessions, year))
    val across = rememberScrollState()
    // opens on the latest weeks, not on January
    val here = weeks.indexOfLast { week -> week.any { it != null && it.start <= now } }
    val step = with(LocalDensity.current) { (SQUARE + BETWEEN).roundToPx() }
    LaunchedEffect(year, across.maxValue) {
        across.scrollTo(((here - 12).coerceAtLeast(0) * step).coerceAtMost(across.maxValue))
    }

    Card {
        Stepper(
            title = "$name at a glance",
            earlier = if (year.start > first) ({ at = periodOf(Span.YEAR, 1, year.start).start })
            else null,
            later = if (year.end <= now) ({ at = year.end }) else null,
            home = if (now in year) null else ({ at = periodOf(Span.YEAR, 0, now).start }),
        )
        if (at != start) OnItsOwn()
        Text(
            "Read on $read days",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { contentDescription = said },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(BETWEEN),
            modifier = Modifier.horizontalScroll(across).clearAndSetSemantics {},
        ) {
            weeks.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(BETWEEN)) {
                    // the month's name over the week it starts in, let run into the next ones
                    val first = week.firstOrNull { it != null && written("d", it.start) == "1" }
                    Box(Modifier.width(SQUARE).height(18.dp)) {
                        if (first != null) Text(
                            written("LLL", first.start),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                        )
                    }
                    repeat(7) { at ->
                        val cell = week.getOrNull(at)
                        val shade = shadeOf(cell?.let { times[it.start] } ?: 0L, most)
                        Box(
                            Modifier
                                .size(SQUARE)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        cell == null -> Color.Transparent
                                        shade == 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        else -> MaterialTheme.colorScheme.primary.copy(alpha = SHADES[shade])
                                    }
                                )
                                .then(
                                    if (cell == null || cell.start > now) Modifier
                                    else Modifier.clickable { onDay(cell.start) }
                                )
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        ) {
            Text("Less", style = MaterialTheme.typography.labelSmall)
            SHADES.forEachIndexed { at, alpha ->
                Box(
                    Modifier
                        .size(12.dp)
                        .background(
                            if (at == 0) MaterialTheme.colorScheme.surfaceContainerHighest
                            else MaterialTheme.colorScheme.primary.copy(alpha = alpha),
                            RoundedCornerShape(3.dp),
                        )
                )
            }
            Text("More", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Books(
    read: List<BookTime>, period: Period, byHash: Map<String, ShelvedBook>,
    onOpen: (String) -> Unit,
) {
    if (read.isEmpty()) return
    var all by rememberSaveable(period.start, period.end) { mutableStateOf(false) }
    Card {
        Text(
            "Books",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        (if (all) read else read.take(5)).forEach { BookLine(it, byHash[it.bookHash], onOpen) }
        if (read.size > 5) BouncyChip(onClick = { all = !all }, modifier = Modifier.fillMaxWidth()) {
            Text(if (all) "Show fewer" else "Show all ${read.size}")
        }
    }
}

private val GOALS = listOf(10, 15, 20, 30, 45, 60, 90)

// today against the goal, if one is set, and where to set it
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Today(sessions: List<ReadingSession>, goal: Int, now: Long, onGoal: (Int) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val read = remember(sessions, now) { timeByDay(sessions)[dayAfter(now, 0)] ?: 0L }
    val run = remember(sessions, goal, now) { goalStreak(sessions, goal, now) }
    Card {
        if (goal > 0) {
            val aim = goal * 60_000L
            val met = read >= aim
            val days = if (run == 1) "1 day" else "$run days"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Ring((read.toFloat() / aim).coerceAtMost(1f), met)
                Column {
                    Text(
                        "Today",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "${duration(read)} of ${duration(aim)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        listOfNotNull(
                            if (met) "Goal met" else "${duration(aim - read)} to go",
                            if (run > 0) "$days in a row" else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (choosing) FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (GOALS + 0).forEach { minutes ->
                BouncyChip(
                    onClick = {
                        onGoal(minutes)
                        choosing = false
                    },
                    selected = minutes == goal,
                ) { Text(if (minutes == 0) "No goal" else "$minutes min") }
            }
        } else BouncyChip(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (goal > 0) "Change goal" else "Set a daily reading goal")
        }
    }
}

// how much of the goal is done, with a tick once all of it is
@Composable
private fun Ring(filled: Float, met: Boolean) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val done = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(84.dp).clearAndSetSemantics {},
    ) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val line = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, useCenter = false, style = line)
            if (filled > 0f) drawArc(done, -90f, 360f * filled, useCenter = false, style = line)
        }
        if (met) Icon(Ph.Check, contentDescription = null, Modifier.size(32.dp), tint = done)
        else Text("${(filled * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
    }
}

// everything there is, whatever period is in view above
@Composable
private fun AllTime(sessions: List<ReadingSession>, marked: Set<String>) {
    val total = remember(sessions) { sessions.sumOf { it.millis } }
    val days = remember(sessions) { timeByDay(sessions).size }
    val done = remember(sessions, marked) { finished(sessions, marked).size }
    val since = sessions.firstOrNull()?.startedAt ?: return
    Card {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(
                "All time",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                duration(total),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "${if (days == 1) "1 day" else "$days days"} read · " +
                        "${if (done == 1) "1 book" else "$done books"} finished · " +
                        "since ${written("d MMMM yyyy", since)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BookLine(read: BookTime, shelved: ShelvedBook?, onOpen: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (shelved == null) Modifier
                else Modifier.clickable(onClickLabel = "Open") { onOpen(shelved.book.uri) }
            )
            .semantics(mergeDescendants = true) {},
    ) {
        val size = Modifier.size(40.dp, 60.dp).clearAndSetSemantics {}
        // small corners for a small cover: the shelf's would cut into the picture
        val corners = RoundedCornerShape(4.dp)
        if (shelved != null) Cover(shelved.book, size, shape = corners)
        else Box(size.background(MaterialTheme.colorScheme.surfaceContainerHighest, corners))
        Column(Modifier.weight(1f)) {
            Text(
                shelved?.book?.title
                    // brought over from elsewhere, and only its file's name known
                    ?: read.bookHash.takeIf { it.startsWith(MOON) }?.removePrefix(MOON)
                    ?: "A book no longer here",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    duration(read.millis),
                    read.fraction?.let { "${(it * 100).toInt()}% reached" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DaySheet(
    day: Long?, // its start; null closes the sheet
    sessions: List<ReadingSession>,
    byHash: Map<String, ShelvedBook>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(day) }
    if (day != null) last = day
    val shown = last ?: return
    val period = Period(shown, dayAfter(shown, 1))
    val read = booksIn(sessions, period)

    ReaderSheet(
        visible = day != null,
        onDismiss = onDismiss,
        heightFraction = 0.6f,
        header = { SheetTitle(written("EEEE d MMMM", shown)) },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                // left still when empty, so that the note can stand in the middle
                .then(if (read.isEmpty()) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            if (read.isEmpty()) SavedEmpty(Ph.BookOpen, "Nothing read on this day")
            else {
                Text(duration(timeIn(sessions, period)), style = MaterialTheme.typography.headlineSmall)
                read.forEach { BookLine(it, byHash[it.bookHash], onOpen) }
            }
        }
    }
}
