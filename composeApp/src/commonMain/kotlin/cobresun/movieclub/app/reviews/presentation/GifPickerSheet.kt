package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.platform.HapticFeedback
import cobresun.movieclub.app.core.presentation.components.AnimatedImage
import cobresun.movieclub.app.core.presentation.components.AppBottomSheet
import cobresun.movieclub.app.core.presentation.components.ShimmerBox
import cobresun.movieclub.app.core.presentation.components.rememberAppSheetState
import cobresun.movieclub.app.reviews.domain.Gif
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val COLUMNS = 3

/**
 * Web `GifPicker` as a sheet: GIPHY's trending GIFs until the member types, then search
 * results, in three columns with each GIF at its own height (so captions aren't cropped).
 * Picking one slides the sheet away and hands back its id.
 */
@Composable
internal fun GifPickerSheet(
    viewModel: GifPickerViewModel,
    onSelect: (gifId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = koinInject<HapticFeedback>()
    val sheetState = rememberAppSheetState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    // The field owns its text so fast typing never races the view model's state.
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.open() }
    fun setQuery(value: String) {
        query = value
        viewModel.onQueryChange(value)
    }

    fun pick(gif: Gif) {
        haptics.performTick()
        focusManager.clearFocus()
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            onSelect(gif.id)
        }
    }

    AppBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                "Choose a GIF",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp).semantics { heading() },
            )
            OutlinedTextField(
                value = query,
                onValueChange = ::setQuery,
                placeholder = { Text("Search GIPHY") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { setQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Box(Modifier.fillMaxWidth().height(4.dp).padding(top = 2.dp)) {
                if (state.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val results = state.results) {
                    is AsyncResult.Loading -> LoadingGrid()
                    is AsyncResult.Error -> Message("Couldn't load GIFs.") {
                        TextButton(onClick = viewModel::retry) { Text("Retry") }
                    }
                    is AsyncResult.Success -> if (results.data.isEmpty()) {
                        Message("No GIFs found.")
                    } else {
                        GifGrid(results.data, onPick = ::pick)
                    }
                }
            }
            // GIPHY's attribution, as web shows it.
            Text(
                "POWERED BY GIPHY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End).padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun GifGrid(gifs: List<Gif>, onPick: (Gif) -> Unit) {
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyStaggeredGridState()
    // A new search starts at the top.
    LaunchedEffect(gifs) { gridState.scrollToItem(0) }
    LaunchedEffect(gridState.isScrollInProgress) { if (gridState.isScrollInProgress) focusManager.clearFocus() }
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(COLUMNS),
        state = gridState,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalItemSpacing = 4.dp,
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(gifs, key = { it.id }) { gif ->
            // GIPHY's own size reserves each GIF's space before it loads, so nothing reflows.
            AnimatedImage(
                url = gif.previewUrl,
                contentDescription = gif.title.ifBlank { "GIF" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(gif.width.toFloat() / gif.height)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(role = Role.Button, onClickLabel = "Choose GIF") { onPick(gif) },
            )
        }
    }
}

@Composable
private fun LoadingGrid() {
    val heights = listOf(90, 130, 110, 140, 95, 120, 105, 135, 100)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            // Screen readers hear what's happening rather than a stack of placeholders.
            .clearAndSetSemantics { contentDescription = "Loading GIFs…" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(COLUMNS) { column ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                heights.drop(column).take(4).forEach { ShimmerBox(Modifier.fillMaxWidth().height(it.dp)) }
            }
        }
    }
}

@Composable
private fun Message(text: String, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}
