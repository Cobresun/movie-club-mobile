package cobresun.movieclub.app

import cobresun.movieclub.app.app.ClubSection
import cobresun.movieclub.app.app.DeepLink
import cobresun.movieclub.app.app.DeepLinks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinksTest {
    @Test
    fun parsesHttpsInvite() {
        assertEquals(DeepLink.JoinClub("abc123"), DeepLinks.parse("https://movie-club.app/join-club/abc123"))
        assertEquals(DeepLink.JoinClub("abc123"), DeepLinks.parse("https://www.movie-club.app/join-club/abc123/?x=1"))
    }

    @Test
    fun parsesCustomSchemeInvite() {
        assertEquals(DeepLink.JoinClub("tok"), DeepLinks.parse("movieclub://join-club/tok"))
        assertEquals(DeepLink.JoinClub("tok"), DeepLinks.parse("movieclub:///join-club/tok#frag"))
    }

    @Test
    fun rejectsOtherLinks() {
        assertNull(DeepLinks.parse("https://evil.com/join-club/abc"))
        assertNull(DeepLinks.parse("https://movie-club.app/share/club/foo/review"))
        assertNull(DeepLinks.parse("https://movie-club.app/share/club/foo/unknown"))
        assertNull(DeepLinks.parse("https://movie-club.app/join-club/"))
        assertNull(DeepLinks.parse("ftp://movie-club.app/join-club/a"))
        assertNull(DeepLinks.parse("not a url"))
    }

    @Test
    fun parsesSharedReviewLinks() {
        val expected = DeepLink.Club("mobile-test-club", ClubSection.REVIEWS, reviewWorkId = "w1")
        assertEquals(expected, DeepLinks.parse("https://movie-club.app/share/club/mobile-test-club/review/w1"))
        assertEquals(expected, DeepLinks.parse("movieclub://share/club/mobile-test-club/review/w1"))
        assertEquals(DeepLink.Club("c", ClubSection.STATISTICS), DeepLinks.parse("https://movie-club.app/share/club/c/statistics"))
        assertEquals(DeepLink.Club("c", ClubSection.LISTS, listId = "l1"), DeepLinks.parse("https://movie-club.app/share/club/c/list/l1"))
    }

    @Test
    fun parsesClubSectionLinks() {
        assertEquals(DeepLink.Club("c"), DeepLinks.parse("https://movie-club.app/club/c"))
        assertEquals(DeepLink.Club("c", ClubSection.REVIEWS), DeepLinks.parse("https://movie-club.app/club/c/reviews"))
        assertEquals(DeepLink.Club("c", ClubSection.LISTS), DeepLinks.parse("https://movie-club.app/club/c/watch-list"))
        assertEquals(DeepLink.Club("c", ClubSection.AWARDS), DeepLinks.parse("https://movie-club.app/club/c/awards/2025"))
        assertEquals(DeepLink.Club("c", ClubSection.SETTINGS), DeepLinks.parse("movieclub://club/c/settings"))
    }

    @Test
    fun handleStoresUntilConsumed() {
        DeepLinks.handle("movieclub://join-club/xyz")
        val link = DeepLinks.pending.value
        assertEquals(DeepLink.JoinClub("xyz"), link)
        DeepLinks.consume(link!!)
        assertNull(DeepLinks.pending.value)
    }

    @Test
    fun parsesWrappedAndInviteLinks() {
        assertEquals(
            DeepLink.Club("my-club", ClubSection.WRAPPED, wrappedYear = 2025),
            DeepLinks.parse("https://movie-club.app/club/my-club/wrapped/2025"),
        )
        assertEquals(
            DeepLink.Club("my-club", ClubSection.WRAPPED),
            DeepLinks.parse("https://movie-club.app/club/my-club/wrapped"),
        )
        assertEquals(
            DeepLink.Club("my-club", ClubSection.SETTINGS),
            DeepLinks.parse("https://movie-club.app/club/my-club/invite"),
        )
    }

    @Test
    fun parsesReelatedLinks() {
        assertEquals(DeepLink.DailyGame("movie"), DeepLinks.parse("https://movie-club.app/reelated?utm_source=share"))
        assertEquals(DeepLink.DailyGame("tv"), DeepLinks.parse("https://movie-club.app/reelated/tv"))
        assertEquals(DeepLink.DailyGame("movie", archive = true), DeepLinks.parse("https://movie-club.app/reelated/archive?day=2026-12-01"))
        assertEquals(DeepLink.DailyGame("tv", archive = true), DeepLinks.parse("movieclub://reelated/tv/archive"))
        assertEquals(DeepLink.DailyGame("movie", date = "2026-12-01"), DeepLinks.parse("https://movie-club.app/reelated/2026-12-01"))
        assertEquals(DeepLink.DailyGame("tv", date = "2026-12-01"), DeepLinks.parse("movieclub://reelated/tv/2026-12-01"))
        assertEquals(DeepLink.DailyGame("movie"), DeepLinks.parse("movieclub://reelated"))
        // Old shared /play links still reach their game.
        assertEquals(DeepLink.DailyGame("movie"), DeepLinks.parse("https://movie-club.app/play"))
        assertEquals(DeepLink.DailyGame("tv"), DeepLinks.parse("https://movie-club.app/play/tv"))
        assertEquals(DeepLink.DailyGame("movie"), DeepLinks.parse("https://movie-club.app/play/book"))
    }
}
