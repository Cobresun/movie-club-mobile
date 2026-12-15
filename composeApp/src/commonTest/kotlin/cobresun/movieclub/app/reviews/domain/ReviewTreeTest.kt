package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.TvAddress
import cobresun.movieclub.app.core.domain.TvLevel
import cobresun.movieclub.app.core.domain.TvSeasonSummary
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.core.domain.episodeCode
import cobresun.movieclub.app.core.domain.watchProvidersPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewTreeTest {
    private fun tv(
        level: TvLevel,
        showId: String = "100",
        season: Int? = null,
        episode: Int? = null,
        title: String = "Show",
        seasons: List<TvSeasonSummary> = emptyList(),
        airDate: String? = null,
    ) = WorkDetails.Tv(
        level = level, showId = showId, showTitle = "Show $showId", seasonNumber = season, episodeNumber = episode,
        title = title, overview = null, posterUrl = null, stillUrl = null, backdropUrl = null, airDate = airDate,
        runtimeMinutes = null, genres = listOf("Drama"), creators = emptyList(), networks = listOf("HBO"),
        castNames = emptyList(), status = null, numberOfSeasons = seasons.size, seasons = seasons, voteAverage = null,
    )

    private fun scores(vararg pairs: Pair<String, Double>, at: String = "2026-01-01T00:00:00Z") =
        pairs.associate { (user, value) -> user to MemberScore("$user-$value", user, value, at) }

    private fun show(
        id: String = "s",
        showId: String = "100",
        seasons: List<TvSeasonSummary> = listOf(TvSeasonSummary(1, "Season 1", 3), TvSeasonSummary(2, "Season 2", 2)),
        own: Map<String, MemberScore> = emptyMap(),
        addedAt: String = "2026-01-01T00:00:00Z",
    ) = Review(
        Work(id, WorkType.TV, "Show $showId", addedAt, null, "poster", showId, null, tv(TvLevel.SHOW, showId, seasons = seasons)),
        own, own.values.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
    )

    private fun episode(
        id: String,
        season: Int,
        number: Int,
        scores: Map<String, MemberScore>,
        showId: String = "100",
        parent: String = "s",
        addedAt: String = "2026-01-02T00:00:00Z",
    ) = Review(
        Work(id, WorkType.TV, "Ep $number", addedAt, null, null, "$showId:$season:$number", null,
            tv(TvLevel.EPISODE, showId, season, number, title = "Ep $number"), parentId = parent),
        scores, scores.values.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
    )

    @Test fun addressesRoundTrip() {
        assertEquals(TvAddress("95396", 1, 4), TvAddress.parse("95396:1:4"))
        assertEquals("95396:1:4", TvAddress("95396", 1, 4).format())
        assertEquals(TvLevel.SHOW, TvAddress.parse("95396")?.level)
        assertEquals(TvLevel.SEASON, TvAddress.parse("95396:2")?.level)
        assertNull(TvAddress.parse("tt123"))
        assertNull(TvAddress.parse("1:2:3:4"))
        assertNull(TvAddress.parse(null))
        assertEquals("S01E04", episodeCode(1, 4))
    }

    @Test fun watchProvidersFollowTheShow() {
        assertEquals("movie/27205", watchProvidersPath(WorkType.MOVIE, "27205"))
        assertEquals("tv/95396", watchProvidersPath(WorkType.TV, "95396:1:4"))
        assertNull(watchProvidersPath(WorkType.BOOK, "OL1W"))
    }

    @Test fun levelScoresAverageEachMemberBeforeTheClub() {
        // a scored two episodes (6 and 8 → 7), b one (10); the club's number is (7 + 10) / 2.
        val level = ReviewTree.levelScores(emptyMap(), listOf(scores("a" to 6.0, "b" to 10.0), scores("a" to 8.0)))
        assertEquals(7.0, level.scores.getValue("a").value)
        assertEquals(8.5, level.average)
        assertEquals(setOf("a", "b"), level.averagedMemberIds)
    }

    @Test fun ownScoreBeatsTheAverageBelow() {
        val level = ReviewTree.levelScores(scores("a" to 9.0), listOf(scores("a" to 2.0, "b" to 4.0)))
        assertEquals(9.0, level.scores.getValue("a").value)
        assertEquals(setOf("b"), level.averagedMemberIds)
        assertEquals(6.5, level.average)
    }

    @Test fun buildsSeasonsFromTmdbAndScoredEpisodes() {
        val reviews = listOf(
            show(),
            episode("e1", 1, 1, scores("a" to 8.0)),
            episode("e2", 1, 2, scores("a" to 6.0, "b" to 9.0)),
            episode("e3", 0, 1, scores("b" to 5.0)), // a special TMDB doesn't list
        )
        val shows = ReviewTree.buildShows(reviews)
        assertEquals(1, shows.size)
        val tree = shows.single()
        assertEquals(listOf(0, 1, 2), tree.seasons.map { it.seasonNumber })
        val s1 = tree.seasons[1]
        assertEquals(2, s1.scoredCount)
        assertEquals(3, s1.episodeCount)
        assertEquals(7.0, s1.scores.scores.getValue("a").value)
        // Show rollup: a = mean(7) of their season averages, b = mean(9, 5) = 7.
        assertEquals(7.0, tree.rollup.scores.getValue("b").value)
        assertEquals(3, tree.scoredCount)
        assertEquals(6, tree.episodeCount)
        assertEquals("1/3 episodes", ReviewTree.coverageLabel(1, 3))
    }

    @Test fun showsSortByLatestActivityAndPendingShowsAreLeftOut() {
        val pending = Review(Work("p", WorkType.TV, "Pending", "2026-03-01T00:00:00Z", null, null, "300", null, null), emptyMap(), null)
        val old = show("old", "100", addedAt = "2026-01-01T00:00:00Z")
        val recent = show("new", "200", addedAt = "2026-02-01T00:00:00Z")
        val oldEpisode = episode("e", 1, 1, scores("a" to 7.0, at = "2026-02-15T00:00:00Z"), showId = "100", parent = "old")
        val shows = ReviewTree.buildShows(listOf(pending, old, recent, oldEpisode))
        assertEquals(listOf("old", "new"), shows.map { it.workId })
        assertTrue(ReviewTree.isPendingShow(pending))
        assertFalse(ReviewTree.isPendingShow(old))
        assertEquals("old", ReviewTree.lastScoredShow(shows)?.workId)
    }

    @Test fun currentSeasonIsTheOneWithTheLatestReview() {
        val tree = ReviewTree.buildShows(
            listOf(
                show(),
                episode("e1", 1, 1, scores("a" to 8.0), addedAt = "2026-01-02T00:00:00Z"),
                episode("e2", 2, 1, scores("a" to 8.0), addedAt = "2026-01-05T00:00:00Z"),
            ),
        ).single()
        assertEquals(2, ReviewTree.currentSeasonNumber(tree))
        val fresh = ReviewTree.buildShows(listOf(show())).single()
        assertEquals(1, ReviewTree.currentSeasonNumber(fresh))
    }

    @Test fun matchingOneEpisodeKeepsTheWholeShow() {
        val all = listOf(show(), episode("e1", 1, 1, scores("a" to 8.0)), show("other", "200"))
        val kept = ReviewTree.wholeShows(all, listOf(all[1]))
        assertEquals(listOf("s", "e1"), kept.map { it.work.id })
    }

    @Test fun episodeCardsMergeTmdbWithScores() {
        val listed = ReviewTree.buildShows(listOf(show(), episode("e2", 1, 2, scores("a" to 8.0)))).single().seasons[0].episodes
        val tmdb = listOf(
            TvEpisode(1, "One", null, "still1", "2026-01-01", 50, null),
            TvEpisode(2, "Two", null, "still2", "2026-01-08", 50, null),
            TvEpisode(3, "Three", null, null, "2027-01-01", 50, null),
        )
        val cards = ReviewTree.buildEpisodeCards(1, tmdb, listed, today = "2026-12-15")
        assertEquals(listOf(1, 2, 3), cards.map { it.episodeNumber })
        assertNull(cards[0].node)
        assertEquals("e2", cards[1].node?.workId)
        assertEquals("Ep 2", cards[1].title)
        assertTrue(cards[0].aired)
        assertFalse(cards[2].aired)
        // Before TMDB answers, the scored episodes alone.
        assertEquals(listOf(2), ReviewTree.buildEpisodeCards(1, null, listed, "2026-12-15").map { it.episodeNumber })
    }

    @Test fun previewIsShapedAsTheEpisodeAndKeyedByAddress() {
        val tree = ReviewTree.buildShows(listOf(show())).single()
        val card = ReviewTree.buildEpisodeCards(1, listOf(TvEpisode(4, "Four", "Plot", "still", "2026-01-01", 45, 8.1)), emptyList(), "2026-12-15").single()
        val preview = ReviewTree.episodePreview(tree, 1, card)
        assertEquals("100:1:4", preview.work.externalId)
        assertEquals("s", preview.work.parentId)
        assertEquals(TvAddress("100", 1, 4), ReviewTree.previewAddress(preview.work.id))
        assertEquals(TvLevel.EPISODE, preview.work.tv?.level)
        assertEquals("Show 100: Four", preview.work.displayTitle)
        assertEquals("episode", preview.work.noun)
        assertNull(ReviewTree.previewAddress("s"))
    }

    @Test fun rollupsReadToOneDecimal() {
        assertEquals("8.0", ReviewTree.formatRollup(8.0))
        assertEquals("7.3", ReviewTree.formatRollup(7.25))
        assertEquals("—", ReviewTree.formatRollup(null))
        assertEquals(6.7, ReviewTree.roundToTenth(6.6666))
    }

    @Test fun onlyEpisodesAreScoredUnits() {
        assertFalse(show().work.isScoredUnit)
        assertTrue(episode("e", 1, 1, emptyMap()).work.isScoredUnit)
        assertEquals("show", show().work.noun)
    }
}
