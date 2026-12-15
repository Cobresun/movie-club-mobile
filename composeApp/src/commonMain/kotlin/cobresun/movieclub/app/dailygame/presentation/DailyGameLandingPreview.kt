package cobresun.movieclub.app.dailygame.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.dailygame.domain.DAILY_GAME_NAME
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.preview
import cobresun.movieclub.app.dailygame.domain.rankGuess
import cobresun.movieclub.app.dailygame.presentation.components.GuessRow

/**
 * The landing page's Reelated section (web `LandingDailyGamePreview`): each mode's
 * tagline and sample guesses, and a way to play today's puzzle without an account.
 */
@Composable
fun DailyGameLandingPreview(onPlay: (DailyGameMode) -> Unit, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableStateOf(DailyGameMode.MOVIE) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "FREE DAILY GAME",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                DAILY_GAME_NAME,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            SingleChoiceSegmentedButtonRow {
                DailyGameMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = mode == selected,
                        onClick = { selected = mode },
                        shape = SegmentedButtonDefaults.itemShape(index, DailyGameMode.entries.size),
                        // The card is secondaryContainer, the default selected colour: invert the
                        // chosen mode instead, as web does.
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.inverseSurface,
                            activeContentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        icon = {},
                        label = { Text(mode.label) },
                    )
                }
            }
            AnimatedContent(
                targetState = selected,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "reelated-preview",
            ) { mode ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        mode.tagline,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = { onPlay(mode) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 52.dp)) {
                        Text("Play today’s ${mode.noun}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Sample guesses, closest first",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val samples = remember(mode) {
                                val preview = mode.preview
                                preview.guesses.map { rankGuess(it, preview.poolSize, hint = false, answerYear = preview.answerYear) }
                            }
                            samples.forEach { GuessRow(it) }
                        }
                    }
                }
            }
        }
    }
}
