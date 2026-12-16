package cobresun.movieclub.app.reviews.presentation

import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.NewWork
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.filters.domain.FilterQuery
import cobresun.movieclub.app.filters.domain.FilterResults
import cobresun.movieclub.app.filters.domain.FilterTarget
import cobresun.movieclub.app.filters.domain.castNamesOf
import cobresun.movieclub.app.filters.domain.computeFilters
import cobresun.movieclub.app.filters.domain.streamingServicesOf
import cobresun.movieclub.app.filters.domain.ClubFilters
import cobresun.movieclub.app.reviews.domain.ScoredWork
import cobresun.movieclub.app.reviews.domain.FunFact
import kotlinx.datetime.LocalDate
import cobresun.movieclub.app.core.presentation.UiMessage
import cobresun.movieclub.app.lists.domain.ListedWork
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.reviews.domain.ReviewFact
import cobresun.movieclub.app.reviews.domain.ReviewFacts
import cobresun.movieclub.app.reviews.domain.ReviewSortOption
import cobresun.movieclub.app.reviews.domain.ReviewSortState
import cobresun.movieclub.app.reviews.domain.ScoreReveal
import cobresun.movieclub.app.reviews.domain.sortReviews
import cobresun.movieclub.app.core.presentation.DerivedMemo
import cobresun.movieclub.app.core.domain.TvAddress
import cobresun.movieclub.app.core.domain.TvLevel
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.reviews.domain.EpisodeCard
import cobresun.movieclub.app.reviews.domain.LevelScores
import cobresun.movieclub.app.reviews.domain.MemberScore
import cobresun.movieclub.app.reviews.domain.ReviewTree
import cobresun.movieclub.app.reviews.domain.SeasonNode
import cobresun.movieclub.app.reviews.domain.ShowNode
import cobresun.movieclub.app.reviews.domain.TvEpisode

/* What the Reviews tab shows (ReviewsState), what it can do (ReviewsAction) and its one-off events. */

data class ReviewsState(
    val clubSlug: String? = null,
    val clubType: ClubType = ClubType.MOVIE,
    val clubName: String = "",
    val reviews: AsyncResult<List<Review>> = AsyncResult.Loading,
    val isRefreshing: Boolean = false,
    /** The search text plus the filters picked in the filters sheet. */
    val filterQuery: FilterQuery = FilterQuery(),
    val sortState: ReviewSortState = ReviewSortState(),
    val members: List<Member> = emptyList(),
    val currentUserId: String? = null,
    /** The club has AI fun facts on (Club settings); discussion questions are always on (web #625). */
    val funFactsEnabled: Boolean = false,
    val detail: ReviewDetailState? = null,
    /** The user's scores across all clubs, for Score Assist. */
    val myScoredWorks: List<ScoredWork> = emptyList(),
    /** Works whose club scores were revealed by hand this visit (web keeps these in memory too). */
    val revealedWorkIds: Set<String> = emptySet(),
    /** The club's Up Next pick, as `/nextWork` returns it with its list (web #657). */
    val upNextWork: ListedWork? = null,
    /** Cast names by external id, for the cast filter; empty until they load. */
    val castNames: Map<String, List<String>> = emptyMap(),
    /** Subscription services by external id in the viewer's country, for the streaming filter. */
    val streamingServices: Map<String, List<String>> = emptyMap(),
    /** Streaming service logos by name, for the streaming filter's chips. */
    val streamingLogos: Map<String, String> = emptyMap(),
    /** The Up Next work being moved into reviews; keeps its card up, pending, until it lands. */
    val startingUpNext: ListedWork? = null,
    /** Works on their way onto the reviews list: shown as pending cards until the refetch lands. */
    val pendingWorks: List<Work> = emptyList(),
    /** A TV club's show list: what's open, picked and loading (web `ShowListView`). */
    val tv: TvListState = TvListState(),
    /** Derived values, kept across copies; see [DerivedMemo]. */
    private val memo: DerivedMemo = DerivedMemo(),
) {
    /**
     * The Up Next card's work, or null when nothing is pinned or it's already
     * reviewed. The server sends the copy on the topmost user list it is on.
     */
    val upNext: ListedWork?
        get() = startingUpNext ?: upNextWork?.let { item ->
            val reviews = (reviews as? AsyncResult.Success)?.data ?: return null
            val reviewed = memo.get("reviewed-ids", reviews) { reviews.mapTo(HashSet()) { it.work.id } }
            item.takeUnless { it.work.id in reviewed }
        }

    /**
     * Whether [review]'s club scores show. A TV show reveals on the same terms as its
     * card: a score of the reader's anywhere in it, not only one set on the show.
     */
    fun isRevealed(review: Review): Boolean {
        val show = showOf(review) ?: return ScoreReveal.isRevealed(review, currentUserId, revealedWorkIds)
        return show.rollup.hasScoreFrom(currentUserId) || review.work.id in revealedWorkIds
    }

    fun canReveal(review: Review): Boolean {
        val show = showOf(review) ?: return ScoreReveal.canReveal(review, currentUserId, revealedWorkIds)
        return !isRevealed(review) &&
            (show.rollup.average != null || show.rollup.scores.keys.any { ScoreReveal.isOthersScore(it, currentUserId) })
    }

    /** The scores a work's details list: a TV show's rolled up from its episodes, else its own. */
    fun shownScores(review: Review): LevelScores =
        showOf(review)?.rollup ?: LevelScores(review.scores, review.average)

    // --- TV (web `ShowListView`, #542) ------------------------------------------------

    val isTv: Boolean get() = clubType == ClubType.TV

    /** Every show with its seasons and episodes, built from all the reviews. */
    val allShows: List<ShowNode>
        get() = memo.get("all-shows", reviews) { ReviewTree.buildShows((reviews as? AsyncResult.Success)?.data.orEmpty()) }

    /** The reviews the TV layout draws: every work of each show the search and filters touch. */
    private val shownTvReviews: List<Review>
        get() = filters.let { f ->
            memo.get("tv-shown", reviews, f) { ReviewTree.wholeShows((reviews as? AsyncResult.Success)?.data.orEmpty(), f.filtered) }
        }

    val visibleShows: List<ShowNode>
        get() = shownTvReviews.let { shown -> memo.get("visible-shows", shown) { ReviewTree.buildShows(shown) } }

    /** Shows the server has but whose seasons haven't cached yet ("Getting seasons and episodes…"). */
    val loadingShows: List<Review>
        get() = shownTvReviews.let { shown -> memo.get("loading-shows", shown) { shown.filter(ReviewTree::isPendingShow) } }

    /** Open shows: the reader's picks, or on a first visit the one the club scored last. */
    val openShowIds: Set<String>
        get() = tv.openShowIds ?: memo.get("default-open", allShows) {
            setOfNotNull((ReviewTree.lastScoredShow(allShows) ?: allShows.firstOrNull())?.showId)
        }

    fun selectedSeason(show: ShowNode): SeasonNode? =
        show.season(tv.selectedSeasons[show.showId] ?: ReviewTree.currentSeasonNumber(show))

    fun showOf(review: Review): ShowNode? =
        if (review.work.type != WorkType.TV || review.work.tv?.level != TvLevel.SHOW) null
        else allShows.firstOrNull { it.workId == review.work.id }

    fun isSeasonRevealed(show: ShowNode, season: SeasonNode): Boolean =
        season.scores.hasScoreFrom(currentUserId) ||
            ReviewTree.seasonRevealKey(show.showId, season.seasonNumber) in revealedWorkIds

    fun canRevealSeason(show: ShowNode, season: SeasonNode): Boolean =
        !isSeasonRevealed(show, season) && season.scores.scores.keys.any { ScoreReveal.isOthersScore(it, currentUserId) }

    /** A season's episode rows: TMDB's listing merged with the club's scores and in-flight saves. */
    fun episodeRows(show: ShowNode, season: SeasonNode): List<EpisodeRow> {
        val listing = tv.seasonEpisodes[TvListState.seasonKey(show.showId, season.seasonNumber)]
        val episodes = (listing as? AsyncResult.Success)?.data
        return memo.get("episodes-${show.showId}-${season.seasonNumber}", show, season, episodes, tv.pendingEpisodeScores, revealedWorkIds, currentUserId, tv.today) {
            ReviewTree.buildEpisodeCards(season.seasonNumber, episodes, season.episodes, tv.today).map { card ->
                val listed = card.node?.review
                val address = TvAddress(show.showId, season.seasonNumber, card.episodeNumber)
                val pending = tv.pendingEpisodeScores[address.format()]
                val review = listed ?: ReviewTree.episodePreview(show, season.seasonNumber, card).let { preview ->
                    val me = currentUserId
                    if (pending != null && me != null) preview.withScore(me, MemberScore(MemberScore.PENDING_ID, me, pending)) else preview
                }
                val ownScore = review.scoreOf(currentUserId) != null
                EpisodeRow(
                    card = card,
                    review = review,
                    isListed = listed != null,
                    revealed = ownScore || (listed != null && listed.work.id in revealedWorkIds),
                    canScore = card.aired && currentUserId != null && !ownScore,
                    saving = pending != null && listed == null,
                )
            }
        }
    }

    /**
     * The review a details sheet opened under [key] shows: the work, or for an episode
     * nobody has scored yet, a preview of it (scored through its show until it's listed).
     */
    fun detailReview(key: String): Review? {
        val address = ReviewTree.previewAddress(key) ?: return review(key)
        val reviews = (reviews as? AsyncResult.Success)?.data.orEmpty()
        reviews.firstOrNull { it.work.externalId == address.format() && it.work.type == WorkType.TV }?.let { return it }
        val show = allShows.firstOrNull { it.showId == address.showId } ?: return null
        val season = show.seasons.firstOrNull { it.seasonNumber == address.seasonNumber } ?: return null
        return episodeRows(show, season).firstOrNull { it.card.episodeNumber == address.episodeNumber }?.review
    }

    /** Filter bar state for the reviews: offered filters, facets, chips and the matches. */
    val filters: FilterResults<Review>
        get() = memo.get("filters", reviews, filterQuery, clubType, castNames, streamingServices, streamingLogos) {
        computeFilters(
            items = (reviews as? AsyncResult.Success)?.data.orEmpty(),
            query = filterQuery,
            clubType = clubType,
            valueImages = mapOf(ClubFilters.KEY_STREAMING to streamingLogos),
            id = { it.work.id },
            target = {
                FilterTarget(
                    it.work,
                    it.average,
                    castNames.castNamesOf(it.work),
                    streamingServices.streamingServicesOf(it.work),
                )
            },
        )
        }

    val visibleReviews: List<Review>
        get() = filters.let { f -> memo.get("visible", f, sortState) { sortReviews(f.filtered, sortState) } }

    val reviewedExternalIds: Set<String>
        get() = memo.get("reviewed-external", reviews) {
            (reviews as? AsyncResult.Success)?.data.orEmpty().mapNotNull { it.work.externalId }.toSet()
        }

    /**
     * Spotlight fact for [review], or null while its club scores are still hidden:
     * like web, every fact is derived from the scores, so it shares their reveal.
     */
    fun spotlightFact(review: Review): ReviewFact? {
        if (!isRevealed(review)) return null
        // Sorts and scans every review; reuse it until the reviews actually change.
        return memo.get("fact-${review.work.id}", reviews) {
            ReviewFacts.compute((reviews as? AsyncResult.Success)?.data.orEmpty(), review.work.id)
        }
    }

    fun review(workId: String): Review? = (reviews as? AsyncResult.Success)?.data?.firstOrNull { it.work.id == workId }
}

/** A TV club's show list state (web `ShowListView` / `ShowRow` / `SeasonSection`). */
data class TvListState(
    /** Shows the reader opened or closed; null until they touch one (see `ReviewsState.openShowIds`). */
    val openShowIds: Set<String>? = null,
    /** The season each show has picked, by show id. */
    val selectedSeasons: Map<String, Int> = emptyMap(),
    /** TMDB season listings by [seasonKey], fetched as seasons open. */
    val seasonEpisodes: Map<String, AsyncResult<List<TvEpisode>>> = emptyMap(),
    /**
     * Scores saving on episodes that aren't works yet, by TV address: there's no row for
     * the usual optimistic update to write into until the refetch lists them.
     */
    val pendingEpisodeScores: Map<String, Double> = emptyMap(),
    /** Shows that just landed after an add: they open and glow once. */
    val justAddedShowIds: Set<String> = emptySet(),
    /** Today as an ISO day ("2026-12-15"), which says what has aired. */
    val today: String = "",
) {
    companion object {
        fun seasonKey(showId: String, seasonNumber: Int) = "$showId:$seasonNumber"
    }
}

/** One episode in a season's list, ready to draw (web `SeasonSection` card views). */
data class EpisodeRow(
    val card: EpisodeCard,
    /** The episode's work, or a preview of the one a first score creates. */
    val review: Review,
    val isListed: Boolean,
    /** Everyone's scores show: the reader scored it, or revealed it. */
    val revealed: Boolean,
    /** The reader can score it from the row: aired, and not scored yet. */
    val canScore: Boolean,
    /** A score through the show is on its way. */
    val saving: Boolean,
)

data class ReviewDetailState(
    val workId: String,
    /** Full metadata incl. cast; falls back to the list summary while loading. */
    val details: AsyncResult<WorkDetails?> = AsyncResult.Loading,
    val thread: CommentsState = CommentsState(),
    val questions: AiGenerated<String> = AiGenerated(),
    /** Only offered when the club has fun facts on ([ReviewsState.funFactsEnabled]). */
    val funFacts: AiGenerated<FunFact> = AiGenerated(),
    val isSavingScore: Boolean = false,
)

/**
 * Something the AI generates on request (web `AiGeneratedList`): discussion questions or
 * fun facts. [items] is null until generated; an empty list means the model didn't
 * recognize the work. A failed regenerate keeps the previous items and sets [failed].
 */
data class AiGenerated<T>(
    val items: List<T>? = null,
    val isLoading: Boolean = false,
    val failed: Boolean = false,
)

sealed interface ReviewsEvent {
    data class Message(val message: UiMessage) : ReviewsEvent

    /** Open the system share sheet for a public link. */
    data class Share(val url: String, val title: String) : ReviewsEvent

    /** A work left a list (Up Next's "Review"), so the Lists tab is out of date. */
    data object ListsChanged : ReviewsEvent
}

sealed interface ReviewsAction {
    data object Refresh : ReviewsAction
    /** The tab became visible: Up Next may have changed on the Lists tab. */
    data object Shown : ReviewsAction
    data object StartUpNextReview : ReviewsAction
    /** New search text and/or filter picks. */
    data class Filter(val query: FilterQuery) : ReviewsAction
    data class Sort(val option: ReviewSortOption) : ReviewsAction
    data object ToggleSortDirection : ReviewsAction

    data class AddReview(val work: NewWork) : ReviewsAction
    /** A work another tab is moving into reviews (e.g. picked from a list). */
    data class ShowPending(val work: Work) : ReviewsAction
    data class RemoveReview(val work: Work) : ReviewsAction
    data class Share(val work: Work) : ReviewsAction

    data class OpenDetail(val workId: String) : ReviewsAction
    data object CloseDetail : ReviewsAction
    data class SaveScore(val workId: String, val score: Double) : ReviewsAction
    /** Scores a TV episode that isn't a work yet, through its show (web `scoreThroughShow`). */
    data class SaveEpisodeScore(val showWorkId: String, val address: TvAddress, val score: Double) : ReviewsAction
    data class ToggleShow(val showId: String) : ReviewsAction
    data class SelectSeason(val showId: String, val seasonNumber: Int) : ReviewsAction
    /** A season's episode listing is needed (its tab opened). */
    data class LoadSeason(val showId: String, val seasonNumber: Int) : ReviewsAction
    /** A just-added show's glow has played. */
    data class JustAddedSeen(val showId: String) : ReviewsAction
    data class SetReviewedDate(val workId: String, val date: LocalDate) : ReviewsAction
    /** Who added the work to reviews; null clears it (web #619, #630). */
    data class ChangeAddedBy(val workId: String, val userId: String?) : ReviewsAction
    data class DeleteScore(val workId: String) : ReviewsAction
    data class RevealScores(val workId: String) : ReviewsAction
    data class AddComment(val content: String, val spoiler: Boolean, val gifId: String? = null) : ReviewsAction
    /** Replaces the text and the GIF together: a null [gifId] removes the comment's GIF. */
    data class EditComment(val commentId: String, val content: String, val spoiler: Boolean, val gifId: String? = null) : ReviewsAction
    data class DeleteComment(val commentId: String) : ReviewsAction
    data object GenerateQuestions : ReviewsAction
    data object GenerateFunFacts : ReviewsAction
    data object RetryComments : ReviewsAction
}
