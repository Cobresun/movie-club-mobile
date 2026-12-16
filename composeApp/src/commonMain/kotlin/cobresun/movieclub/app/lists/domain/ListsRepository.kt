package cobresun.movieclub.app.lists.domain

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.NewWork

/** A user-managed list of works in a club (e.g. "Watch List"). The reviews system list is excluded. */
data class WorkList(
    val id: String,
    val title: String,
    val itemCount: Int,
)

/** A work on one of the club's user lists, tagged with that list. */
data class ListedWork(
    val work: Work,
    val listId: String,
    val listTitle: String,
)

/**
 * The club-wide Up Next pick: its id, and the work as it sits on the topmost user list
 * it is on ([work] is null when it's on none, e.g. it has been reviewed since).
 */
data class UpNext(
    val workId: String?,
    val work: ListedWork? = null,
)

/**
 * Club lists, their items and the club-wide "Up Next" pointer.
 * All operations address the club by slug.
 */
@MustUseReturnValues
interface ListsRepository {
    /** All user lists in the club's display order. */
    suspend fun getLists(clubSlug: String): Result<List<WorkList>, DataError.Remote>

    /** Items on one list in the list's saved order. */
    suspend fun getItems(clubSlug: String, listId: String): Result<List<Work>, DataError.Remote>

    /**
     * Lists and list items last kept on this device, without a request (null when none):
     * paint them, then call [getLists] / [getItems], which return the same answers offline.
     */
    suspend fun savedLists(clubSlug: String): List<WorkList>? = null
    suspend fun savedItems(clubSlug: String, listId: String): List<Work>? = null

    /** Creates, renames, deletes or reorders lists. */
    suspend fun createList(clubSlug: String, title: String): Result<WorkList, DataError.Remote>
    suspend fun renameList(clubSlug: String, listId: String, title: String): Result<Unit, DataError.Remote>
    suspend fun deleteList(clubSlug: String, listId: String): Result<Unit, DataError.Remote>
    suspend fun reorderLists(clubSlug: String, listIds: List<String>): Result<Unit, DataError.Remote>

    /**
     * Items across every user list (reviews excluded), in list display order then item order.
     * Like [getUpNext], tabs asking within a minute share one answer unless [refresh];
     * writes here renew it.
     */
    suspend fun getAllItems(clubSlug: String, refresh: Boolean = false): Result<List<ListedWork>, DataError.Remote>

    /** Adds a work to a list. Fails if it's already on that list. */
    suspend fun addItem(clubSlug: String, listId: String, work: NewWork): Result<Unit, DataError.Remote>
    suspend fun removeItem(clubSlug: String, listId: String, workId: String): Result<Unit, DataError.Remote>
    suspend fun reorderItems(clubSlug: String, listId: String, workIds: List<String>): Result<Unit, DataError.Remote>

    /**
     * Moves a work between lists. [destinationListId] may be [getReviewsListId]'s
     * id, which is how a watched work becomes a review.
     */
    suspend fun moveItem(
        clubSlug: String,
        listId: String,
        workId: String,
        destinationListId: String,
    ): Result<Unit, DataError.Remote>

    /**
     * Sets who added [workId] on [listId] to member [userId], or clears it when null
     * (web #597, #630). [listId] may be the reviews list's id.
     */
    suspend fun setAddedBy(
        clubSlug: String,
        listId: String,
        workId: String,
        userId: String?,
    ): Result<Unit, DataError.Remote>

    /** Id of the hidden reviews system list. */
    suspend fun getReviewsListId(clubSlug: String): Result<String, DataError.Remote>

    /** The club-wide "Up Next" pick ([UpNext.workId] null when unset). Pass null to [setUpNext] to clear it. */
    suspend fun getUpNext(clubSlug: String, refresh: Boolean = false): Result<UpNext, DataError.Remote>
    suspend fun setUpNext(clubSlug: String, workId: String?): Result<Unit, DataError.Remote>
}
