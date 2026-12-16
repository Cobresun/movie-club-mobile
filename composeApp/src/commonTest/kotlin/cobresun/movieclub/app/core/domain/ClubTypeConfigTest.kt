package cobresun.movieclub.app.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ClubTypeConfigTest {
    @Test fun countLabelIsSingularForOneWorkOfEachType() {
        assertEquals("movie watched", ClubType.MOVIE.config.countLabelFor(1))
        assertEquals("book read", ClubType.BOOK.config.countLabelFor(1))
        assertEquals("episode watched", ClubType.TV.config.countLabelFor(1))
    }

    @Test fun countLabelIsPluralForNoneOrMany() {
        for (count in listOf(0, 2, 1_000)) {
            assertEquals("movies watched", ClubType.MOVIE.config.countLabelFor(count))
            assertEquals("books read", ClubType.BOOK.config.countLabelFor(count))
            assertEquals("episodes watched", ClubType.TV.config.countLabelFor(count))
        }
    }

    @Test fun nounAgreesWithTheCount() {
        assertEquals(listOf("movie", "movies", "movies"), listOf(1, 0, 2).map { ClubType.MOVIE.config.nounFor(it) })
        assertEquals(listOf("book", "books", "books"), listOf(1, 0, 2).map { ClubType.BOOK.config.nounFor(it) })
        assertEquals(listOf("episode", "episodes", "episodes"), listOf(1, 0, 2).map { ClubType.TV.config.nounFor(it) })
    }
}
