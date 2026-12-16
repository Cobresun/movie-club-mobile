package cobresun.movieclub.app.club.presentation

/** A work on one of the club's lists; three strings, so named rather than a [Triple]. */
data class ListedWork(val externalId: String, val listId: String, val listTitle: String)

/**
 * Where a search result already lives in the club, keyed by external id, e.g.
 * "Reviewed" or "In Spooky Season". Works can be on several lists, so this is
 * informational: the destination itself is excluded (it's shown as "added").
 *
 * @param reviewedIds external ids on the reviews list (omit when adding a review)
 * @param listed every list item in the club
 * @param destinationListId the list being added to, if any
 */
fun workStatusLabels(
    reviewedIds: Set<String>,
    listed: List<ListedWork>,
    destinationListId: String?,
): Map<String, String> {
    val lists = listed
        .filter { it.listId != destinationListId }
        .groupBy({ it.externalId }, { it.listTitle })
    return (reviewedIds + lists.keys).associateWith { id ->
        when {
            id in reviewedIds -> "Reviewed"
            else -> "In " + lists.getValue(id).distinct().joinToString(", ")
        }
    }
}
