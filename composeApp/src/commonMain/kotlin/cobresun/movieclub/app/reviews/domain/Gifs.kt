package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result

/** A GIF from GIPHY, with the size of the 200px-wide rendition the picker lays out. */
data class Gif(val id: String, val title: String, val width: Int, val height: Int) {
    /** The picker's rendition: 200px wide, its own height. */
    val previewUrl: String get() = Giphy.imageUrl(id, Giphy.Rendition.FIXED_WIDTH)
}

/**
 * A comment stores a GIPHY id, never a URL, and the app builds the address from it, so a
 * comment can only ever show an image GIPHY serves (web `lib/giphy.ts`, #692).
 */
object Giphy {
    private val ID = Regex("^[A-Za-z0-9]{1,64}$")

    enum class Rendition(val path: String) {
        /** 200px tall, shown in a comment. */
        FIXED_HEIGHT("200"),

        /** 200px wide, laid out in the picker's columns. */
        FIXED_WIDTH("200w"),
    }

    fun isValidId(id: String?): Boolean = id != null && ID.matches(id)

    fun imageUrl(id: String, rendition: Rendition): String = "https://media.giphy.com/media/$id/${rendition.path}.webp"
}

/** GIPHY search, called from the app with its own key (web `useGiphy`). */
@MustUseReturnValues
interface GifRepository {
    /** False when the build has no GIPHY key: the comment box then offers no GIFs. */
    val isAvailable: Boolean

    /** Trending GIFs for a blank [query], its search results otherwise. */
    suspend fun search(query: String): Result<List<Gif>, DataError.Remote>
}
