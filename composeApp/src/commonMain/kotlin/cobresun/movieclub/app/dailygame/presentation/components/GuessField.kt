package cobresun.movieclub.app.dailygame.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.dailygame.domain.DailyGameWork
import cobresun.movieclub.app.dailygame.domain.searchPool

/**
 * The guess field and its Hint button (web `GuessInput`): matches list under the
 * field as the player types, the keyboard's Search key picks the closest match.
 * The field shakes when [shake] is bumped (a repeated guess).
 */
@Composable
fun GuessField(
    pool: List<DailyGameWork>,
    noun: String,
    canHint: Boolean,
    shake: Int,
    onPick: (DailyGameWork) -> Unit,
    onHint: () -> Unit,
    modifier: Modifier = Modifier,
    /** The field took focus or its matches appeared: room is needed above the keyboard. */
    onActive: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(query, pool) { searchPool(query, pool) }
    var focused by remember { mutableStateOf(false) }
    val hasMatches = matches.isNotEmpty()
    LaunchedEffect(focused, hasMatches) {
        if (focused) onActive()
    }
    val reduced = rememberReducedMotion()
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake > 0 && !reduced) {
            shakeOffset.animateTo(
                0f,
                keyframes {
                    durationMillis = 300
                    -6f at 60
                    6f at 120
                    -6f at 180
                    6f at 240
                },
            )
        }
    }
    fun pick(work: DailyGameWork) {
        onPick(work)
        query = ""
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Guess a $noun") },
                placeholder = { Text("Start typing a title") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { matches.firstOrNull()?.let(::pick) }),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused }
                    .graphicsLayer { translationX = shakeOffset.value * density },
            )
            FilledTonalButton(
                onClick = onHint,
                enabled = canHint,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 56.dp).padding(top = 8.dp),
            ) {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Hint", modifier = Modifier.padding(start = 6.dp))
            }
        }
        AnimatedVisibility(
            visible = matches.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
            ) {
                Column {
                    matches.forEachIndexed { index, work ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        MatchRow(work, onClick = { pick(work) })
                    }
                }
            }
        }
        if (query.trim().length > 1 && matches.isEmpty()) {
            Text(
                "No $noun in this game matches “${query.trim()}”.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MatchRow(work: DailyGameWork, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!work.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = work.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 24.dp, height = 36.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f)),
            )
        }
        Text(
            work.title + (work.year?.let { " ($it)" } ?: ""),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
