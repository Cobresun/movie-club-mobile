package cobresun.movieclub.app.reviews.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.TvAddress
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.clubType
import cobresun.movieclub.app.core.domain.config
import cobresun.movieclub.app.core.platform.HapticFeedback
import cobresun.movieclub.app.core.presentation.AppMotion
import cobresun.movieclub.app.core.presentation.components.Avatar
import cobresun.movieclub.app.core.presentation.components.EmptyState
import cobresun.movieclub.app.core.presentation.components.LocalTabBarInset
import cobresun.movieclub.app.core.presentation.components.Poster
import cobresun.movieclub.app.core.presentation.components.PosterCacheWindow
import cobresun.movieclub.app.core.presentation.components.STILL_ASPECT
import cobresun.movieclub.app.core.presentation.components.ShimmerBox
import cobresun.movieclub.app.core.presentation.formatShort
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.LevelScores
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.reviews.domain.ReviewTree
import cobresun.movieclub.app.reviews.domain.ScoreScale
import cobresun.movieclub.app.reviews.domain.SeasonNode
import cobresun.movieclub.app.reviews.domain.ShowNode
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import org.koin.compose.koinInject

/*
 * A TV club's reviews (web `ShowListView`, #542): one card per show that expands in
 * place into season chips, the season's summary and its episodes. Each piece is its own
 * lazy item so opening a show or switching seasons animates as the rows move.
 */

/** What the reader is scoring from a row (an episode's "+", a show's "Rate show"). */
internal data class TvScoreTarget(val review: Review, val isListed: Boolean, val showWorkId: String?)

@Composable
internal fun TvReviewsList(
    state: ReviewsState,
    reviews: List<Review>,
    onAction: (ReviewsAction) -> Unit,
    onAddClick: () -> Unit,
    header: LazyListScope.() -> Unit,
) {
    val listState = rememberLazyListState()
    val haptics = koinInject<HapticFeedback>()
    var scoring by remember { mutableStateOf<TvScoreTarget?>(null) }
    val shows = state.visibleShows
    val loading = state.loadingShows
    val open = state.openShowIds

    // A show that just landed after an add scrolls into view and glows once.
    val justAdded = state.tv.justAddedShowIds.firstOrNull { id -> shows.any { it.showId == id } }
    LaunchedEffect(justAdded) {
        val id = justAdded ?: return@LaunchedEffect
        // Let the opened show lay out first, then bring its row into view.
        delay(150)
        val index = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == showKey(id) }?.index
            ?: tvItemKeys(state, shows, loading).indexOf(showKey(id)).takeIf { it >= 0 }?.plus(headerCount(state))
        index?.let { listState.animateScrollToItem(it) }
        delay(JUST_ADDED_GLOW_MS)
        onAction(ReviewsAction.JustAddedSeen(id))
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp + LocalTabBarInset.current),
        modifier = Modifier.fillMaxSize(),
        cacheWindow = PosterCacheWindow,
    ) {
        header()
        items(state.pendingWorks, key = { "pending-${it.id}" }, contentType = { "pending-show" }) { work ->
            PendingShowRow(work.title, work.imageUrl, "Adding to the club…", Modifier.animateItem().padding(top = 12.dp))
        }
        items(loading, key = { "loading-${it.work.id}" }, contentType = { "pending-show" }) { review ->
            PendingShowRow(review.work.title, review.work.imageUrl, "Getting seasons and episodes…", Modifier.animateItem().padding(top = 12.dp))
        }
        if (reviews.isEmpty() && state.pendingWorks.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Outlined.RateReview,
                    title = "No reviews yet",
                    message = "Start building your club's ${state.clubType.config.noun} collection by adding your first review",
                    actionLabel = "Add review",
                    onAction = onAddClick,
                )
            }
        } else if (shows.isEmpty() && loading.isEmpty() && state.pendingWorks.isEmpty()) {
            item(key = "no-results") {
                EmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = "No results found",
                    message = "Try adjusting your search or filters. You can search by ${state.clubType.config.searchableFieldsHint}",
                )
            }
        }
        shows.forEach { show ->
            val isOpen = show.showId in open
            val season = if (isOpen) state.selectedSeason(show) else null
            val rows = season?.let { state.episodeRows(show, it) }.orEmpty()
            val listing = season?.let { state.tv.seasonEpisodes[TvListState.seasonKey(show.showId, it.seasonNumber)] }
            val hasBody = isOpen
            // Web rings the whole card; an open card is several items, so each piece draws its edges.
            val glow = show.showId in state.tv.justAddedShowIds
            item(key = showKey(show.showId), contentType = "show") {
                ShowHeader(
                    show = show,
                    state = state,
                    open = isOpen,
                    glow = glow,
                    shape = if (hasBody) TopShape else CardShape,
                    onToggle = {
                        haptics.performLightPulse()
                        onAction(ReviewsAction.ToggleShow(show.showId))
                    },
                    onRate = { scoring = TvScoreTarget(show.review, isListed = true, showWorkId = null) },
                    onDetails = { onAction(ReviewsAction.OpenDetail(show.workId)) },
                    modifier = Modifier.animateItem(placementSpec = tween(300, easing = AppMotion.Emphasized)).padding(top = 12.dp),
                )
            }
            if (!isOpen) return@forEach
            if (show.seasons.isEmpty()) {
                item(key = "${show.showId}-no-seasons", contentType = "note") {
                    Segment(BottomShape, Modifier.animateItem(), glow) {
                        Note("This show's seasons haven't loaded yet.")
                    }
                }
                return@forEach
            }
            val selected = season ?: return@forEach
            item(key = "${show.showId}-seasons", contentType = "season-tabs") {
                Segment(MiddleShape, Modifier.animateItem(), glow) {
                    SeasonChips(show, selected.seasonNumber) {
                        haptics.performTick()
                        onAction(ReviewsAction.SelectSeason(show.showId, it))
                    }
                }
            }
            item(key = "${show.showId}-summary", contentType = "season-summary") {
                LaunchedEffect(show.showId, selected.seasonNumber) {
                    onAction(ReviewsAction.LoadSeason(show.showId, selected.seasonNumber))
                }
                Segment(if (rows.isEmpty()) BottomShape else MiddleShape, Modifier.animateItem(), glow) {
                    SeasonSummary(
                        show = show,
                        season = selected,
                        state = state,
                        onReveal = { onAction(ReviewsAction.RevealScores(ReviewTree.seasonRevealKey(show.showId, selected.seasonNumber))) },
                    )
                    if (rows.isEmpty()) {
                        // A season TMDB lists with no episodes yet (announced) shows its summary alone.
                        when (listing) {
                            is AsyncResult.Error -> Note("Couldn't load this season's episodes.")
                            is AsyncResult.Success -> Unit
                            else -> Note("Loading episodes…")
                        }
                    }
                }
            }
            items(rows, key = { "${show.showId}-${selected.seasonNumber}-${it.card.episodeNumber}" }, contentType = { "episode" }) { row ->
                Segment(if (row === rows.last()) BottomShape else MiddleShape, Modifier.animateItem(), glow) {
                    EpisodeRowItem(
                        row = row,
                        members = state.members,
                        currentUserId = state.currentUserId,
                        onOpen = { onAction(ReviewsAction.OpenDetail(row.review.work.id)) },
                        onScore = {
                            scoring = TvScoreTarget(row.review, isListed = row.isListed, showWorkId = show.workId)
                        },
                    )
                }
            }
        }
    }

    scoring?.let { target ->
        val work = target.review.work
        ScoreEntrySheet(
            workId = work.id,
            noun = work.noun,
            existing = target.review.scoreOf(state.currentUserId)?.value?.takeIf { target.isListed },
            assist = remember(work.id, state.myScoredWorks) { scoreAssistInput(work, state.myScoredWorks) },
            currentClubSlug = state.clubSlug,
            onSave = { score ->
                val address = TvAddress.parse(work.externalId)
                if (!target.isListed && address != null && target.showWorkId != null) {
                    onAction(ReviewsAction.SaveEpisodeScore(target.showWorkId, address, score))
                } else {
                    onAction(ReviewsAction.SaveScore(work.id, score))
                }
            },
            onRemove = { if (target.isListed) onAction(ReviewsAction.DeleteScore(work.id)) },
            onDismiss = { scoring = null },
        )
    }
}

private const val JUST_ADDED_GLOW_MS = 2_400L

private fun showKey(showId: String) = "show-$showId"

/** The item keys [TvReviewsList] emits after its header, in order, for scrolling to a show. */
private fun tvItemKeys(state: ReviewsState, shows: List<ShowNode>, loading: List<Review>): List<String> = buildList {
    state.pendingWorks.forEach { add("pending-${it.id}") }
    loading.forEach { add("loading-${it.work.id}") }
    shows.forEach { show ->
        add(showKey(show.showId))
        if (show.showId in state.openShowIds) {
            if (show.seasons.isEmpty()) {
                add("${show.showId}-no-seasons")
            } else {
                val season = state.selectedSeason(show) ?: return@forEach
                add("${show.showId}-seasons")
                add("${show.showId}-summary")
                state.episodeRows(show, season).forEach { add("${show.showId}-${season.seasonNumber}-${it.card.episodeNumber}") }
            }
        }
    }
}

/** Items the screen puts above the shows: search, and Up Next when there is one. */
private fun headerCount(state: ReviewsState): Int = 1 + (if (state.upNext != null) 1 else 0)

private val CardShape = RoundedCornerShape(16.dp)
private val TopShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val MiddleShape = RoundedCornerShape(0.dp)
private val BottomShape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)

/** A piece of an open show's card: the same surface, so the pieces read as one card. */
@Composable
private fun Segment(shape: Shape, modifier: Modifier = Modifier, glow: Boolean = false, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .cardGlow(glowColor(glow), shape)
            .padding(bottom = if (shape == BottomShape) 8.dp else 0.dp),
    ) { content() }
}

/** The just-added ring's colour, fading in and out (web `animate-just-added`). */
@Composable
private fun glowColor(glow: Boolean): Color {
    val color by animateColorAsState(
        if (glow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0f),
        tween(600),
    )
    return color
}

/**
 * A 2dp ring on the card's outer edges only: a piece of an open card leaves out
 * the edges it shares with the pieces above and below, so the ring reads as one.
 */
private fun Modifier.cardGlow(color: Color, shape: Shape): Modifier = drawWithContent {
    drawContent()
    if (color.alpha == 0f) return@drawWithContent
    val stroke = 2.dp.toPx()
    val above = if (shape == MiddleShape || shape == BottomShape) stroke * 2 else 0f
    val below = if (shape == MiddleShape || shape == TopShape) stroke * 2 else 0f
    val ring = Size(size.width - stroke, size.height + above + below - stroke)
    val outline = shape.createOutline(ring, layoutDirection, this)
    clipRect {
        translate(stroke / 2, stroke / 2 - above) {
            drawOutline(outline, color, style = Stroke(stroke))
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun ShowHeader(
    show: ShowNode,
    state: ReviewsState,
    open: Boolean,
    glow: Boolean,
    shape: Shape,
    onToggle: () -> Unit,
    onRate: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hidden = !state.isRevealed(show.review) && show.rollup.average != null
    val ownShowScore = show.review.scoreOf(state.currentUserId)
    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(250, easing = AppMotion.Standard))
    val glowColor = glowColor(glow)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .cardGlow(glowColor, shape)
            .clickable(onClickLabel = if (open) "Collapse" else "Expand", role = Role.Button, onClick = onToggle)
            .semantics {
                stateDescription = if (open) "Expanded" else "Collapsed"
                contentDescription = if (hidden) "${show.title}, scores hidden"
                else "${show.title}, club average ${ReviewTree.formatRollup(show.rollup.average)}"
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Poster(show.review.work.imageUrl, show.title, Modifier.width(56.dp), MaterialTheme.shapes.extraSmall)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(show.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            show.metaLine?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Coverage(show.scoredCount, show.episodeCount)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                if (state.currentUserId != null) {
                    RatePill(ownShowScore?.value, show.title, onRate)
                }
                // Icon only, as on web's phone layout: "Details" wraps beside a set score.
                IconButton(onClick = onDetails) {
                    Icon(
                        Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "${show.title} details",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                ReviewTree.formatRollup(show.rollup.average),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (show.rollup.average != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.then(if (hidden) Modifier.blur(8.dp) else Modifier),
            )
            Text("club avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(chevron),
        )
    }
}

/** "Rate show", or "★ Your score 8" once set; either opens the score sheet. */
@Composable
private fun RatePill(own: Double?, title: String, onClick: () -> Unit) {
    val scored = own != null
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(if (scored) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (scored) "Your score for $title, ${ScoreScale.format(own)}. Change it" else "Rate $title" }
            .padding(start = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (scored) Icons.Default.Star else Icons.Outlined.StarOutline,
            contentDescription = null,
            tint = if (scored) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
        )
        if (own != null) {
            Text("Your score", style = MaterialTheme.typography.labelLarge)
            Text(ScoreScale.format(own), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        } else {
            Text("Rate show", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Coverage(scored: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(
            progress = { ReviewTree.coverageFraction(scored, total) },
            modifier = Modifier.width(64.dp).height(4.dp),
            drawStopIndicator = {},
            gapSize = 0.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Text(
            ReviewTree.coverageLabel(scored, total),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Horizontal season chips (web `SeasonTabs`); the picked one scrolls into view. */
@Composable
private fun SeasonChips(show: ShowNode, selected: Int, onSelect: (Int) -> Unit) {
    val rowState = rememberLazyListState()
    LaunchedEffect(show.showId) {
        val index = show.seasons.indexOfFirst { it.seasonNumber == selected }
        if (index > 0) rowState.scrollToItem(index)
    }
    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { contentDescription = "Seasons" },
    ) {
        items(show.seasons, key = { it.seasonNumber }) { season ->
            FilterChip(
                selected = season.seasonNumber == selected,
                onClick = { onSelect(season.seasonNumber) },
                label = { Text(season.title) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = null,
            )
        }
    }
}

/**
 * The season's summary (web `SeasonSection`): the club's mean of each member's average
 * over the episodes they scored, and those averages. Set apart from the episode rows so
 * the two kinds of number never read as one; a season is never scored on its own.
 */
@Composable
private fun SeasonSummary(show: ShowNode, season: SeasonNode, state: ReviewsState, onReveal: () -> Unit) {
    val revealed = state.isSeasonRevealed(show, season)
    val average = season.scores.average
    Column(
        Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                ReviewTree.formatRollup(average),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (average != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .then(if (average != null && !revealed) Modifier.blur(8.dp) else Modifier)
                    .semantics {
                        contentDescription = when {
                            average == null -> "No season average yet"
                            !revealed -> "Season average hidden"
                            else -> "Season average ${ReviewTree.formatRollup(average)}"
                        }
                    },
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${season.title} average".uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Coverage(season.scoredCount, season.episodeCount)
            }
            if (state.canRevealSeason(show, season)) {
                IconButton(onClick = onReveal) {
                    Icon(Icons.Outlined.Visibility, contentDescription = "Reveal ${season.title} scores")
                }
            }
        }
        if (season.scores.scores.isNotEmpty()) {
            ScoreChipRow(
                scores = season.scores,
                members = state.members,
                currentUserId = state.currentUserId,
                revealed = revealed,
                format = { ReviewTree.oneDecimal(it) },
            )
        }
    }
}

/** Everyone's scores, small (web `ScoreChips compact`, #609); others' hidden until revealed. */
@Composable
private fun ScoreChipRow(
    scores: LevelScores,
    members: List<Member>,
    currentUserId: String?,
    revealed: Boolean,
    format: (Double) -> String = ScoreScale::format,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        members.forEach { member ->
            val score = scores.scores[member.id] ?: return@forEach
            val isMe = member.id == currentUserId
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (isMe) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .semantics(mergeDescendants = true) {
                        contentDescription = if (revealed || isMe) "${member.name}, ${format(score.value)}" else "${member.name}, hidden"
                    }
                    .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Avatar(member.name, member.imageUrl, size = 20.dp)
                if (revealed || isMe) {
                    Text(
                        format(score.value),
                        style = MaterialTheme.typography.labelMedium,
                        fontStyle = if (member.id in scores.averagedMemberIds) FontStyle.Italic else null,
                        color = if (isMe) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    HiddenScoreIcon(Modifier.size(14.dp))
                }
            }
        }
    }
}

/** One episode (web `EpisodeRow`): still with its number, title, air date, club average and scores. */
@Composable
private fun EpisodeRowItem(
    row: EpisodeRow,
    members: List<Member>,
    currentUserId: String?,
    onOpen: () -> Unit,
    onScore: () -> Unit,
) {
    val card = row.card
    val aired = card.aired
    val airDate = card.airDate?.let { raw -> runCatching { LocalDate.parse(raw.take(10)).formatShort() }.getOrDefault(raw) }
    val average = row.review.average?.takeIf { row.isListed }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = aired, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(96.dp)) {
            Poster(
                card.stillUrl, card.title, Modifier.fillMaxWidth().alpha(if (aired) 1f else 0.4f),
                MaterialTheme.shapes.extraSmall, aspect = STILL_ASPECT,
            )
            Text(
                "E" + card.episodeNumber.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.8f))
                    .padding(horizontal = 5.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                card.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (aired) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                airDate?.let {
                    // Worded as well as coloured, so a date still to come reads as one without the colour.
                    Text(
                        if (aired) it else "Airs $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (aired) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
                    )
                }
                average?.let { avg ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(horizontal = 6.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = if (row.revealed) "Club average ${ReviewTree.oneDecimal(avg)}" else "Club average hidden"
                            },
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Club", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            ReviewTree.oneDecimal(avg),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = if (row.revealed) Modifier else Modifier.blur(4.dp),
                        )
                    }
                }
            }
            if (row.review.scores.isNotEmpty()) {
                Box(Modifier.padding(top = 4.dp)) {
                    ScoreChipRow(
                        scores = LevelScores(row.review.scores, row.review.average),
                        members = members,
                        currentUserId = currentUserId,
                        revealed = row.revealed,
                    )
                }
            }
        }
        when {
            row.saving -> CircularProgressIndicator(
                Modifier.size(24.dp).semantics { contentDescription = "Saving" },
                strokeWidth = 2.dp,
            )
            row.canScore -> IconButton(
                onClick = onScore,
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Score ${card.title}", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** A show on its way: being added, or waiting on its seasons (web `PendingShowRow`). */
@Composable
private fun PendingShowRow(title: String, imageUrl: String?, status: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CardShape)
            .semantics(mergeDescendants = true) { contentDescription = "$title. $status" }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Poster(imageUrl, title, Modifier.width(44.dp).alpha(0.6f), MaterialTheme.shapes.extraSmall)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp)
                Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ShimmerBox(Modifier.width(64.dp).height(4.dp), CircleShape)
        }
    }
}

/** Placeholder show rows while a TV club's reviews load (web `ShowListSkeleton`). */
@Composable
internal fun ShowListSkeleton() {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(4) {
            Row(
                Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(Modifier.width(56.dp).height(84.dp), MaterialTheme.shapes.extraSmall)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth(0.7f).height(16.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.5f).height(12.dp))
                    ShimmerBox(Modifier.width(64.dp).height(4.dp), CircleShape)
                }
                ShimmerBox(Modifier.width(40.dp).height(28.dp))
            }
        }
    }
}
