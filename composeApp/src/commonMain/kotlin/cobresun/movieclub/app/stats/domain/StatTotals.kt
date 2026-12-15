package cobresun.movieclub.app.stats.domain

import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.reviews.domain.Review

/*
 * The totals at the top of the statistics page (web `StatsWidget` and
 * `statTotals.ts`): how much the club got through in a year, beside the
 * all-time figures, so both stay in view.
 */

/** A total shown beside the work count, for media that have one to add up. */
enum class SecondaryTotal(
    /** Hide the tile when the sum is zero, i.e. no work carried the figure. */
    val hideWhenZero: Boolean,
) {
    /** Minutes of runtime. */
    WATCH_TIME(hideWhenZero = false),
    PAGES_READ(hideWhenZero = true);

    fun of(summary: StatsSummary): Int = when (this) {
        WATCH_TIME -> summary.runtimeMinutes
        PAGES_READ -> summary.pageCount
    }
}

/**
 * The secondary total per club type. A club type without a figure to add
 * up (TV clubs) maps to null, and shows the count alone.
 */
val ClubType.secondaryTotal: SecondaryTotal?
    get() = when (this) {
        ClubType.MOVIE -> SecondaryTotal.WATCH_TIME
        ClubType.BOOK -> SecondaryTotal.PAGES_READ
        // Episodes have no total worth adding up beside their count (web #542).
        ClubType.TV -> null
    }

/** The year before, for "3 more than 2025 (12)". */
data class PreviousYear(val year: Int, val count: Int)

/** One row of totals: a year's, or all time's when [year] is null. */
data class TotalsRow(
    val year: Int?,
    val summary: StatsSummary,
    /** How many of these works the viewer scored; null when they never scored anything here. */
    val yourCount: Int?,
    /** The year before, when the club reviewed anything in it. Only for a year's row. */
    val previous: PreviousYear?,
)

data class StatTotals(
    /** Every year the club reviewed something in, newest first. */
    val years: List<Int>,
    val allTime: TotalsRow,
    val byYear: Map<Int, TotalsRow>,
)

fun computeStatTotals(reviews: List<Review>, currentUserId: String?): StatTotals {
    val byYear = reviews.groupBy(::reviewYear)
    val years = byYear.keys.filterNotNull().sortedDescending()
    // A viewer who never scored anything here isn't a member taking part.
    val showYourCount = currentUserId != null && reviews.any { it.scores.containsKey(currentUserId) }
    fun row(year: Int?, works: List<Review>) = TotalsRow(
        year = year,
        summary = computeSummary(works),
        yourCount = if (showYourCount) works.count { it.scores.containsKey(currentUserId) } else null,
        previous = year?.let { y ->
            byYear[y - 1]?.size?.takeIf { it > 0 }?.let { PreviousYear(y - 1, it) }
        },
    )
    return StatTotals(
        years = years,
        allTime = row(null, reviews),
        byYear = years.associateWith { row(it, byYear[it].orEmpty()) },
    )
}

/** "Same as 2025 (12)" / "3 more than 2025 (12)" / "2 fewer than 2025 (12)". */
fun TotalsRow.comparisonText(): String? {
    val prev = previous ?: return null
    val diff = summary.workCount - prev.count
    return when {
        diff == 0 -> "Same as ${prev.year} (${prev.count})"
        diff > 0 -> "$diff more than ${prev.year} (${prev.count})"
        else -> "${-diff} fewer than ${prev.year} (${prev.count})"
    }
}
