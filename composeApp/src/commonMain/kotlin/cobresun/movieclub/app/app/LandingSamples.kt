package cobresun.movieclub.app.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import movieclub.composeapp.generated.resources.Res
import movieclub.composeapp.generated.resources.landing_covenant_of_water
import movieclub.composeapp.generated.resources.landing_demon_copperhead
import movieclub.composeapp.generated.resources.landing_dune_part_two
import movieclub.composeapp.generated.resources.landing_past_lives
import movieclub.composeapp.generated.resources.landing_perfect_days
import movieclub.composeapp.generated.resources.landing_piranesi
import movieclub.composeapp.generated.resources.landing_severance
import movieclub.composeapp.generated.resources.landing_shogun
import movieclub.composeapp.generated.resources.landing_slow_horses
import movieclub.composeapp.generated.resources.landing_the_bear
import movieclub.composeapp.generated.resources.landing_the_holdovers
import movieclub.composeapp.generated.resources.landing_tomorrow_and_tomorrow
import org.jetbrains.compose.resources.DrawableResource

/*
 * The made-up clubs the landing pages preview (web `landingPreview.ts` per club
 * type and the `landing/` components). Nothing here comes from the server.
 */

/** The sample club's members; [LANDING_YOU] is the visitor's seat. */
internal val LANDING_MEMBERS = listOf("Maya", "Jordan", "Sam", "Priya")
internal const val LANDING_YOU = "Maya"

internal data class LandingWork(
    val title: String,
    val subtitle: String,
    val poster: DrawableResource,
    /** Member name to score; a member missing here hasn't scored it. */
    val scores: Map<String, Double>,
) {
    /** Everyone else's scores stay hidden until you've scored it yourself. */
    val revealed: Boolean get() = LANDING_YOU in scores
    val average: Double get() = scores.values.average()
}

internal data class LandingClub(
    /** "Movies", "Books", "TV shows": the club-type chips and the toggle. */
    val pluralLabel: String,
    /** "Movie club", for the meta line under the club name. */
    val label: String,
    val icon: ImageVector,
    val clubName: String,
    /** TV shows use wide stills instead of portrait posters. */
    val landscape: Boolean,
    val works: List<LandingWork>,
) {
    val metaLine: String get() = "$label · ${LANDING_MEMBERS.size} members"
}

internal val LANDING_CLUBS = listOf(
    LandingClub(
        pluralLabel = "Movies",
        label = "Movie club",
        icon = Icons.Default.Movie,
        clubName = "Thursday Night Film Society",
        landscape = false,
        works = listOf(
            LandingWork("Dune: Part Two", "2024", Res.drawable.landing_dune_part_two, mapOf("Jordan" to 6.5, "Sam" to 8.0, "Priya" to 5.5)),
            LandingWork("The Holdovers", "2023", Res.drawable.landing_the_holdovers, mapOf("Maya" to 7.5, "Jordan" to 8.0, "Sam" to 9.0, "Priya" to 7.0)),
            LandingWork("Perfect Days", "2023", Res.drawable.landing_perfect_days, mapOf("Maya" to 8.0, "Jordan" to 9.0, "Sam" to 7.5, "Priya" to 8.0)),
            LandingWork("Past Lives", "2023", Res.drawable.landing_past_lives, mapOf("Maya" to 9.0, "Jordan" to 8.5, "Sam" to 6.0, "Priya" to 9.5)),
        ),
    ),
    LandingClub(
        pluralLabel = "Books",
        label = "Book club",
        icon = Icons.AutoMirrored.Filled.MenuBook,
        clubName = "Second Chapter Book Club",
        landscape = false,
        works = listOf(
            LandingWork("The Covenant of Water", "Abraham Verghese", Res.drawable.landing_covenant_of_water, mapOf("Jordan" to 7.0, "Sam" to 7.5, "Priya" to 6.0)),
            LandingWork("Tomorrow, and Tomorrow, and Tomorrow", "Gabrielle Zevin", Res.drawable.landing_tomorrow_and_tomorrow, mapOf("Maya" to 7.0, "Jordan" to 9.5, "Sam" to 6.5, "Priya" to 8.0)),
            LandingWork("Demon Copperhead", "Barbara Kingsolver", Res.drawable.landing_demon_copperhead, mapOf("Maya" to 8.5, "Jordan" to 9.0, "Sam" to 7.0, "Priya" to 8.5)),
            LandingWork("Piranesi", "Susanna Clarke", Res.drawable.landing_piranesi, mapOf("Maya" to 9.0, "Jordan" to 8.5, "Sam" to 9.5, "Priya" to 8.0)),
        ),
    ),
    LandingClub(
        pluralLabel = "TV shows",
        label = "TV club",
        icon = Icons.Default.Tv,
        clubName = "Episode Night",
        landscape = true,
        works = listOf(
            LandingWork("The Bear", "Season 3 · Episode 1", Res.drawable.landing_the_bear, mapOf("Jordan" to 6.5, "Sam" to 8.0, "Priya" to 7.5)),
            LandingWork("Slow Horses", "Season 4 · Episode 1", Res.drawable.landing_slow_horses, mapOf("Maya" to 8.0, "Jordan" to 7.5, "Sam" to 8.0, "Priya" to 7.0)),
            LandingWork("Shōgun", "Season 1 · Episode 10", Res.drawable.landing_shogun, mapOf("Maya" to 9.0, "Jordan" to 8.0, "Sam" to 9.5, "Priya" to 8.5)),
            LandingWork("Severance", "Season 2 · Episode 10", Res.drawable.landing_severance, mapOf("Maya" to 9.5, "Jordan" to 9.0, "Sam" to 8.5, "Priya" to 9.0)),
        ),
    ),
)

/** The shared watchlist "Spin again" cycles through (web `LandingExtras`). */
internal val LANDING_PICKS = listOf(
    "Aftersun" to "Jordan",
    "Anatomy of a Fall" to "Priya",
    "The Zone of Interest" to "Sam",
    "Godzilla Minus One" to "Maya",
)

internal val LANDING_QUESTIONS = listOf(
    "Was the final walk to the car a choice, or the only option left?",
    "How does Arthur change the way you read Nora and Hae Sung?",
    "What does the film suggest we owe to the people we used to be?",
)

internal val LANDING_GENRES = listOf(
    Triple("Drama", "38%", 1f),
    Triple("Sci-fi", "21%", 0.6f),
    Triple("Comedy", "17%", 0.5f),
    Triple("Thriller", "12%", 1f / 3),
)

internal data class LandingStep(val title: String, val description: String)

internal val LANDING_STEPS = listOf(
    LandingStep("Start a club", "Pick what you’re into and give your club a name."),
    LandingStep("Send one link", "Drop the invite in your group chat. Friends tap it and they’re in."),
    LandingStep("Score, compare, repeat", "Stats, hot takes and your year-end awards build themselves as you go."),
)

/** One decimal, the way scores read everywhere else ("8.0", "7.9"). */
internal fun Double.oneDecimal(): String {
    val tenths = kotlin.math.round(this * 10).toLong()
    return "${tenths / 10}.${kotlin.math.abs(tenths % 10)}"
}
