package cobresun.movieclub.app.core.presentation

import android.os.Build
import coil3.ComponentRegistry
import coil3.PlatformContext
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import okio.Path
import okio.Path.Companion.toOkioPath

actual fun imageDiskCacheDirectory(context: PlatformContext): Path =
    context.cacheDir.resolve("image_cache").toOkioPath()

// ImageDecoder animates GIF and WebP from API 28; before that only GIFs animate.
actual fun ComponentRegistry.Builder.addPlatformDecoders() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
}
