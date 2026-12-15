package cobresun.movieclub.app.reviews.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.presentation.components.Avatar
import cobresun.movieclub.app.core.presentation.components.ErrorState
import cobresun.movieclub.app.core.presentation.components.SectionLabel
import cobresun.movieclub.app.core.presentation.components.ShimmerBox
import cobresun.movieclub.app.core.presentation.components.WorkHero
import cobresun.movieclub.app.core.presentation.formatShort
import cobresun.movieclub.app.core.presentation.userMessage
import cobresun.movieclub.app.reviews.domain.ReviewFact
import cobresun.movieclub.app.reviews.domain.ScoreScale
import cobresun.movieclub.app.reviews.domain.SharedReview
import cobresun.movieclub.app.reviews.domain.SharedMemberScore
import cobresun.movieclub.app.reviews.domain.ReviewTree
import cobresun.movieclub.app.reviews.domain.ShowNode
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.round
import kotlin.time.Instant

@Composable
fun SharedReviewScreenRoot(
    clubSlug: String,
    workId: String,
    onBack: () -> Unit,
    viewModel: SharedReviewViewModel = koinViewModel { parametersOf(clubSlug, workId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SharedReviewScreen(state, onBack = onBack, onRetry = viewModel::load)
}

/**
 * Web `SharedReviewView`: the club average and TMDB score, each member's score
 * with when they gave it, the spotlight fact and the comments, read-only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedReviewScreen(state: SharedReviewState, onBack: () -> Unit, onRetry: () -> Unit) {
    val review = (state.review as? AsyncResult.Success)?.data
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(review?.clubName.orEmpty(), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val r = state.review) {
                is AsyncResult.Loading -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
                    repeat(3) { ShimmerBox(Modifier.fillMaxWidth().height(64.dp)) }
                }
                is AsyncResult.Error -> ErrorState(
                    message = r.userMessage("load this review"),
                    onRetry = onRetry,
                )
                is AsyncResult.Success -> SharedReviewContent(r.data, state.fact, state.show)
            }
        }
    }
}

@Composable
private fun SharedReviewContent(review: SharedReview, fact: ReviewFact?, show: ShowNode?) {
    val rollup = show?.rollup
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WorkHero(review.work, facts = review.work.reviewMetaLine()) {
            (review.work.details as? WorkDetails.Movie)?.tagline?.takeIf { it.isNotBlank() }?.let {
                Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RatingsBox(
                review,
                // A show's number is the club's, rolled up from its episodes (web #652).
                average = rollup?.average ?: review.average,
                count = rollup?.scores?.size ?: review.scored.size,
            )
            AnimatedVisibility(visible = fact != null, enter = fadeIn()) { fact?.let { ReviewFactCard(it) } }
            review.members.forEach { member ->
                val averaged = rollup != null && member.userId in rollup.averagedMemberIds
                val score = if (rollup != null) {
                    rollup.scores[member.userId]?.value?.let { if (averaged) ReviewTree.roundToTenth(it) else it }
                } else member.score
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Avatar(member.name, member.imageUrl, size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(member.name, style = MaterialTheme.typography.titleSmall)
                        if (averaged) {
                            Text("Episode average", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else (rollup?.scores?.get(member.userId)?.createdAt ?: member.scoredAt)?.let { iso ->
                            runCatching { Instant.parse(iso).toLocalDateTime(TimeZone.currentSystemDefault()).date.formatShort() }
                                .getOrNull()?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                        }
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            // "≈": a member's average over their episodes, not a score they set.
                            score?.let { (if (averaged) "≈ " else "") + if (averaged) ReviewTree.oneDecimal(it) else ScoreScale.format(it) } ?: "-",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(" / 10", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            show?.let { SharedShowBreakdown(it, review) }
            if (review.comments.isNotEmpty()) {
                SectionLabel("Reviews", Modifier.padding(top = 8.dp))
                CommentsReadOnly(review.comments)
            }
        }
    }
}

@Composable
private fun RatingsBox(review: SharedReview, average: Double?, count: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(32.dp))
            Text(oneDecimal(average ?: 0.0), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Club Average", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("($count ratings)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        (review.work.details as? WorkDetails.Movie)?.voteAverage?.takeIf { it > 0 }?.let { vote ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
                Text(oneDecimal(vote), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("TMDB Score", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun oneDecimal(value: Double): String {
    val r = round(value * 10) / 10
    return if (r == r.toLong().toDouble()) "${r.toLong()}.0" else r.toString()
}

/**
 * A shared TV show broken down into the seasons and episodes the club scored (web
 * `SharedShowBreakdown`, #652): each season's average with everyone's, then its episodes.
 */
@Composable
private fun SharedShowBreakdown(show: ShowNode, review: SharedReview) {
    val seasons = show.seasons.filter { it.scoredCount > 0 }
    if (seasons.isEmpty()) return
    val names = review.members.associateBy { it.userId }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Episode breakdown", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "${ReviewTree.coverageLabel(show.scoredCount, show.episodeCount)} scored",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        seasons.forEach { season ->
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            ReviewTree.formatRollup(season.scores.average),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { contentDescription = "Season average ${ReviewTree.formatRollup(season.scores.average)}" },
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(season.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                ReviewTree.coverageLabel(season.scoredCount, season.episodeCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    // Every member's number on a season is an average, so each reads to one decimal.
                    NamedChips(season.scores.scores.mapNotNull { (id, s) -> names[id]?.let { it to ReviewTree.oneDecimal(s.value) } }, showNames = true)
                }
                season.episodes.filter { it.scored }.forEach { episode ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "E" + episode.episodeNumber.toString().padStart(2, '0'),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(36.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(episode.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            NamedChips(
                                episode.review.scores.mapNotNull { (id, s) -> names[id]?.let { it to ScoreScale.format(s.value) } },
                                showNames = false,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                ReviewTree.formatRollup(episode.review.average),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text("club avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NamedChips(entries: List<Pair<SharedMemberScore, String>>, showNames: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        entries.forEach { (member, value) ->
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .semantics(mergeDescendants = true) { contentDescription = "${member.name}, $value" }
                    .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Avatar(member.name, member.imageUrl, size = 20.dp)
                if (showNames) {
                    Text(member.name.substringBefore(' '), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
