package cobresun.movieclub.app.awards.domain

/**
 * The phases of a club's awards season. Wire values match the web's
 * `AwardsStep` enum (0–4).
 */
enum class AwardsStep(val value: Int) {
    CATEGORIES(0),
    NOMINATIONS(1),
    RANKINGS(2),
    PRESENTATION(3),
    COMPLETED(4);

    /**
     * The step members can manually advance to, or null. Presentation only
     * finishes by revealing every category (see [AwardsSeason.allRevealed]).
     */
    val manualNext: AwardsStep?
        get() = when (this) {
            CATEGORIES -> NOMINATIONS
            NOMINATIONS -> RANKINGS
            RANKINGS -> PRESENTATION
            PRESENTATION, COMPLETED -> null
        }

    /**
     * The step the club can reopen from here, or null (web `canStepBack`).
     * Every step before the ceremony can be reopened without losing anyone's
     * work; the ceremony reveals the winners, so it can't.
     */
    val previous: AwardsStep?
        get() = when (this) {
            NOMINATIONS -> CATEGORIES
            RANKINGS -> NOMINATIONS
            CATEGORIES, PRESENTATION, COMPLETED -> null
        }

    /** The step [offset] places from this one, or null past either end (web `stepFrom`). */
    fun offset(offset: Int): AwardsStep? = entries.firstOrNull { it.value == value + offset }

    companion object {
        fun from(value: Int): AwardsStep = entries.firstOrNull { it.value == value } ?: CATEGORIES

        /** Steps shown in the progress indicator (Completed is the ceremony finished). */
        val visible = listOf(CATEGORIES, NOMINATIONS, RANKINGS, PRESENTATION)
    }
}

/** One year's awards. Categories are in display order. */
data class AwardsSeason(
    val year: Int,
    val step: AwardsStep,
    val categories: List<AwardCategory>,
)

data class AwardCategory(
    val title: String,
    val nominations: List<Nomination>,
)

/** A movie nominated in a category. [ranking] maps voter user id to rank (1 = best). */
data class Nomination(
    val movieId: Int,
    val title: String,
    val posterUrl: String?,
    val releaseYear: Int?,
    val nominatedBy: List<String>,
    val ranking: Map<String, Int>,
)

/** A reviewed movie that can be nominated. */
data class NominationCandidate(
    val movieId: Int,
    val title: String,
    val posterUrl: String?,
    val releaseYear: Int?,
)
