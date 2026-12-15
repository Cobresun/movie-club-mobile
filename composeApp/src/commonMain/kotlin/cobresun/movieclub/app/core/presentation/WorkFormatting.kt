package cobresun.movieclub.app.core.presentation

import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.core.domain.clubType
import cobresun.movieclub.app.core.domain.config
import kotlinx.datetime.LocalDate
import cobresun.movieclub.app.core.domain.formatRuntime
import kotlin.math.round

internal val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "Oct 16, 2026" */
fun LocalDate.formatShort(): String = "${MONTHS[month.ordinal]} $day, $year"

/** Compact secondary line under a poster: "2010 · Christopher Nolan" or "1965 · Frank Herbert". */
fun Work.posterSubtitle(): String? {
    val person = when (val d = details) {
        is WorkDetails.Movie -> d.directors.firstOrNull()
        is WorkDetails.Book -> d.authors.firstOrNull()
        is WorkDetails.Tv -> d.networks.firstOrNull()
        null -> null
    }
    return listOfNotNull(year?.toString(), person).joinToString(" · ").ifBlank { null }
}

/** Facts row in detail sheets: year, runtime/pages, genres. */
fun Work.metaFacts(includeTmdbRating: Boolean = true): List<String> = when (val d = details) {
    is WorkDetails.Movie -> listOfNotNull(
        year?.toString(),
        d.runtimeMinutes?.let(::formatRuntime),
        d.voteAverage?.takeIf { it > 0 && includeTmdbRating }?.let { "TMDB " + (round(it * 10) / 10).toString() },
    )

    is WorkDetails.Book -> listOfNotNull(
        year?.toString(),
        d.pageCount?.let { "$it pages" },
    )

    is WorkDetails.Tv -> listOfNotNull(
        year?.toString(),
        d.numberOfSeasons?.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" },
        d.runtimeMinutes?.let(::formatRuntime),
    )

    null -> listOfNotNull(year?.toString())
}

/** One work of this type as a club adds it ("movie", "book", "show"). */
val WorkType.noun: String
    get() = clubType.config.addNoun

val WorkType.finishedVerb: String
    get() = clubType.config.finishedVerb
