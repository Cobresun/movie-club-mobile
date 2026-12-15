package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.TvAddress
import cobresun.movieclub.app.core.domain.TvLevel
import cobresun.movieclub.app.core.domain.TvSeasonSummary
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/*
 * A TV club's reviews as shows, seasons and episodes (port of web `reviewTree.ts` and
 * `episodeCards.ts`, #542). The reviews list is flat: a show's work, and each scored
 * episode's work under it (`parentId`). Seasons are never works: a season's row is
 * built from the show's TMDB season list and whichever of its episodes were scored.
 */

/**
 * A level's scores. A member's score is the one they set at this level (only a show can
 * be scored on its own), and only when they haven't set one is it the mean of their own
 * scores one level down. The club's number is the mean of those member scores, so a
 * member who scored only two episodes doesn't outweigh one who scored nine.
 */
data class LevelScores(
    val scores: Map<String, MemberScore>,
    val average: Double?,
    /** Members whose score here is averaged from the level below, not set. */
    val averagedMemberIds: Set<String> = emptySet(),
) {
    fun hasScoreFrom(userId: String?): Boolean = userId != null && userId in scores

    companion object {
        val EMPTY = LevelScores(emptyMap(), null)
    }
}

data class EpisodeNode(
    val review: Review,
    val episodeNumber: Int,
    val title: String,
    val airDate: String?,
) {
    val workId: String get() = review.work.id
    val scored: Boolean get() = review.scores.isNotEmpty()
}

data class SeasonNode(
    val seasonNumber: Int,
    val title: String,
    /** Each member's average over the episodes they scored; never scored on its own. */
    val scores: LevelScores,
    val episodes: List<EpisodeNode>,
    /** Episodes TMDB lists for the season: the coverage denominator. */
    val episodeCount: Int,
    val scoredCount: Int,
)

data class ShowNode(
    /** The show's own work, which a show score is written to. */
    val review: Review,
    val tv: WorkDetails.Tv,
    /** Each member's show score, or their average over their seasons. */
    val rollup: LevelScores,
    val seasons: List<SeasonNode>,
    val episodeCount: Int,
    val scoredCount: Int,
    /** ISO instant of the most recent score anywhere in the show. */
    val lastScoredAt: String?,
) {
    val workId: String get() = review.work.id
    val showId: String get() = tv.showId
    val title: String get() = tv.showTitle

    /** Year, network and season count; the coverage line beneath says the episode count. */
    val metaLine: String?
        get() = listOfNotNull(
            tv.airDate?.take(4)?.takeIf { it.length == 4 },
            tv.networks.firstOrNull(),
            tv.numberOfSeasons?.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" },
        ).joinToString(" · ").ifBlank { null }

    /** The latest thing that happened to the show: a score anywhere in it, or being added. */
    internal val lastActivity: String
        get() = lastScoredAt?.takeIf { it > review.work.addedAt } ?: review.work.addedAt

    fun season(number: Int?): SeasonNode? = seasons.firstOrNull { it.seasonNumber == number } ?: seasons.firstOrNull()
}

/** One episode in a season's list, scored or not (web `EpisodeCard`). */
data class EpisodeCard(
    val episodeNumber: Int,
    val title: String,
    val stillUrl: String?,
    val airDate: String?,
    /** The episode's work on the reviews list; absent until the club scores it. */
    val node: EpisodeNode?,
    /** TMDB's listing for it, which a preview is built from. */
    val tmdb: TvEpisode?,
    /** Whether it has aired, so there is something to score. */
    val aired: Boolean,
)

object ReviewTree {
    /** Prefix of the key a not-yet-scored episode's details open under (it has no work id). */
    const val EPISODE_PREVIEW_PREFIX = "episode-preview:"

    fun previewKey(address: TvAddress): String = EPISODE_PREVIEW_PREFIX + address.format()

    fun previewAddress(key: String): TvAddress? =
        key.takeIf { it.startsWith(EPISODE_PREVIEW_PREFIX) }?.let { TvAddress.parse(it.removePrefix(EPISODE_PREVIEW_PREFIX)) }

    fun levelScores(own: Map<String, MemberScore>, below: List<Map<String, MemberScore>>): LevelScores {
        val belowByMember = linkedMapOf<String, MutableList<Double>>()
        for (scores in below) {
            for ((memberId, score) in scores) belowByMember.getOrPut(memberId) { mutableListOf() } += score.value
        }
        val scores = LinkedHashMap(own)
        val averaged = mutableSetOf<String>()
        for ((memberId, values) in belowByMember) {
            if (memberId in scores) continue
            scores[memberId] = MemberScore(id = memberId, userId = memberId, value = values.average())
            averaged += memberId
        }
        val average = scores.values.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
        return LevelScores(scores, average, averaged)
    }

    /**
     * A TV club's show on its way: one whose TMDB details haven't cached on the server
     * yet, so it has no seasons to build a row from.
     */
    fun isPendingShow(review: Review): Boolean =
        review.work.type == WorkType.TV && review.work.parentId == null && review.work.tv == null

    /** Shows, most recently active first; pending shows ([isPendingShow]) are left out. */
    fun buildShows(reviews: List<Review>): List<ShowNode> {
        val shows = linkedMapOf<String, Review>()
        val episodesByShow = mutableMapOf<String, MutableList<EpisodeNode>>()
        for (review in reviews) {
            val tv = review.work.tv ?: continue
            when (tv.level) {
                TvLevel.SHOW -> shows[tv.showId] = review
                TvLevel.EPISODE -> tv.episodeNumber?.let { number ->
                    episodesByShow.getOrPut(tv.showId) { mutableListOf() } += EpisodeNode(review, number, tv.title, tv.airDate)
                }
                TvLevel.SEASON -> Unit
            }
        }
        return shows.map { (showId, showReview) ->
            val tv = showReview.work.tv!!
            val seasons = buildSeasons(tv.seasons, episodesByShow[showId].orEmpty())
            val episodes = seasons.flatMap { it.episodes }
            ShowNode(
                review = showReview,
                tv = tv,
                rollup = levelScores(showReview.scores, seasons.map { it.scores.scores }),
                seasons = seasons,
                // Summed from the seasons: a season's count is refreshed whenever one of its
                // episodes is scored, the show's is not.
                episodeCount = seasons.sumOf { it.episodeCount },
                scoredCount = episodes.count { it.scored },
                lastScoredAt = latestScoreDate(listOf(showReview) + episodes.map { it.review }),
            )
        }.sortedByDescending { it.lastActivity }
    }

    /**
     * Every season TMDB lists, so a club can open one it hasn't reached; a season TMDB
     * doesn't list (specials scored on purpose) still gets a row when it has a score.
     */
    private fun buildSeasons(summaries: List<TvSeasonSummary>, episodes: List<EpisodeNode>): List<SeasonNode> {
        val bySeason = episodes.groupBy { it.review.work.tv?.seasonNumber }.filterKeys { it != null }
        val all = summaries.associateBy { it.seasonNumber }.toMutableMap()
        for ((number, list) in bySeason) {
            if (number != null && number !in all) all[number] = TvSeasonSummary(number, "Season $number", list.size)
        }
        return all.values.sortedBy { it.seasonNumber }.map { summary ->
            val seasonEpisodes = bySeason[summary.seasonNumber].orEmpty().sortedBy { it.episodeNumber }
            SeasonNode(
                seasonNumber = summary.seasonNumber,
                title = summary.name,
                scores = levelScores(emptyMap(), seasonEpisodes.map { it.review.scores }),
                episodes = seasonEpisodes,
                episodeCount = maxOf(summary.episodeCount, seasonEpisodes.size),
                scoredCount = seasonEpisodes.count { it.scored },
            )
        }
    }

    /** The show the club scored most recently, which a visit opens on. */
    fun lastScoredShow(shows: List<ShowNode>): ShowNode? =
        shows.filter { it.lastScoredAt != null }.maxByOrNull { it.lastScoredAt!! }

    /** The season holding the club's latest review, or the first before anything's scored. */
    fun currentSeasonNumber(show: ShowNode): Int? {
        var latest: Pair<String, Int>? = null
        for (season in show.seasons) {
            for (episode in season.episodes) {
                val date = episode.review.work.addedAt
                if (latest == null || date > latest.first) latest = date to season.seasonNumber
            }
        }
        return latest?.second ?: show.seasons.firstOrNull()?.seasonNumber
    }

    /**
     * Every work of each show [matched] touches: a search hitting one episode, or a filter
     * only episodes carry (season, runtime), keeps the whole show. A pending show stays
     * when it matched.
     */
    fun wholeShows(all: List<Review>, matched: List<Review>): List<Review> {
        val showIds = matched.mapNotNullTo(HashSet()) { it.work.tv?.showId }
        val matchedIds = matched.mapTo(HashSet()) { it.work.id }
        return all.filter { review ->
            if (isPendingShow(review)) review.work.id in matchedIds
            else review.work.tv?.showId?.let { it in showIds } == true
        }
    }

    /**
     * Every episode of a season, in order: TMDB decides which exist, the reviews list
     * which were scored. A scored episode TMDB no longer lists is kept, so a score is never
     * hidden. Until the listing arrives the list is the scored episodes alone.
     */
    fun buildEpisodeCards(
        seasonNumber: Int,
        tmdbEpisodes: List<TvEpisode>?,
        listed: List<EpisodeNode>,
        /** Today as an ISO calendar day ("2026-12-15"). */
        today: String,
    ): List<EpisodeCard> {
        val byNumber = listed.associateBy { it.episodeNumber }
        val cards = linkedMapOf<Int, EpisodeCard>()
        for (episode in tmdbEpisodes.orEmpty()) {
            val node = byNumber[episode.episodeNumber]
            cards[episode.episodeNumber] = EpisodeCard(
                episodeNumber = episode.episodeNumber,
                title = node?.title ?: episode.name ?: cobresun.movieclub.app.core.domain.episodeCode(seasonNumber, episode.episodeNumber),
                stillUrl = node?.review?.work?.stillUrl ?: episode.stillUrl,
                airDate = episode.airDate ?: node?.airDate,
                node = node,
                tmdb = episode,
                aired = node != null || (episode.airDate != null && episode.airDate <= today),
            )
        }
        for (node in listed) {
            if (node.episodeNumber in cards) continue
            cards[node.episodeNumber] = EpisodeCard(
                episodeNumber = node.episodeNumber,
                title = node.title,
                stillUrl = node.review.work.stillUrl,
                airDate = node.airDate,
                node = node,
                tmdb = null,
                aired = true,
            )
        }
        return cards.values.sortedBy { it.episodeNumber }
    }

    /**
     * An episode nobody has scored, shaped as the work it becomes once someone does, so its
     * details can open before it is on the reviews list (web `episodePreview`).
     */
    fun episodePreview(show: ShowNode, seasonNumber: Int, card: EpisodeCard): Review {
        val address = TvAddress(show.showId, seasonNumber, card.episodeNumber)
        val episode = card.tmdb
        val tv = show.tv.copy(
            level = TvLevel.EPISODE,
            seasonNumber = seasonNumber,
            episodeNumber = card.episodeNumber,
            title = card.title,
            overview = episode?.overview,
            stillUrl = card.stillUrl,
            backdropUrl = null,
            airDate = card.airDate,
            runtimeMinutes = episode?.runtimeMinutes,
            status = null,
            numberOfSeasons = null,
            seasons = emptyList(),
            voteAverage = episode?.voteAverage,
            cast = emptyList(),
        )
        return Review(
            work = Work(
                id = previewKey(address),
                type = WorkType.TV,
                title = card.title,
                addedAt = "",
                addedDate = null,
                imageUrl = show.review.work.imageUrl,
                externalId = address.format(),
                addedByUserId = null,
                details = tv,
                parentId = show.workId,
            ),
            scores = emptyMap(),
            average = null,
        )
    }

    fun coverageLabel(scored: Int, total: Int): String = "$scored/$total episodes"

    /** How much of the coverage bar is filled, 0..1. */
    fun coverageFraction(scored: Int, total: Int): Float =
        if (total == 0) 0f else (scored.toFloat() / total).coerceIn(0f, 1f)

    /** A season has no work of its own to reveal by, so it reveals by its address. */
    fun seasonRevealKey(showId: String, seasonNumber: Int): String = TvAddress(showId, seasonNumber).format()

    /** "7.3", or "—" when nobody has scored (web `formatRollup`). */
    fun formatRollup(average: Double?): String = average?.let(::oneDecimal) ?: "—"

    /** Always one decimal, like JS `toFixed(1)`: "8.0", "7.3". */
    fun oneDecimal(value: Double): String {
        val tenths = (value * 10).roundToLong()
        val sign = if (tenths < 0) "-" else ""
        val abs = kotlin.math.abs(tenths)
        return "$sign${abs / 10}.${abs % 10}"
    }

    /** One-decimal rounding of a value, for a member's averaged number (web `Number(x.toFixed(1))`). */
    fun roundToTenth(value: Double): Double = (value * 10).roundToInt() / 10.0

    private fun latestScoreDate(reviews: List<Review>): String? =
        reviews.flatMap { review -> review.scores.values.mapNotNull { it.createdAt } }.maxOrNull()
}
