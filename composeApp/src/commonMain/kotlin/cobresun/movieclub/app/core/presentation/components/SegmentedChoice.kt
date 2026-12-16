package cobresun.movieclub.app.core.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.theme.usesMaterialExpressive

/** One option of a [SegmentedChoice]. */
@Immutable
data class Choice<T>(val value: T, val label: String, val icon: ImageVector? = null)

/** Colors of a [SegmentedChoice]; color-scheme roles only. */
@Immutable
data class SegmentedChoiceColors(
    val container: Color,
    val content: Color,
    val selectedContainer: Color,
    val selectedContent: Color,
)

object SegmentedChoiceDefaults {
    /** The app's highlight on a neutral track, readable in light and dark. */
    @Composable
    fun colors(
        container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
        content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainer: Color = MaterialTheme.colorScheme.secondary,
        selectedContent: Color = MaterialTheme.colorScheme.onSecondary,
    ) = SegmentedChoiceColors(container, content, selectedContainer, selectedContent)
}

/**
 * Pick one of a few options (a view, mode or year). The single shared control for such rows:
 * Android draws Material 3 Expressive's connected button group (`ToggleButton`s whose corners
 * morph on press and selection); iOS keeps a compact pill segmented control, its own idiom.
 * [scrollable] sizes options to their labels and scrolls sideways, for long lists (years).
 * Options with icons stack the icon above the label on Android, so long labels and large text
 * still fit.
 */
@Composable
fun <T> SegmentedChoice(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    colors: SegmentedChoiceColors = SegmentedChoiceDefaults.colors(),
) {
    if (options.size < 2) return
    if (usesMaterialExpressive) ConnectedToggleButtons(options, selected, onSelect, modifier, scrollable, colors)
    else PillSegments(options, selected, onSelect, modifier, scrollable, colors)
}

@Composable
private fun <T> ConnectedToggleButtons(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    scrollable: Boolean,
    colors: SegmentedChoiceColors,
) {
    val stacked = options.any { it.icon != null }
    val toggleColors = ToggleButtonDefaults.colors(
        containerColor = colors.container,
        contentColor = colors.content,
        checkedContainerColor = colors.selectedContainer,
        checkedContentColor = colors.selectedContent,
    )
    Row(
        modifier
            .selectableGroup()
            // Equal heights when large text wraps one label onto a second line.
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier.height(IntrinsicSize.Min)),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val checked = option.value == selected
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(option.value) },
                modifier = Modifier
                    .then(if (scrollable) Modifier else Modifier.weight(1f).fillMaxHeight())
                    .then(if (stacked) Modifier.heightIn(min = 72.dp) else Modifier)
                    .semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = toggleColors,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = if (stacked) 10.dp else 8.dp),
            ) {
                if (stacked) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        option.icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(22.dp)) }
                        Text(option.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                } else {
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = if (scrollable) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> PillSegments(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    scrollable: Boolean,
    colors: SegmentedChoiceColors,
) {
    Row(
        modifier
            .clip(CircleShape)
            .background(colors.container)
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .selectableGroup()
            .padding(3.dp),
    ) {
        options.forEach { option ->
            val isSelected = option.value == selected
            val bg by animateColorAsState(if (isSelected) colors.selectedContainer else colors.selectedContainer.copy(alpha = 0f))
            val fg by animateColorAsState(if (isSelected) colors.selectedContent else colors.content)
            Box(
                Modifier
                    .then(if (scrollable) Modifier else Modifier.weight(1f))
                    .clip(CircleShape)
                    .background(bg)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(option.value) }
                    .padding(horizontal = if (scrollable) 14.dp else 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option.label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
            }
        }
    }
}
