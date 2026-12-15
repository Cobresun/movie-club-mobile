package cobresun.movieclub.app.dailygame.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.dailygame.domain.RankedGuess
import cobresun.movieclub.app.dailygame.domain.Temperature
import cobresun.movieclub.app.dailygame.domain.YearDirection
import cobresun.movieclub.app.theme.LocalDarkTheme
import cobresun.movieclub.app.theme.ReelatedColors
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

/** How a row enters when it was just guessed: the full show, a plain slide in, or none. */
enum class Arrival { FEATURED, QUIET, NONE }

fun Temperature.barColor(): Color = when (this) {
    Temperature.HOT -> ReelatedColors.Hot.copy(alpha = 0.4f)
    Temperature.WARM -> ReelatedColors.Warm.copy(alpha = 0.3f)
    Temperature.COLD -> ReelatedColors.Cold.copy(alpha = 0.25f)
}

private fun Temperature.label() = when (this) {
    Temperature.HOT -> "Hot"
    Temperature.WARM -> "Warm"
    Temperature.COLD -> "Cold"
}

/**
 * One guess on the board (web `GuessRow`): a closeness bar behind its poster and
 * title, the rank, and the clue chips. The closer the guess, the bigger its
 * entrance: cold slides in, warm pops, hot pops harder, the answer flares.
 */
@Composable
fun GuessRow(
    guess: RankedGuess,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    arrival: Arrival = Arrival.NONE,
    closestYet: Boolean = false,
    /** Bumped to replay a flash on the row, as when the player guesses it again. */
    nudge: Int = 0,
) {
    val reduced = rememberReducedMotion()
    val answer = guess.work.rank == 1
    val featured = arrival == Arrival.FEATURED && !reduced
    val quiet = arrival == Arrival.QUIET && !reduced
    val startScale = when {
        !featured -> 1f
        answer || guess.temperature == Temperature.HOT -> 0.86f
        guess.temperature == Temperature.WARM -> 0.94f
        else -> 1f
    }
    val slides = quiet || (featured && guess.temperature == Temperature.COLD && !answer)
    val scale = remember { Animatable(startScale) }
    val alpha = remember { Animatable(if (featured || quiet) 0f else 1f) }
    val offset = remember { Animatable(if (slides) -8f else 0f) }
    val bar = remember { Animatable(if (featured) 0f else 1f) }
    val flare = remember { Animatable(0f) }
    val rankScale = remember { Animatable(if (featured) 0.5f else 1f) }
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { alpha.animateTo(1f, tween(300)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
            launch { offset.animateTo(0f, tween(300)) }
            launch { bar.animateTo(1f, tween(600)) }
            if (featured) {
                launch {
                    kotlinx.coroutines.delay(350)
                    rankScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                }
                if (answer || guess.temperature == Temperature.HOT) {
                    launch {
                        kotlinx.coroutines.delay(150)
                        flare.snapTo(1f)
                        flare.animateTo(0f, tween(if (answer) 1400 else 1100, easing = LinearEasing))
                    }
                }
            }
        }
    }
    val nudgeFlash = remember { Animatable(0f) }
    LaunchedEffect(nudge) {
        if (nudge > 0 && !reduced) {
            nudgeFlash.snapTo(1f)
            nudgeFlash.animateTo(0f, tween(600))
        }
    }

    val shape = RoundedCornerShape(12.dp)
    val ring = MaterialTheme.colorScheme.secondary
    val flareColor = if (answer) ring else ReelatedColors.Hot
    val barColor = guess.temperature.barColor()
    val title = guess.work.title
    val yearText = guess.work.year?.let { " ($it)" }.orEmpty()
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                val s = scale.value * (1f + 0.025f * nudgeFlash.value)
                scaleX = s
                scaleY = s
                translationY = offset.value * density
            }
            .then(
                if (flare.value > 0f) Modifier.border((2 + (1 - flare.value) * 6).dp, flareColor.copy(alpha = flare.value * 0.8f), shape)
                else Modifier
            )
            .then(if (nudgeFlash.value > 0f) Modifier.border(2.dp, ring.copy(alpha = nudgeFlash.value * 0.8f), shape) else Modifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(if (highlighted) Modifier.border(2.dp, ring, shape) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append("$title$yearText, ${if (answer) "got it" else guess.temperature.label()}, number ${guess.work.rank}")
                    if (guess.hint) append(", hint")
                    if (closestYet) append(", closest yet")
                    if (guess.clues.isNotEmpty()) append(". ").append(guess.clues.joinToString(", ") { it.text })
                }
            },
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val width = size.width * maxOf(0.04f, guess.closeness) * bar.value
                    drawRect(barColor, size = size.copy(width = width))
                }
        )
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!guess.work.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = guess.work.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 40.dp, height = 60.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f)),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            buildTitle(title, yearText),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (guess.hint) {
                            SmallChip("Hint", MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f), MaterialTheme.colorScheme.secondary)
                        }
                        if (closestYet) {
                            val dark = LocalDarkTheme.current
                            SmallChip(
                                "Closest yet",
                                ReelatedColors.Hot.copy(alpha = 0.3f),
                                if (dark) ReelatedColors.HotTextDark else ReelatedColors.HotTextLight,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (answer) "Got it" else guess.temperature.label()).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "#${guess.work.rank}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .graphicsLayer {
                                    scaleX = rankScale.value
                                    scaleY = rankScale.value
                                },
                        )
                    }
                }
                if (guess.clues.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        guess.clues.forEach { clue ->
                            val bg = MaterialTheme.colorScheme.background.copy(alpha = if (clue.shared) 0.7f else 0.3f)
                            val fg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (clue.shared) 0.85f else 0.6f)
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                clue.direction?.let { direction ->
                                    Icon(
                                        when (direction) {
                                            YearDirection.LATER -> Icons.Filled.ArrowUpward
                                            YearDirection.EARLIER -> Icons.Filled.ArrowDownward
                                            YearDirection.SAME -> Icons.Outlined.EventAvailable
                                        },
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(clue.text, style = MaterialTheme.typography.labelMedium, color = fg)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun buildTitle(title: String, year: String) = androidx.compose.ui.text.buildAnnotatedString {
    append(title)
    if (year.isNotEmpty()) {
        pushStyle(
            androidx.compose.ui.text.SpanStyle(
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        )
        append(year)
        pop()
    }
}

@Composable
private fun SmallChip(text: String, background: Color, content: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = content,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
