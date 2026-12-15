package cobresun.movieclub.app.reviews.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET api.giphy.com/v1/gifs/{trending,search}`: only what the picker reads. */
@Serializable
data class GiphyResponseDto(val data: List<GiphyGifDto> = emptyList())

@Serializable
data class GiphyGifDto(
    val id: String = "",
    val title: String = "",
    val images: GiphyImagesDto? = null,
)

@Serializable
data class GiphyImagesDto(@SerialName("fixed_width") val fixedWidth: GiphyRenditionDto? = null)

/** GIPHY sends dimensions as numeric strings ("200"). */
@Serializable
data class GiphyRenditionDto(val width: String? = null, val height: String? = null)
