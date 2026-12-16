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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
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
import kotlin.math.roundToInt

/**
 * Steps through the frames with Skia's codec, decoding each into one bitmap off the main
 * thread (a frame may build on the one before it) and showing a copy. Only one frame is
 * held at a time, so a grid of GIFs stays light; it stops when it leaves composition.
 * Frames land in a painter that only redraws, so a grid of GIFs never recomposes per
 * frame and typing beside it stays responsive.
 */
@Composable
actual fun AnimatedImage(url: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    val client = koinInject<HttpClient>()
    var painter by remember(url) { mutableStateOf<FramePainter?>(null) }
    LaunchedEffect(url) {
        val bytes = AnimatedImageBytes.load(client, url) ?: return@LaunchedEffect
        withContext(Dispatchers.Default) {
            try {
                val codec = Codec.makeFromData(Data.makeFromBytes(bytes))
                val bitmap = Bitmap().apply { allocPixels(codec.imageInfo) }
                val target = FramePainter(IntSize(codec.width, codec.height))
                val count = codec.frameCount.coerceAtLeast(1)
                // Browsers stretch near-zero frame times the same way.
                val durations = if (count > 1) codec.framesInfo.map { info -> info.duration.takeIf { it > 10 } ?: 100 } else emptyList()
                var index = 0
                while (isActive) {
                    codec.readPixels(bitmap, index, if (index == 0) -1 else index - 1)
                    val next = Image.makeFromBitmap(bitmap).toComposeImageBitmap()
                    withContext(Dispatchers.Main) {
                        target.frame = next
                        if (painter !== target) painter = target
                    }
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
    val current = painter
    if (current != null) {
        // Image sizes a painter to its pixel size, so a fixed-height GIF (a comment's) came out
        // narrow and letterboxed. Size it to the frame's shape instead, as Coil does on Android;
        // a modifier that already fixes both sides (the picker's tiles) is unaffected.
        val frame = current.intrinsicSize
        val sized = if (frame.width > 0f && frame.height > 0f) modifier.aspectRatio(frame.width / frame.height) else modifier
        Image(current, contentDescription, sized, contentScale = contentScale)
    } else {
        val description = contentDescription
        Box(if (description != null) modifier.semantics { this.contentDescription = description } else modifier)
    }
}

/** Draws the latest frame; a new frame invalidates only drawing, never layout or composition. */
private class FramePainter(private val imageSize: IntSize) : Painter() {
    var frame by mutableStateOf<ImageBitmap?>(null)

    override val intrinsicSize: Size = imageSize.toSize()

    override fun DrawScope.onDraw() {
        val image = frame ?: return
        drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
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
