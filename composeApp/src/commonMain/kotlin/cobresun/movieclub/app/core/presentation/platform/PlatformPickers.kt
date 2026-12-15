package cobresun.movieclub.app.core.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** Returns a launcher that opens the native share sheet with the given text. */
@Composable
expect fun rememberShareSheet(): (text: String, subject: String?) -> Unit

/**
 * Returns a launcher that opens the native share sheet with a PNG image, offered
 * to other apps as a file called `fileName` (e.g. to save or post it).
 */
@Composable
expect fun rememberImageShareSheet(): (png: ByteArray, fileName: String, title: String?) -> Unit

/** Encodes a rendered image (e.g. a captured graphics layer) as PNG bytes. */
expect fun ImageBitmap.encodeToPng(): ByteArray

/** Encoded image bytes and their MIME type. */
class EncodedImage(val bytes: ByteArray, val mimeType: String)

/**
 * Encodes a cropped avatar like web `exportCrop`: WebP at [quality] (0–100), which
 * keeps a transparent background transparent, or PNG where WebP can't be encoded.
 */
expect fun ImageBitmap.encodeAvatar(quality: Int): EncodedImage

/**
 * A picked image, upright and downscaled to [MAX_AVATAR_DIMENSION]: PNG when it
 * has transparency, so the crop step still sees it, otherwise JPEG.
 */
class PickedImage(val bytes: ByteArray, val mimeType: String)

/**
 * Returns a launcher that opens the system photo picker. [onPicked] receives
 * null when the user cancels or the image can't be read.
 */
@Composable
expect fun rememberImagePicker(onPicked: (PickedImage?) -> Unit): () -> Unit

/**
 * Longest side a picked photo is scaled to (web `WORKING_MAX_SIDE`): cheap to
 * redraw while cropping, still full resolution for the avatar at maximum zoom.
 */
internal const val MAX_AVATAR_DIMENSION = 2048.0
