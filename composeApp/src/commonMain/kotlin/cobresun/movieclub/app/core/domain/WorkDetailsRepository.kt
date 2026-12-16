package cobresun.movieclub.app.core.domain

/**
 * Full metadata for one of a club's works, fetched on demand when its details
 * sheet opens: list payloads carry only a summary (no full cast).
 */
@MustUseReturnValues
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

    /**
     * The subscription services every work on the club's lists (reviews included) streams
     * on in [region] (ISO 3166-1 alpha-2), keyed by external id, for the streaming filter
     * (web #686). Works streaming nowhere there are left out. Shared for a minute unless [refresh].
     */
    suspend fun getStreamingServices(
        clubSlug: String,
        region: String,
        refresh: Boolean = false,
    ): Result<Map<String, List<String>>, DataError.Remote> = Result.Success(emptyMap())
}
