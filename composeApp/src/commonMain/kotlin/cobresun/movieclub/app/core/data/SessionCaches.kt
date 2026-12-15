package cobresun.movieclub.app.core.data

import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.core.domain.Club
import cobresun.movieclub.app.lists.domain.ListedWork
import cobresun.movieclub.app.lists.domain.UpNext
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.Review
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The signed-in session's shared copies of club reads (one [KeyedCache] each), so the
 * tabs of a club opening together send each request once. Repository implementations
 * read through these and invalidate them after their writes; keys are club slugs.
 * Cleared on sign-in and sign-out.
 *
 * Beneath them, [offline] keeps the last good answer of each read on disk (see
 * [OfflineKeys]): fetches go through [readThrough], so offline reads get the stored answer.
 */
class SessionCaches(val offline: OfflineStore) {
    // Rarely changed by anyone else: kept a few minutes.
    val clubs = KeyedCache<Unit, List<Club>>(5.minutes)
    val me = KeyedCache<Unit, Member>(5.minutes)
    val members = KeyedCache<String, List<Member>>(5.minutes)
    val features = KeyedCache<String, ClubFeatures>(5.minutes)

    // Other members change these all the time: a tab shown a minute later asks again.
    val reviews = KeyedCache<String, List<Review>>(60.seconds)
    val upNext = KeyedCache<String, UpNext>(60.seconds)
    val allItems = KeyedCache<String, List<ListedWork>>(60.seconds)
    /** Cast names by external id for every work on the club's lists (`list/cast-names`). */
    val castNames = KeyedCache<String, Map<String, List<String>>>(60.seconds)
    /**
     * Subscription services by external id for every work on the club's lists, in the
     * viewer's country (`list/streaming-services`), keyed by slug: the region is the device's.
     */
    val streamingServices = KeyedCache<String, Map<String, List<String>>>(60.seconds)

    /** Id of a club's hidden reviews list; it never changes. */
    val reviewsListId = KeyedCache<String, String>(Duration.INFINITE)

    /** Everything one club's lists or reviews feed: after a write that may touch any of it. */
    suspend fun invalidateClubWorks(slug: String) {
        reviews.invalidate(slug)
        upNext.invalidate(slug)
        allItems.invalidate(slug)
        castNames.invalidate(slug)
        streamingServices.invalidate(slug)
    }

    /**
     * The network is back: answers served from disk (or fetched before going offline) are
     * stale. Observers keep them until the next read replaces them.
     */
    suspend fun invalidateAll() {
        clubs.invalidateAll()
        me.invalidateAll()
        members.invalidateAll()
        features.invalidateAll()
        reviews.invalidateAll()
        upNext.invalidateAll()
        allItems.invalidateAll()
        castNames.invalidateAll()
        streamingServices.invalidateAll()
    }

    /** The club is gone or renamed for this user: forget everything kept under [slug]. */
    suspend fun forgetClub(slug: String) {
        offline.removePrefix(OfflineKeys.club(slug))
        clubs.invalidate(Unit)
        members.invalidate(slug)
        features.invalidate(slug)
        invalidateClubWorks(slug)
    }

    suspend fun clear() {
        offline.clear()
        clubs.clear()
        me.clear()
        members.clear()
        features.clear()
        reviews.clear()
        upNext.clear()
        allItems.clear()
        castNames.clear()
        streamingServices.clear()
        reviewsListId.clear()
    }
}

/** [OfflineStore] keys: per club under `club/<slug>/`, so [SessionCaches.forgetClub] drops them together. */
object OfflineKeys {
    const val ME = "me"
    const val CLUBS = "clubs"
    const val MY_SCORES = "my-scores"
    fun club(slug: String) = "club/$slug/"
    fun members(slug: String) = club(slug) + "members"
    fun features(slug: String) = club(slug) + "features"
    fun reviews(slug: String) = club(slug) + "reviews"
    fun upNext(slug: String) = club(slug) + "up-next"
    fun lists(slug: String) = club(slug) + "lists"
    fun listItems(slug: String, listId: String) = club(slug) + "list/" + listId
    fun allItems(slug: String) = club(slug) + "all-items"
    fun cast(slug: String) = club(slug) + "cast"
    fun castNames(slug: String) = club(slug) + "cast-names"
    fun streamingServices(slug: String, region: String) = club(slug) + "streaming-services/" + region
    fun workDetails(slug: String, workId: String) = club(slug) + "work/" + workId + "/details"
    fun comments(slug: String, workId: String) = club(slug) + "work/" + workId + "/comments"
}

/** The value this session last stored for [key], else the one kept on disk (null if neither). */
suspend fun <K, V> KeyedCache<K, V>.saved(key: K, fromDisk: suspend () -> V?): V? =
    latest(key).value ?: fromDisk()
