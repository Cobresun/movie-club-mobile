package cobresun.movieclub.app.dailygame.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.presentation.components.AppBottomSheet
import cobresun.movieclub.app.core.presentation.components.equalColumns
import cobresun.movieclub.app.core.presentation.components.rememberAppSheetState
import cobresun.movieclub.app.dailygame.domain.CalendarDay
import cobresun.movieclub.app.dailygame.domain.CalendarMonth
import cobresun.movieclub.app.dailygame.domain.DailyGameArchiveEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DayProgress
import cobresun.movieclub.app.dailygame.domain.calendarMonths
import cobresun.movieclub.app.dailygame.domain.formatPuzzleDate
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import cobresun.movieclub.app.core.presentation.components.PageLoadingIndicator

private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

/** Six weeks always fit a month, so every page is the same height and the sheet doesn't jump. */
private const val CALENDAR_ROWS = 6
private val CELL_GAP = 4.dp

private fun DayProgress.label() = when (this) {
    DayProgress.SOLVED -> "Solved"
    DayProgress.GAVE_UP -> "Gave up"
    DayProgress.STARTED -> "In progress"
}

private fun DayProgress.icon() = when (this) {
    DayProgress.SOLVED -> Icons.Filled.Check
    DayProgress.GAVE_UP -> Icons.Outlined.Flag
    DayProgress.STARTED -> Icons.Outlined.Schedule
}

/**
 * The archive as a sheet (web `DailyGameArchiveView`): one calendar month at a time,
 * swiped between or stepped with the arrows, each past puzzle marked with how far the
 * player got. Opens on the month of [openDate], the puzzle on screen, which is ringed.
 */
@Composable
fun ArchiveSheet(
    mode: DailyGameMode,
    archive: AsyncResult<List<DailyGameArchiveEntry>>,
    playable: List<DailyGameArchiveEntry>,
    progress: Map<LocalDate, DayProgress>,
    today: LocalDate,
    openDate: LocalDate,
    onPick: (LocalDate) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberAppSheetState()
    val scope = rememberCoroutineScope()
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss(); action() }
    }
    AppBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "${mode.gameName} archive",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Missed a day? Every past ${mode.noun} is still here to guess.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                archive is AsyncResult.Loading -> Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    PageLoadingIndicator()
                }
                archive is AsyncResult.Error -> Column(
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Couldn't load the archive", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Something went wrong fetching past puzzles. Give it another try in a moment.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
                playable.isEmpty() -> Column(
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("No puzzles yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "The first ${mode.gameName} hasn't been played yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> Calendar(
                    months = remember(playable) { calendarMonths(playable) { it.date }.reversed() },
                    progress = progress,
                    today = today,
                    openDate = openDate,
                    onPick = { date -> closeThen { onPick(date) } },
                )
            }
        }
    }
}

/** [months] run oldest first, so swiping left moves on to newer months. */
@Composable
private fun Calendar(
    months: List<CalendarMonth<DailyGameArchiveEntry>>,
    progress: Map<LocalDate, DayProgress>,
    today: LocalDate,
    openDate: LocalDate,
    onPick: (LocalDate) -> Unit,
) {
    val initial = months.indexOfFirst { it.year == openDate.year && it.month == openDate.month }
        .takeIf { it >= 0 } ?: months.lastIndex
    val pager = rememberPagerState(initialPage = initial) { months.size }
    val scope = rememberCoroutineScope()
    val shown = months[pager.currentPage.coerceIn(0, months.lastIndex)]
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
            enabled = pager.currentPage > 0,
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month") }
        Text(
            shown.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(
            onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            enabled = pager.currentPage < months.lastIndex,
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month") }
    }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        WEEKDAYS.forEach {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    HorizontalPager(state = pager, pageSpacing = 16.dp, beyondViewportPageCount = 1) { page ->
        MonthGrid(months[page], progress, today, openDate, onPick)
    }
}

@Composable
private fun MonthGrid(
    month: CalendarMonth<DailyGameArchiveEntry>,
    progress: Map<LocalDate, DayProgress>,
    today: LocalDate,
    openDate: LocalDate,
    onPick: (LocalDate) -> Unit,
) {
    Grid(
        config = {
            equalColumns(7)
            gap(CELL_GAP)
            // Square cells, and all six rows even in a five-week month.
            val cell = (constraints.maxWidth.toDp() - CELL_GAP * 6) / 7
            repeat(CALENDAR_ROWS) { row(cell) }
        },
    ) {
        month.days.forEachIndexed { i, day ->
            val cell = month.leadingBlanks + i
            Box(Modifier.gridItem(row = cell / 7 + 1, column = cell % 7 + 1).fillMaxSize()) {
                DayCell(
                    day,
                    progress[day.date],
                    isToday = day.date == today,
                    isOpen = day.date == openDate,
                    onPick = onPick,
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    day: CalendarDay<DailyGameArchiveEntry>,
    progress: DayProgress?,
    isToday: Boolean,
    isOpen: Boolean,
    onPick: (LocalDate) -> Unit,
) {
    val entry = day.entry
    if (entry == null) {
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(
                "${day.day}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.bodyMedium.fontSize),
            )
        }
        return
    }
    val shape = RoundedCornerShape(10.dp)
    val label = listOfNotNull(
        "#${entry.puzzle}",
        formatPuzzleDate(entry.date),
        if (isToday) "Today" else null,
        progress?.label(),
    ).joinToString(", ")
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (isOpen) Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, shape) else Modifier)
            .clickable(role = Role.Button) { onPick(day.date) }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = isOpen
            },
    ) {
        // The label above already reads the puzzle number and progress, so at large text
        // sizes the cell can drop the second line and keep the day readable.
        DayCellStack(
            day = {
                Text(
                    "${day.day}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.bodyMedium.fontSize),
                )
            },
            extra = {
                if (progress != null) {
                    Icon(progress.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                } else {
                    Text(
                        "#${entry.puzzle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            },
        )
    }
}

/**
 * The day centred in its square cell with [extra] (puzzle number or progress icon) under
 * it, or the day alone when both don't fit (large text): never clipped, never taller
 * than the cell.
 */
@Composable
private fun DayCellStack(day: @Composable () -> Unit, extra: @Composable () -> Unit) {
    Layout(contents = listOf(day, extra), modifier = Modifier.fillMaxSize()) { (dayMeasurables, extraMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val dayPlaceable = dayMeasurables.firstOrNull()?.measure(loose)
        val extraPlaceable = extraMeasurables.firstOrNull()?.measure(loose)
            ?.takeIf { it.width <= constraints.maxWidth && (dayPlaceable?.height ?: 0) + it.height <= constraints.maxHeight }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        layout(width, height) {
            val total = (dayPlaceable?.height ?: 0) + (extraPlaceable?.height ?: 0)
            var y = (height - total) / 2
            listOfNotNull(dayPlaceable, extraPlaceable).forEach {
                it.place((width - it.width) / 2, y)
                y += it.height
            }
        }
    }
}
