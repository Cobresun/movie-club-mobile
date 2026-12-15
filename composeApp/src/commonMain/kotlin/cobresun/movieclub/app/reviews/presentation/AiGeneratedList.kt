package cobresun.movieclub.app.reviews.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Web `AiGeneratedList`, shared by discussion questions and fun facts: a generate button
 * until there's something, then a card whose items deal in one after another (70ms
 * apart). A regenerate dims the current set; if it fails, they stay with a note.
 *
 * [collapsible] makes the card's header fold it away (fun facts sit below the questions,
 * so a long list can be put aside without scrolling past it).
 */
@Composable
internal fun <T> AiGeneratedList(
    state: AiGenerated<T>,
    /** The card's heading: "Discussion questions". */
    title: String,
    /** What the button generates: "discussion questions". */
    what: String,
    /** The short plural for status lines: "questions". */
    noun: String,
    /** "movie", "book", "show", "episode". */
    mediaNoun: String,
    onGenerate: () -> Unit,
    collapsible: Boolean = false,
    item: @Composable (index: Int, item: T) -> Unit,
) {
    val items = state.items
    val phase = when {
        !items.isNullOrEmpty() -> "loaded"
        items != null -> "unrecognized"
        state.failed -> "error"
        else -> "idle"
    }
    AnimatedContent(
        targetState = phase,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
        modifier = Modifier.fillMaxWidth(),
        label = "ai-generated-$noun",
    ) { p ->
        when (p) {
            "loaded" -> {
                var expanded by rememberSaveable { mutableStateOf(true) }
                val open = expanded || !collapsible
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .animateContentSize(),
                ) {
                    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "ai-chevron")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (collapsible) {
                                    Modifier
                                        .clickable(role = Role.Button, onClickLabel = if (open) "Collapse" else "Expand") { expanded = !expanded }
                                        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                                } else Modifier
                            )
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                        if (collapsible) {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.rotate(chevron),
                            )
                        }
                    }
                    AnimatedVisibility(visible = open, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                            Column(
                                Modifier.graphicsLayer { alpha = if (state.isLoading) 0.5f else 1f },
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items.orEmpty().forEachIndexed { i, value ->
                                    // Keyed by content so a regenerated set remounts and deals in again.
                                    key("$i-$value") {
                                        Column(Modifier.fadeUpOnEnter(delayMillis = i * 70)) { item(i, value) }
                                    }
                                }
                            }
                            if (state.failed) {
                                Text(
                                    "Couldn't regenerate. Showing the previous $noun.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onGenerate, enabled = !state.isLoading) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (state.isLoading) "Regenerating…" else "Regenerate", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            "unrecognized" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "We couldn't recognize this $mediaNoun, so we couldn't generate $what for it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                AiShimmerButton("Generate $what", loading = false, enabled = false, onClick = onGenerate)
            }

            "error" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Couldn't generate $noun. Please try again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                AiShimmerButton("Try again", loading = state.isLoading, enabled = !state.isLoading, onClick = onGenerate)
            }

            else -> AiShimmerButton(
                if (state.isLoading) "Generating $noun…" else "Generate $what",
                loading = state.isLoading,
                enabled = !state.isLoading,
                onClick = onGenerate,
            )
        }
    }
}

/** One item's card inside the list: a quiet tile on the card's surface. */
@Composable
internal fun AiItemCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/** The AI button: a slowly turning gradient ring (web `ai-shimmer-button`), faster while loading. */
@Composable
private fun AiShimmerButton(label: String, loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "ai-shimmer")
    val angle by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (loading) 1_200 else 4_000, easing = LinearEasing)),
        label = "ai-angle",
    )
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary,
    )
    val shape = MaterialTheme.shapes.medium
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled || loading) 1f else 0.5f }
            .clip(shape)
            .drawBehind {
                rotate(angle) {
                    drawCircle(Brush.sweepGradient(colors), radius = size.maxDimension)
                }
            }
            .padding(1.5.dp),
    ) {
        Row(
            Modifier.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}
