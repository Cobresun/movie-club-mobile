package cobresun.movieclub.app.dailygame.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.presentation.components.Poster
import cobresun.movieclub.app.core.presentation.components.equalColumns
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.dailygame.domain.DailyGameArchiveEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameBoard
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGameStats
import cobresun.movieclub.app.dailygame.domain.formatPuzzleDate
import cobresun.movieclub.app.dailygame.domain.untilMidnight
import cobresun.movieclub.app.theme.ReelatedColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Clock

private fun plural(count: Int, one: String, many: String) = "$count ${if (count == 1) one else many}"

/** "Solved in 4 guesses with 1 hint." */
internal fun guessSummary(board: DailyGameBoard): String {
    val guesses = plural(board.guessCount, "guess", "guesses")
    return if (board.hintCount == 0) "Solved in $guesses." else "Solved in $guesses with ${plural(board.hintCount, "hint", "hints")}."
}

/** "4 guesses · 1 hint" over the ranked list. */
internal fun countSummary(board: DailyGameBoard): String {
    val guesses = plural(board.guessCount, "guess", "guesses")
    return if (board.hintCount == 0) guesses else "$guesses · ${plural(board.hintCount, "hint", "hints")}"
}

/** The streak line while playing; today's counts once it was finished on another device. */
internal fun streakLine(stats: DailyGameStats): String {
    val run = "${plural(stats.streak, "day", "days")} in a row"
    return if (stats.finishedToday) "$run, today's included." else "$run. Solve today's to keep it going."
}

private fun formatAverage(value: Double): String {
    val tenths = (value * 10).roundToInt()
    return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
}

private data class StatTile(val label: String, val value: String, val caption: String)

private fun statTiles(stats: DailyGameStats): List<StatTile> {
    val percent = if (stats.played == 0) 0 else (stats.won * 100.0 / stats.played).roundToInt()
    return listOf(
        StatTile("Played", "${stats.played}", ""),
        StatTile("Solved", "$percent%", "${stats.won} of ${stats.played}"),
        StatTile("Streak", "${stats.streak}", "Best ${stats.best}"),
        // A player who has only given up has no average yet.
        StatTile("Avg guesses", stats.averageGuesses?.let(::formatAverage) ?: "—", "per solve"),
    )
}

/**
 * The finished game (web result section): the answer's poster as the centrepiece,
 * the player's stats in captioned tiles, sharing, a past puzzle to catch up on,
 * and the countdown to the next one. A solve on this visit bursts into confetti.
 */
@Composable
fun ResultCard(
    board: DailyGameBoard,
    stats: DailyGameStats,
    missed: DailyGameArchiveEntry?,
    /** Finished on this visit, rather than restored finished. */
    finishedNow: Boolean,
    onShare: () -> Unit,
    onCatchUp: (DailyGameArchiveEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val celebrating = finishedNow && board.solved && !reduced
    val noun = board.puzzle.mode.noun
    val pop = remember { Animatable(if (finishedNow && !reduced) 0f else 1f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, if (celebrating) spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow) else tween(300))
    }
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = pop.value.coerceIn(0f, 1f)
                    val s = if (celebrating) 0.92f + 0.08f * pop.value else 1f
                    scaleX = s
                    scaleY = s
                    translationY = (1f - pop.value) * 12.dp.toPx()
                }
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                when {
                    board.solved -> "You got it!"
                    board.fromArchive -> "Better luck next time"
                    else -> "Better luck tomorrow"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
            AnswerBox(board, noun)
            StatTiles(stats, animate = finishedNow && !reduced)
            Button(onClick = onShare, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Share result", modifier = Modifier.padding(start = 8.dp))
            }
            missed?.let { day ->
                TextButton(onClick = { onCatchUp(day) }) {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Catch up on #${day.puzzle} from ${formatPuzzleDate(day.date)}",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (!board.fromArchive) Countdown(noun)
        }
        if (celebrating) ConfettiBurst(Modifier.align(Alignment.TopCenter).padding(top = 32.dp))
    }
}

@Composable
private fun AnswerBox(board: DailyGameBoard, noun: String) {
    val shape = RoundedCornerShape(12.dp)
    val solved = board.solved
    val ring = if (solved) ReelatedColors.Hot.copy(alpha = 0.6f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
    val fill = if (solved) ReelatedColors.Hot.copy(alpha = 0.25f) else MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
    val answer = board.answer
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(2.dp, ring, shape)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!board.puzzle.answerImageUrl.isNullOrBlank()) {
            Poster(
                imageUrl = board.puzzle.answerImageUrl,
                title = answer?.title.orEmpty(),
                modifier = Modifier.width(112.dp).padding(bottom = 12.dp),
            )
        }
        Text(
            "${if (board.fromArchive) "The" else "Today's"} $noun was".uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            answer?.title.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        answer?.year?.let {
            Text("$it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (solved) {
            Text(
                guessSummary(board),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun StatTiles(stats: DailyGameStats, animate: Boolean) {
    val tiles = statTiles(stats)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "YOUR STATS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally).semantics { heading() },
        )
        // Tiles fill their cell, so a row's tiles share a height even when a label wraps.
        Grid(config = { equalColumns(2); gap(8.dp) }) {
            tiles.forEachIndexed { index, tile ->
                StatTileView(tile, index = index, animate = animate, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun StatTileView(tile: StatTile, index: Int, animate: Boolean, modifier: Modifier) {
    val pop = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(300L + index * 90L)
            pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f))
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = listOf(tile.label, tile.value, tile.caption).filter { it.isNotEmpty() }.joinToString(", ")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(tile.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            tile.value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer {
                alpha = pop.value.coerceIn(0f, 1f)
                val s = 0.6f + 0.4f * pop.value
                scaleX = s
                scaleY = s
                translationY = (1f - pop.value) * 6.dp.toPx()
            },
        )
        Text(
            tile.caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Next movie in 3:04:59", to the player's midnight. */
@Composable
private fun Countdown(noun: String) {
    val zone = remember { TimeZone.currentSystemDefault() }
    val text by produceState(untilMidnight(Clock.System.now().toLocalDateTime(zone), zone)) {
        while (true) {
            value = untilMidnight(Clock.System.now().toLocalDateTime(zone), zone)
            delay(1_000)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Next $noun in ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * The card that asks a signed-out finisher to start a club (web `StartClubCard`).
 * Starting one needs an account, so it leads to sign-up.
 */
@Composable
fun StartClubCard(mode: DailyGameMode, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
        Text(
            mode.clubPitchHeading,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            mode.clubPitchBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onStart, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Start your own club", fontWeight = FontWeight.Bold)
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 8.dp).size(18.dp))
        }
        Text("It's free.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val CONFETTI_COUNT = 22

// A fixed scatter rather than random, so every solve throws the same shape and the
// spread stays inside a phone's width (web `ConfettiBurst`).
private fun jitter(index: Int, salt: Int): Float {
    val value = sin(index * 12.9898 + salt * 78.233) * 43758.5453
    return (value - floor(value)).toFloat()
}

private class ConfettiPiece(val x: Float, val y: Float, val spin: Float, val delay: Int, val colorIndex: Int, val round: Boolean)

private val confettiPieces = List(CONFETTI_COUNT) { index ->
    val angle = (-160 + (140.0 * index) / (CONFETTI_COUNT - 1) + (jitter(index, 1) - 0.5) * 14) * (PI / 180)
    val distance = 70 + jitter(index, 2) * 60
    ConfettiPiece(
        x = (cos(angle) * distance).toFloat(),
        y = (sin(angle) * distance).toFloat(),
        spin = (jitter(index, 3) - 0.5f) * 900f,
        delay = (jitter(index, 4) * 120).roundToInt(),
        colorIndex = index % ReelatedColors.Confetti.size,
        round = index % 3 == 0,
    )
}

@Composable
private fun ConfettiBurst(modifier: Modifier = Modifier) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1600f, tween(1600, easing = androidx.compose.animation.core.LinearEasing)) }
    Canvas(modifier.size(1.dp)) {
        val unit = density
        confettiPieces.forEach { piece ->
            val t = ((time.value - piece.delay) / 1400f).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return@forEach
            // Out fast to the burst, then a slower fall and fade (web keyframes at 40%).
            val (dx, dy, spin, alpha, scale) = if (t < 0.4f) {
                val p = 1f - (1f - t / 0.4f).let { it * it * it }
                listOf(piece.x * p, piece.y * p, piece.spin * 0.5f * p, 1f, 0.4f + 0.6f * p)
            } else {
                val p = ((t - 0.4f) / 0.6f).let { it * it }
                listOf(
                    piece.x * (1f + 0.15f * p),
                    piece.y + 80f * p,
                    piece.spin * (0.5f + 0.5f * p),
                    1f - p,
                    1f - 0.2f * p,
                )
            }
            val center = Offset(dx * unit, dy * unit)
            val color = ReelatedColors.Confetti[piece.colorIndex].copy(alpha = alpha)
            rotate(spin, center) {
                val w = 6f * unit * scale
                val h = 10f * unit * scale
                if (piece.round) {
                    drawCircle(color, radius = w / 2, center = center)
                } else {
                    drawRect(color, topLeft = Offset(center.x - w / 2, center.y - h / 2), size = Size(w, h))
                }
            }
        }
    }
}
