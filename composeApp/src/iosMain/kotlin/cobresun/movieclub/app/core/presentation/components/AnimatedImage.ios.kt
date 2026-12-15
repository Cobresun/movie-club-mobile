package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import cobresun.movieclub.app.core.platform.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.koin.compose.koinInject

/**
 * Steps through the frames with Skia's codec, decoding each into one bitmap off the main
 * thread (a frame may build on the one before it) and showing a copy. Only one frame is
 * held at a time, so a grid of GIFs stays light; it stops when it leaves composition.
 */
@Composable
actual fun AnimatedImage(url: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    val client = koinInject<HttpClient>()
    var frame by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        val bytes = AnimatedImageBytes.load(client, url) ?: return@LaunchedEffect
        withContext(Dispatchers.Default) {
            try {
                val codec = Codec.makeFromData(Data.makeFromBytes(bytes))
                val bitmap = Bitmap().apply { allocPixels(codec.imageInfo) }
                val count = codec.frameCount.coerceAtLeast(1)
                // Browsers stretch near-zero frame times the same way.
                val durations = if (count > 1) codec.framesInfo.map { info -> info.duration.takeIf { it > 10 } ?: 100 } else emptyList()
                var index = 0
                while (isActive) {
                    codec.readPixels(bitmap, index, if (index == 0) -1 else index - 1)
                    val next = Image.makeFromBitmap(bitmap).toComposeImageBitmap()
                    withContext(Dispatchers.Main) { frame = next }
                    if (count == 1) break
                    delay(durations[index].toLong())
                    index = (index + 1) % count
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "Couldn't decode an animated image: ${e.message}")
            }
        }
    }
    val current = frame
    if (current != null) {
        Image(current, contentDescription, modifier, contentScale = contentScale)
    } else {
        val description = contentDescription
        Box(if (description != null) modifier.semantics { this.contentDescription = description } else modifier)
    }
}

/** Recently shown animated images' bytes, so scrolling back or reopening doesn't refetch. */
private object AnimatedImageBytes {
    private const val MAX_ENTRIES = 48
    private val cache = LinkedHashMap<String, ByteArray>()

    suspend fun load(client: HttpClient, url: String): ByteArray? {
        cache[url]?.let { return it }
        return try {
            val response = client.get(url)
            if (!response.status.isSuccess()) return null
            response.readRawBytes().also {
                if (cache.size >= MAX_ENTRIES) cache.remove(cache.keys.first())
                cache[url] = it
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(TAG, "Couldn't load an animated image: ${e.message}")
            null
        }
    }
}

private const val TAG = "AnimatedImage"
