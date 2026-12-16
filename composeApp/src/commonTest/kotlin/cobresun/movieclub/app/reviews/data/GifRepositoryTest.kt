package cobresun.movieclub.app.reviews.data

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.reviews.data.dto.GiphyGifDto
import cobresun.movieclub.app.reviews.data.dto.GiphyImagesDto
import cobresun.movieclub.app.reviews.data.dto.GiphyRenditionDto
import cobresun.movieclub.app.reviews.data.dto.GiphyResponseDto
import cobresun.movieclub.app.reviews.data.network.GiphyDataSource
import cobresun.movieclub.app.reviews.data.repository.GifRepositoryImpl
import cobresun.movieclub.app.reviews.domain.Gif
import cobresun.movieclub.app.reviews.domain.Giphy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GifRepositoryTest {
    private fun gif(id: String, width: String? = "200", height: String? = "113") =
        GiphyGifDto(id, "t-$id", GiphyImagesDto(GiphyRenditionDto(width, height)))

    private class FakeSource(val response: GiphyResponseDto) : GiphyDataSource {
        val queries = mutableListOf<String>()
        override val hasKey = true
        override suspend fun search(query: String): Result<GiphyResponseDto, DataError.Remote> {
            queries += query
            return Result.Success(response)
        }
    }

    @Test
    fun dropsResultsTheCommentEndpointWouldRefuse() = runTest {
        val source = FakeSource(
            GiphyResponseDto(
                listOf(gif("abc123"), gif("bad/id"), gif("x".repeat(65)), gif("nosize", width = null), gif("zero", height = "0")),
            ),
        )
        val result = GifRepositoryImpl(source).search("cats")
        assertEquals(Result.Success(listOf(Gif("abc123", "t-abc123", 200, 113))), result)
    }

    @Test
    fun reusesAnAnswerForTheSameSearch() = runTest {
        val source = FakeSource(GiphyResponseDto(listOf(gif("a"))))
        val repo = GifRepositoryImpl(source)
        val _ = repo.search(" cats ")
        val _ = repo.search("cats")
        val _ = repo.search("")
        assertEquals(listOf("cats", ""), source.queries)
    }

    @Test
    fun buildsGiphyAddressesFromIdsOnly() {
        assertTrue(Giphy.isValidId("3o7btPCcdNniyf0ArS"))
        assertFalse(Giphy.isValidId("../evil"))
        assertFalse(Giphy.isValidId(null))
        assertEquals("https://media.giphy.com/media/abc/200.webp", Giphy.imageUrl("abc", Giphy.Rendition.FIXED_HEIGHT))
        assertEquals("https://media.giphy.com/media/abc/200w.webp", Gif("abc", "", 1, 1).previewUrl)
    }
}
