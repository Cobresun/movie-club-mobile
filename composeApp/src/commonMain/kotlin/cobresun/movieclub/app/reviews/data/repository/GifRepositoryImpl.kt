package cobresun.movieclub.app.reviews.data.repository

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.map
import cobresun.movieclub.app.core.domain.onSuccess
import cobresun.movieclub.app.reviews.data.dto.GiphyGifDto
import cobresun.movieclub.app.reviews.data.network.GiphyDataSource
import cobresun.movieclub.app.reviews.domain.Gif
import cobresun.movieclub.app.reviews.domain.GifRepository
import cobresun.movieclub.app.reviews.domain.Giphy
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * GIPHY rate-limits each key per hour, so an answer is reused for an hour: the same
 * search typed twice in a session costs one call (web `staleTime`).
 */
class GifRepositoryImpl(
    private val dataSource: GiphyDataSource,
    private val clock: Clock = Clock.System,
) : GifRepository {
    private val cache = mutableMapOf<String, Pair<Instant, List<Gif>>>()

    override val isAvailable: Boolean get() = dataSource.hasKey

    override suspend fun search(query: String): Result<List<Gif>, DataError.Remote> {
        val key = query.trim()
        cache[key]?.let { (at, gifs) -> if (clock.now() - at < 1.hours) return Result.Success(gifs) }
        return dataSource.search(key)
            .map { response -> response.data.mapNotNull { it.toGif() } }
            .onSuccess { gifs ->
                if (cache.size > MAX_CACHED_SEARCHES) cache.clear()
                cache[key] = clock.now() to gifs
            }
    }

    private companion object {
        const val MAX_CACHED_SEARCHES = 50
    }
}

/** A result whose id the comment endpoint would refuse, or with no usable size, is dropped. */
internal fun GiphyGifDto.toGif(): Gif? {
    if (!Giphy.isValidId(id)) return null
    val rendition = images?.fixedWidth ?: return null
    val width = rendition.width?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    val height = rendition.height?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    return Gif(id, title, width, height)
}
