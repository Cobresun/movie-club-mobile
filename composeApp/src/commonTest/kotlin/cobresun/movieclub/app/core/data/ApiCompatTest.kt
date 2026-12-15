package cobresun.movieclub.app.core.data

import cobresun.movieclub.app.club.data.dto.ClubFeaturesPatchDto
import cobresun.movieclub.app.club.data.dto.ClubSettingsPatchDto
import cobresun.movieclub.app.club.data.dto.InviteInfoDto
import cobresun.movieclub.app.club.data.mappers.toDomain
import cobresun.movieclub.app.club.data.mappers.toPreview
import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.core.data.dto.ClubPreviewDto
import cobresun.movieclub.app.core.data.dto.WorkListItemDto
import cobresun.movieclub.app.core.data.mappers.toWork
import cobresun.movieclub.app.core.data.mappers.toWorkDetails
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.core.domain.TvLevel
import cobresun.movieclub.app.filters.domain.FilterQuery
import cobresun.movieclub.app.filters.domain.FilterSelection
import cobresun.movieclub.app.filters.domain.FilterTarget
import cobresun.movieclub.app.filters.domain.castNamesOf
import cobresun.movieclub.app.filters.domain.computeFilters
import cobresun.movieclub.app.lists.data.dto.NextWorkDto
import cobresun.movieclub.app.lists.data.mappers.toUpNext
import cobresun.movieclub.app.member.data.mappers.toClub
import cobresun.movieclub.app.reviews.data.dto.CommentBodyDto
import cobresun.movieclub.app.reviews.data.dto.CommentDto
import cobresun.movieclub.app.reviews.data.dto.ReviewItemDto
import cobresun.movieclub.app.reviews.data.mappers.toReview
import cobresun.movieclub.app.reviews.data.mappers.toReviewComment
import kotlinx.datetime.TimeZone
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Bodies shaped like what production (web e5968522) sends, decoded with the same
 * settings as the app's HTTP client, so a server change that would break a screen
 * fails here first.
 */
class ApiCompatTest {
    // HttpClientFactory's JSON: unknown keys ignored, defaults not encoded.
    private val json = Json { ignoreUnknownKeys = true }

    // `ok<ClubPreview[]>` from GET /api/member/clubs (ClubRepository.toClubPreview).
    private val clubsJson = """
        [{"clubId":"1","clubName":"Cobresun","slug":"cobresun","slugUpdatedAt":"Mon Oct 19 2026 13:28:45 GMT+0000",
          "type":"movie","reviewsListId":"11","settings":{"features":{"awards":true,"funFacts":false}}},
         {"clubId":"2","clubName":"Page Turners","slug":"page-turners","type":"book","reviewsListId":"22",
          "settings":{"features":{"awards":false,"funFacts":true}}},
         {"clubId":"3","clubName":"Couch Crew","slug":"couch-crew","type":"tv","reviewsListId":"33",
          "settings":{"features":{"awards":false,"funFacts":false}}},
         {"clubId":"4","clubName":"Future","slug":"future","type":"podcast","settings":{"features":{}}}]
    """.trimIndent()

    @Test
    fun clubsListKeepsClubsOfEveryType() {
        val previews = json.decodeFromString(ListSerializer(ClubPreviewDto.serializer()), clubsJson)
        val clubs = previews.map { it.toClub() }

        assertEquals(4, clubs.size)
        assertEquals(listOf(ClubType.MOVIE, ClubType.BOOK), clubs.take(2).map { it.type })
        // TV clubs (web #542) are their own type; a later type still lists, read as a movie club.
        assertEquals(ClubType.TV, clubs[2].type)
        assertEquals(ClubType.MOVIE, clubs[3].type)
        assertEquals("tv", previews[2].type)
    }

    @Test
    fun previewCarriesReviewsListIdAndSettings() {
        val preview = json.decodeFromString(ListSerializer(ClubPreviewDto.serializer()), clubsJson).first()

        assertEquals("11", preview.reviewsListId)
        assertEquals(ClubFeatures(awards = true, funFacts = false), preview.settings?.features?.toClubFeatures())
        // A feature a club never set reads as off, as on web (DEFAULT_CLUB_SETTINGS).
        val future = json.decodeFromString(ListSerializer(ClubPreviewDto.serializer()), clubsJson).last()
        assertEquals(ClubFeatures(), future.settings?.features?.toClubFeatures())
        assertNull(future.reviewsListId)
    }

    @Test
    fun clubsListKeptBeforeTheUpdateStillDecodes() {
        // OfflineStore keeps the old member ClubDto shape on disk.
        val old = """[{"clubId":"1","clubName":"Cobresun","slug":"cobresun","type":"movie"}]"""
        val club = json.decodeFromString(ListSerializer(ClubPreviewDto.serializer()), old).single()
        assertNull(club.settings)
        assertEquals("cobresun", club.toClub().slug)
    }

    @Test
    fun settingsPatchNamesOnlyTheChangedFeature() {
        val body = json.encodeToString(ClubSettingsPatchDto.serializer(), ClubSettingsPatchDto(ClubFeaturesPatchDto(funFacts = true)))
        assertEquals("""{"features":{"funFacts":true}}""", body)
    }

    @Test
    fun inviteInfoIsAFullPreview() {
        // `ok<ClubInviteDetails>({ ...invite.club, expiresAt })` from GET /api/club/joinInfo/:token.
        val dto = json.decodeFromString(
            InviteInfoDto.serializer(),
            """{"clubId":"2","clubName":"Page Turners","slug":"page-turners","type":"book","reviewsListId":"22",
               "settings":{"features":{"awards":false,"funFacts":false}},"expiresAt":"2026-12-16T10:00:00.000Z"}""",
        )
        assertEquals(ClubType.BOOK, dto.toDomain().type)
        assertEquals("22", dto.toPreview().reviewsListId)
    }

    // `ok<NextWorkResponse>` from GET /api/club/:slug/nextWork (web #657).
    @Test
    fun nextWorkCarriesTheWorkAndItsList() {
        val dto = json.decodeFromString(
            NextWorkDto.serializer(),
            """{"workId":"42","work":{"id":"42","title":"Heat","type":"movie","createdDate":"2026-12-01T10:00:00.000Z",
               "imageUrl":"https://image.tmdb.org/t/p/w154/heat.jpg","externalId":"949","addedBy":"u1",
               "externalData":{"kind":"movie","majorCastNames":["Al Pacino"],"directors":[],"genres":["Crime"],
                 "production_companies":[],"production_countries":[],"poster_path":"/heat.jpg"},
               "sourceListId":"5","sourceListTitle":"Watch list"}}""",
        )
        val upNext = dto.toUpNext(TimeZone.UTC)

        assertEquals("42", upNext.workId)
        assertEquals("5", upNext.work?.listId)
        assertEquals("Watch list", upNext.work?.listTitle)
        assertEquals("Heat", upNext.work?.work?.title)
        assertEquals("u1", upNext.work?.work?.addedByUserId)
    }

    @Test
    fun nextWorkOnNoListHasNoWork() {
        // A pick that was reviewed since, or nothing pinned: `work` (or both) left out.
        assertNull(json.decodeFromString(NextWorkDto.serializer(), """{"workId":"42"}""").toUpNext().work)
        assertNull(json.decodeFromString(NextWorkDto.serializer(), """{}""").toUpNext().workId)
        // PUT sends only the id.
        assertEquals("""{"workId":"42"}""", json.encodeToString(NextWorkDto.serializer(), NextWorkDto("42")))
    }

    // `ok<DetailedReviewListItem[]>` from GET /api/club/:slug/list/reviews.
    private val reviewsJson = """
        [{"id":"7","title":"Heat","createdDate":"2026-11-02T01:00:00.000Z","type":"movie",
          "imageUrl":"https://image.tmdb.org/t/p/w154/heat.jpg","externalId":"949","addedBy":"u2",
          "scores":{"u1":{"id":"s1","created_date":"2026-11-03T00:00:00.000Z","score":8.5},
                    "average":{"id":"average","created_date":"2026-11-03T00:00:00.000Z","score":8.5}},
          "externalData":{"kind":"movie","majorCastNames":["Al Pacino","Robert De Niro"],
            "directors":[{"name":"Michael Mann","profilePath":"/mm.jpg"}],"genres":["Crime","Drama"],
            "production_companies":["Warner Bros."],"production_countries":["United States of America"],
            "collection":{"id":1,"name":"x"},"poster_path":"/heat-new.jpg","release_date":"1995-12-15","runtime":170}},
         {"id":"8","parentId":"9","title":"Pilot","createdDate":"2026-11-04T00:00:00.000Z","type":"tv",
          "externalId":"95396:1:1","scores":{},
          "externalData":{"kind":"tv","level":"episode","showId":"95396","showTitle":"Severance","title":"Good News About Hell",
            "posterPath":"/sev.jpg","stillPath":"/still.jpg","genres":["Drama"],"creators":[],"networks":[],"castNames":[]}}]
    """.trimIndent()

    @Test
    fun reviewsListDecodesTheSlimPayload() {
        val items = json.decodeFromString(ListSerializer(ReviewItemDto.serializer()), reviewsJson)
        val review = items.first().toReview(TimeZone.UTC)

        assertEquals("u2", review.work.addedByUserId)
        assertEquals(8.5, review.average)
        // Web #699: the card shows the current TMDB poster, not the image captured on add.
        assertEquals("https://image.tmdb.org/t/p/w342/heat-new.jpg", review.work.imageUrl)
        val movie = assertIs<WorkDetails.Movie>(review.work.details)
        // Web #663: no castNames, overview or tagline in bulk payloads.
        assertTrue(movie.castNames.isEmpty())
        assertEquals(listOf("Al Pacino", "Robert De Niro"), movie.majorCastNames)
        assertNull(movie.overview)

        // A TV episode is a child of its show's row.
        assertEquals("9", items[1].parentId)
        assertNull(items.first().parentId)
    }

    @Test
    fun tvEpisodesMapWithTheirShowAndStill() {
        val episode = json.decodeFromString(ListSerializer(ReviewItemDto.serializer()), reviewsJson)[1].toReview(TimeZone.UTC)
        assertEquals(WorkType.TV, episode.work.type)
        assertEquals("9", episode.work.parentId)
        val tv = assertIs<WorkDetails.Tv>(episode.work.details)
        assertEquals(TvLevel.EPISODE, tv.level)
        assertEquals("95396", tv.showId)
        assertEquals(1, tv.seasonNumber)
        assertEquals(1, tv.episodeNumber)
        assertEquals("Severance: Good News About Hell", episode.work.displayTitle)
        assertEquals("https://image.tmdb.org/t/p/w342/sev.jpg", episode.work.imageUrl)
        assertEquals("https://image.tmdb.org/t/p/w300/still.jpg", episode.work.stillUrl)
        assertEquals("episode", episode.work.noun)
        assertTrue(episode.work.isScoredUnit)
        assertEquals(WorkType.TV, WorkType.from("tv"))
        assertEquals(WorkType.MOVIE, WorkType.from("podcast"))
    }

    @Test
    fun detailsEndpointCastFillsCastNames() {
        // `ok<DetailedWorkData | null>` from GET /api/club/:slug/work/:workId/details.
        val details = json.parseToJsonElement(
            """{"kind":"movie","majorCastNames":["Al Pacino"],"directors":[],"genres":[],"production_companies":[],
               "production_countries":[],"overview":"Cops and robbers.","tagline":"A Los Angeles crime saga",
               "actors":[{"name":"Al Pacino","character":"Hanna","profilePath":"/ap.jpg"},
                         {"name":"Val Kilmer","character":null,"profilePath":null}]}""",
        ).toWorkDetails()
        val movie = assertIs<WorkDetails.Movie>(details)
        assertEquals(listOf("Al Pacino", "Val Kilmer"), movie.castNames)
        assertEquals("Cops and robbers.", movie.overview)
        assertEquals(2, movie.cast.size)
    }

    @Test
    fun castFilterReadsTheCastNamesIndex() {
        val reviews = json.decodeFromString(ListSerializer(ReviewItemDto.serializer()), reviewsJson).take(1).map { it.toReview(TimeZone.UTC) }
        // `ok<CastNamesByExternalId>` from GET /api/club/:slug/list/cast-names.
        val index = json.decodeFromString<Map<String, List<String>>>("""{"949":["Al Pacino","Robert De Niro","Val Kilmer"]}""")

        fun filters(names: Map<String, List<String>>, query: FilterQuery = FilterQuery()) = computeFilters(
            items = reviews,
            query = query,
            clubType = ClubType.MOVIE,
            id = { it.work.id },
            target = { FilterTarget(it.work, it.average, names.castNamesOf(it.work)) },
        )

        // Before the index loads there is no cast to offer.
        assertFalse(filters(emptyMap()).options.any { it.key == "actor" })
        assertTrue(filters(index).options.any { it.key == "actor" })
        val picked = filters(index, FilterQuery().with("actor", FilterSelection.Choice(listOf("Val Kilmer"))))
        assertEquals(1, picked.filtered.size)
    }

    @Test
    fun gifOnlyCommentsDecode() {
        // `ok<WorkCommentDto[]>`: content is "" when the comment is only a GIF (web #692).
        val comment = json.decodeFromString(
            CommentDto.serializer(),
            """{"id":"c1","workId":"7","userId":"u1","userName":"Brian","content":"","gifId":"3o7btPCcdNniyf0ArS",
               "createdDate":"2026-12-01T00:00:00.000Z","spoiler":false}""",
        ).toReviewComment(TimeZone.UTC)
        assertEquals("3o7btPCcdNniyf0ArS", comment.gifId)
        assertEquals("https://media.giphy.com/media/3o7btPCcdNniyf0ArS/200.webp", comment.gifUrl)
        assertEquals("", comment.content)
    }

    @Test
    fun commentBodiesCarryTheGifOnlyWhenThereIsOne() {
        val plain = json.encodeToString(CommentBodyDto.serializer(), CommentBodyDto("Great", spoiler = false))
        assertEquals("""{"content":"Great","spoiler":false}""", plain)
        val withGif = json.parseToJsonElement(
            json.encodeToString(CommentBodyDto.serializer(), CommentBodyDto("", spoiler = true, gifId = "abc123")),
        ) as JsonObject
        assertEquals("\"abc123\"", withGif["gifId"].toString())
    }

    @Test
    fun workListItemsStillDecode() {
        // `ok<DetailedWorkListItem[]>` from GET /api/club/:slug/list/:listId: a book is unchanged.
        val work: Work = json.decodeFromString(
            WorkListItemDto.serializer(),
            """{"id":"1","title":"Dune","type":"book","createdDate":"2026-12-01T00:00:00.000Z","externalId":"g1",
               "externalData":{"kind":"book","title":"Dune","authors":["Frank Herbert"],"subjects":[],"coverUrl":"http://x/c.jpg"}}""",
        ).toWork(TimeZone.UTC)
        assertEquals(WorkType.BOOK, work.type)
        assertEquals("https://x/c.jpg", work.imageUrl)
        assertIs<WorkDetails.Book>(work.details)
    }
}
