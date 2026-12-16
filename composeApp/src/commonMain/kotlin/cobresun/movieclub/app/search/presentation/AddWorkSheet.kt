package cobresun.movieclub.app.search.presentation

import cobresun.movieclub.app.core.presentation.components.PosterCacheWindow
import cobresun.movieclub.app.core.presentation.components.focusOnEarlyTap
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import cobresun.movieclub.app.core.presentation.components.AppBottomSheet
import cobresun.movieclub.app.core.presentation.components.rememberAppSheetState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.core.domain.clubType
import cobresun.movieclub.app.core.domain.config
import cobresun.movieclub.app.core.presentation.components.icon
import cobresun.movieclub.app.core.presentation.components.EmptyState
import cobresun.movieclub.app.core.presentation.components.ErrorState
import cobresun.movieclub.app.core.presentation.components.SectionLabel
import cobresun.movieclub.app.core.presentation.noun
import cobresun.movieclub.app.search.domain.WorkSearchResult
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.ui.graphics.Color

/**
 * Full-height sheet to find a movie/book and add it somewhere (web
 * `AddWorkModal` / `AddReviewPrompt` around `WorkSearchPrompt`). Adding to a
 * list offers browse tabs; typing filters what's shown and searches too.
 *
 * @param title e.g. "Add to Watch List"
 * @param existingExternalIds works already at the destination (shown as added)
 * @param statusLabels where other results already live in the club (e.g. "Reviewed")
 * @param fromLists works already on the club's lists to offer before search results
 * @param onPick called with the chosen result; the caller performs the add and dismisses
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWorkSheet(
    title: String,
    workType: WorkType,
    existingExternalIds: Set<String>,
    onPick: (WorkSearchResult) -> Unit,
    onDismiss: () -> Unit,
    /** Optional "From your lists" picks shown above search (Add review). */
    fromLists: ListPickSection? = null,
    statusLabels: Map<String, String> = emptyMap(),
    /** The club, for its Recommended tab (movie clubs adding to a list). */
    clubSlug: String? = null,
    viewModel: WorkSearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberAppSheetState()
    val gridState = rememberLazyGridState()
    // The field owns its text: echoing it back through the view model's flow lands a
    // frame late, and iOS then resets the cursor to the start mid-word.
    var queryText by remember { mutableStateOf("") }
    val onQueryChange = { text: String ->
        queryText = text
        viewModel.onQueryChange(text)
    }

    LaunchedEffect(workType, clubSlug) { viewModel.start(workType, browsing = fromLists == null, clubSlug = clubSlug) }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(12.dp))
            SearchField(
                text = queryText,
                onTextChange = onQueryChange,
                placeholder = if (fromLists != null) "Filter your lists or search" else "Type to filter or search",
            )
            if (state.tabs.isNotEmpty()) {
                BrowseTabs(state, onSelectRecommended = viewModel::selectRecommended, onSelectTab = viewModel::selectTab)
            }
            Spacer(Modifier.height(12.dp))

            val query = queryText.trim()
            val lists = fromLists
            var listFilter by remember { mutableStateOf<String?>(null) }
            var showAllPicks by remember { mutableStateOf(false) }
            val listItems = (lists?.items as? AsyncResult.Success)?.data.orEmpty()
            val listTitles = remember(listItems) { listItems.map { it.listTitle }.distinct() }
            // Like the web prompt: the search text also filters the list picks by title.
            val matchingPicks = listItems.filter {
                (listFilter == null || it.listTitle == listFilter) && it.title.contains(query, ignoreCase = true)
            }
            val visiblePicks = if (showAllPicks || query.isNotEmpty()) matchingPicks else matchingPicks.take(COLLAPSED_PICKS)

            val browse = state.selectedBrowse
            val browseItems = (browse?.results as? AsyncResult.Success)?.data.orEmpty()
                .filter { it.title.contains(query, ignoreCase = true) }
            val recommendations = state.recommendations.takeIf { state.showingRecommendations }
            val recommendedItems = (recommendations as? AsyncResult.Success)?.data.orEmpty()
                .filter { it.title.contains(query, ignoreCase = true) }
            val searchItems = (state.results as? AsyncResult.Success)?.data.orEmpty()
            // Typed but not searched yet, or in flight: the last results stay meanwhile (web #688).
            val loadingSearch = state.isSearching(queryText)
            val loadingBrowse = browse?.results is AsyncResult.Loading

            // Infinite scroll: fetch the next page as the end of the grid comes into view.
            val canLoadMore = query.isEmpty() && browse?.nextPage != null && !browse.isLoadingMore
            LaunchedEffect(gridState, canLoadMore) {
                if (!canLoadMore) return@LaunchedEffect
                snapshotFlow {
                    val info = gridState.layoutInfo
                    (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6
                }.filter { it }.first()
                viewModel.loadMore()
            }

            val stagger = rememberStagger()
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 104.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f),
                cacheWindow = PosterCacheWindow,
            ) {
                if (lists != null) {
                    fromListsSection(
                        lists = lists,
                        listTitles = listTitles,
                        listFilter = listFilter,
                        onListFilter = { listFilter = it },
                        matchingPicks = matchingPicks,
                        visiblePicks = visiblePicks,
                        showHeaderWhenEmpty = listFilter != null && query.isEmpty(),
                        onShowAll = { showAllPicks = true },
                    )
                }

                // Recommended for the club, filtered by what's typed.
                if (recommendations is AsyncResult.Loading) fullSpan("recommended-loading") { CardSkeleton() }
                if (recommendedItems.isNotEmpty()) {
                    fullSpan("recommended-header") { SectionLabel("Recommended for your club", Modifier.padding(horizontal = 4.dp)) }
                    resultCards(recommendedItems, "recommended", existingExternalIds, statusLabels, stagger, onPick)
                }

                // The selected browse tab, filtered by what's typed.
                if (browse != null) {
                    when (browse.results) {
                        is AsyncResult.Loading -> fullSpan("browse-loading") { CardSkeleton() }
                        is AsyncResult.Error -> if (query.isEmpty()) fullSpan("browse-error") {
                            ErrorState(
                                message = state.errorMessage ?: "Couldn't load ${state.selectedTabLabel ?: "suggestions"}.",
                                onRetry = viewModel::retry,
                            )
                        }
                        is AsyncResult.Success -> if (browseItems.isNotEmpty()) {
                            fullSpan("browse-header-${state.selectedTab}") {
                                SectionLabel(state.selectedTabLabel.orEmpty(), Modifier.padding(horizontal = 4.dp))
                            }
                            resultCards(
                                browseItems, "browse-${state.selectedTab}", existingExternalIds, statusLabels, stagger, onPick,
                                staggerFrom = browse::pageStart,
                            )
                            if (query.isEmpty() && browse.isLoadingMore) fullSpan("browse-more") {
                                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }

                // Search results for what's typed.
                if (query.isNotEmpty()) {
                    when (val results = state.results) {
                        is AsyncResult.Loading -> fullSpan("search-loading") { CardSkeleton() }
                        is AsyncResult.Error -> if (loadingSearch) {
                            fullSpan("search-loading") { CardSkeleton() }
                        } else fullSpan("search-error") {
                            ErrorState(
                                message = state.errorMessage ?: "Search is unavailable right now.",
                                onRetry = viewModel::retry,
                            )
                        }
                        is AsyncResult.Success -> if (results.data.isNotEmpty()) {
                            fullSpan("search-header") { SectionLabel("Search", Modifier.padding(horizontal = 4.dp)) }
                            // Each card rises in once: one still there after the next search holds still.
                            resultCards(searchItems, "search", existingExternalIds, statusLabels, stagger, onPick)
                        } else if (loadingSearch) {
                            fullSpan("search-loading") { CardSkeleton() }
                        }
                        // Typed before the first search went out.
                        null -> if (loadingSearch) fullSpan("search-loading") { CardSkeleton() }
                    }
                }

                val noResults = query.isNotEmpty() && !loadingSearch && state.results !is AsyncResult.Error &&
                    matchingPicks.isEmpty() && browseItems.isEmpty() && recommendedItems.isEmpty() && searchItems.isEmpty()
                if (noResults) fullSpan("no-results") {
                    EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = "No matches",
                        message = "Sorry, your search did not return any results",
                    )
                }
                // Nothing on screen yet: the club type's search hint (web `searchHint`).
                val nothingShown = query.isEmpty() && !loadingBrowse && browse?.results !is AsyncResult.Error &&
                    recommendations !is AsyncResult.Loading && browseItems.isEmpty() && recommendedItems.isEmpty() &&
                    matchingPicks.isEmpty() && lists?.items !is AsyncResult.Loading
                if (nothingShown) fullSpan("hint") {
                    // Web's hint: why Recommended is empty, or the club type's search hint.
                    val hint = when {
                        !state.showingRecommendations -> workType.clubType.config.searchHint
                        recommendations is AsyncResult.Error -> "Recommendations couldn't be loaded. Try again later."
                        else -> "No recommendations yet. They're drawn from the ${workType.noun}s your club has scored."
                    }
                    SearchHint(icon = workType.clubType.icon(), message = hint)
                }
            }
        }
    }
}

private fun LazyGridScope.fullSpan(key: String, content: @Composable LazyGridItemScope.() -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/**
 * One grid cell per result, keyed under [keyPrefix]. Cards stagger in once per [staggerKey]
 * (so a new search re-animates), counting from [staggerFrom] (a browse page's first index).
 */
private fun LazyGridScope.resultCards(
    results: List<WorkSearchResult>,
    keyPrefix: String,
    existingExternalIds: Set<String>,
    statusLabels: Map<String, String>,
    stagger: Stagger,
    onPick: (WorkSearchResult) -> Unit,
    staggerKey: String = keyPrefix,
    staggerFrom: (index: Int) -> Int = { 0 },
) {
    itemsIndexed(results, key = { _, it -> "$keyPrefix-${it.externalId}" }) { index, item ->
        SearchCard(
            result = item,
            alreadyAdded = item.externalId in existingExternalIds,
            status = statusLabels[item.externalId],
            onClick = { onPick(item) },
            modifier = stagger.modifier("$staggerKey-${item.externalId}", index, staggerFrom(index)),
        )
    }
}

/** "From your lists": a list filter, the matching picks (collapsed to a few) and Show all. */
private fun LazyGridScope.fromListsSection(
    lists: ListPickSection,
    listTitles: List<String>,
    listFilter: String?,
    onListFilter: (String?) -> Unit,
    matchingPicks: List<ListPick>,
    visiblePicks: List<ListPick>,
    showHeaderWhenEmpty: Boolean,
    onShowAll: () -> Unit,
) {
    when (lists.items) {
        is AsyncResult.Loading -> fullSpan("lists-loading") {
            Column {
                SectionLabel(FROM_LISTS, Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                SearchSkeleton(rows = 2)
            }
        }
        is AsyncResult.Error -> Unit // Search still works; lists are a shortcut.
        is AsyncResult.Success -> if (matchingPicks.isNotEmpty() || showHeaderWhenEmpty) {
            fullSpan("lists-header") {
                Column(Modifier.animateItem()) {
                    SectionLabel(FROM_LISTS, Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                    if (listTitles.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(selected = listFilter == null, onClick = { onListFilter(null) }, label = { Text("All") })
                            }
                            items(listTitles) { title ->
                                FilterChip(
                                    selected = listFilter == title,
                                    onClick = { onListFilter(if (listFilter == title) null else title) },
                                    label = { Text(title) },
                                )
                            }
                        }
                    }
                }
            }
            visiblePicks.forEach { pick ->
                fullSpan("pick-" + pick.key) { ListPickRow(pick, Modifier.animateItem()) { lists.onPick(pick) } }
            }
            if (visiblePicks.size < matchingPicks.size) {
                fullSpan("lists-more") {
                    TextButton(onClick = onShowAll, modifier = Modifier.animateItem()) {
                        Text("Show all ${matchingPicks.size}")
                    }
                }
            }
        }
    }
}

/** Index of the first result on [index]'s page, so a new page staggers from its own start. */
private fun BrowseState.pageStart(index: Int): Int = (index / PAGE_SIZE) * PAGE_SIZE

private const val PAGE_SIZE = 20

/**
 * Web `result-enter`: cards fade in rising 8dp, 25ms apart (capped at 8 steps).
 * Only cards new to the sheet animate; ones scrolled back into view don't.
 */
private class Stagger {
    val seen = mutableSetOf<String>()

    fun modifier(key: String, index: Int, base: Int): Modifier =
        if (key in seen) Modifier else {
            seen += key
            Modifier.riseIn(delayMillis = (index - base).coerceIn(0, 8) * 25)
        }
}

@Composable
private fun rememberStagger(): Stagger = remember { Stagger() }

private fun Modifier.riseIn(delayMillis: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(200, delayMillis)) }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 8.dp.toPx()
    }
}

/** The sheet's search box; Search on the keyboard just puts it away (results update as you type). */
@Composable
private fun SearchField(text: String, onTextChange: (String) -> Unit, placeholder: String) {
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    TextField(
        value = text,
        onValueChange = onTextChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onTextChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus).focusOnEarlyTap(focus),
    )
}

/** Browse tabs (Popular, Top rated, …), led by Recommended when the club offers it. */
@Composable
private fun BrowseTabs(state: WorkSearchState, onSelectRecommended: () -> Unit, onSelectTab: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 12.dp),
    ) {
        if (state.offersRecommendations) {
            item(key = "recommended") {
                TabPill(label = "Recommended", selected = state.showingRecommendations, onClick = onSelectRecommended)
            }
        }
        items(state.tabs, key = { it.key }) { tab ->
            TabPill(
                label = tab.label,
                selected = !state.showingRecommendations && tab.key == state.selectedTab,
                onClick = { onSelectTab(tab.key) },
            )
        }
    }
}

private const val FROM_LISTS = "From your lists"
private const val COLLAPSED_PICKS = 5

/** A work already on one of the club's lists, offered in the Add review sheet. */
data class ListPick(
    val key: String,
    val title: String,
    val subtitle: String?,
    val imageUrl: String?,
    val listTitle: String,
    val isUpNext: Boolean,
)

/** The "From your lists" section: [items] to offer and what picking one does. */
class ListPickSection(
    val items: AsyncResult<List<ListPick>>,
    val onPick: (ListPick) -> Unit,
)
