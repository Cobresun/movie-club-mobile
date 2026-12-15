package cobresun.movieclub.app.core.domain

/**
 * Full metadata for one of a club's works, fetched on demand when its details
 * sheet opens: list payloads carry only a summary (no full cast).
 */
interface WorkDetailsRepository {
    /** Full metadata including cast, or null when the work has no external data. */
    suspend fun getWorkDetails(clubSlug: String, workId: String): Result<WorkDetails?, DataError.Remote>

    /**
     * Billed-order cast names of every work on the club's lists and reviews, keyed by
     * external id. Bulk payloads leave them out (web #663), so the cast filter loads this
     * beside them, never ahead of first paint. Shared for a minute unless [refresh].
     */
    suspend fun getCastNames(clubSlug: String, refresh: Boolean = false): Result<Map<String, List<String>>, DataError.Remote> =
        Result.Success(emptyMap())
}
