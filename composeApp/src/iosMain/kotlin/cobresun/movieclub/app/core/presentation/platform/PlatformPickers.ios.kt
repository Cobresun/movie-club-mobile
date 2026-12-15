package cobresun.movieclub.app.core.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetAlphaInfo
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

private fun topViewController(): UIViewController? {
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberShareSheet(): (text: String, subject: String?) -> Unit = remember {
    { text, _ -> presentShareSheet(listOf(text)) }
}

/**
 * Shares the image as a named PNG file in the temporary directory, so the
 * share sheet previews it, offers "Save Image" and keeps the file name.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberImageShareSheet(): (png: ByteArray, fileName: String, title: String?) -> Unit = remember {
    { png, fileName, _ ->
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
        val written = png.toNSData().writeToURL(url, atomically = true)
        val item: Any = if (written) url else (UIImage(data = png.toNSData()) as Any)
        presentShareSheet(listOf(item))
    }
}

actual fun ImageBitmap.encodeToPng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes
        ?: error("The image could not be encoded as PNG")

actual fun ImageBitmap.encodeAvatar(quality: Int): EncodedImage {
    val image = Image.makeFromBitmap(asSkiaBitmap())
    image.encodeToData(EncodedImageFormat.WEBP, quality)?.bytes?.let { return EncodedImage(it, "image/webp") }
    val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes ?: error("The image could not be encoded")
    return EncodedImage(png, "image/png")
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned {
    NSData.create(bytes = it.addressOf(0), length = size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
private fun presentShareSheet(items: List<Any>) {
    val presenter = topViewController() ?: return
    val view = presenter.view
    val controller = UIActivityViewController(activityItems = items, applicationActivities = null)
    // iPad presents share sheets as popovers, which need an anchor.
    controller.popoverPresentationController?.sourceView = view
    view.bounds.useContents {
        controller.popoverPresentationController?.sourceRect =
            CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0)
    }
    // The share sheet doesn't dim the screen behind it, and a touch outside it both
    // closes the sheet and reaches that screen (turning a Wrapped card, say). So the
    // screen ignores touches until the sheet has closed, shared or not.
    val wasEnabled = view.userInteractionEnabled
    view.userInteractionEnabled = false
    controller.completionWithItemsHandler = { _, _, _, _ -> view.userInteractionEnabled = wasEnabled }
    presenter.presentViewController(controller, animated = true, completion = null)
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val result = ByteArray(size)
    if (size > 0) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return result
}

/** Upright and downscaled; PNG when the photo has transparency, otherwise JPEG. */
@OptIn(ExperimentalForeignApi::class)
private fun downscaled(data: NSData): PickedImage? {
    val image = UIImage(data = data)
    val (w, h) = image.size.useContents { width to height }
    if (w <= 0.0 || h <= 0.0) return null
    val hasAlpha = when (CGImageGetAlphaInfo(image.CGImage)) {
        CGImageAlphaInfo.kCGImageAlphaNone,
        CGImageAlphaInfo.kCGImageAlphaNoneSkipFirst,
        CGImageAlphaInfo.kCGImageAlphaNoneSkipLast -> false
        else -> image.CGImage != null
    }
    val scale = minOf(1.0, MAX_AVATAR_DIMENSION / maxOf(w, h))
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(w * scale, h * scale), !hasAlpha, 1.0)
    image.drawInRect(CGRectMake(0.0, 0.0, w * scale, h * scale))
    val resized = UIGraphicsGetImageFromCurrentImageContext() ?: image
    UIGraphicsEndImageContext()
    return if (hasAlpha) {
        UIImagePNGRepresentation(resized)?.toByteArray()?.let { PickedImage(it, "image/png") }
    } else {
        UIImageJPEGRepresentation(resized, 0.85)?.toByteArray()?.let { PickedImage(it, "image/jpeg") }
    }
}

private class PickerDelegate(
    private val onPicked: (PickedImage?) -> Unit
) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult
        if (result == null) {
            onPicked(null)
            return
        }
        result.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val image = data?.let { downscaled(it) }
            dispatch_async(dispatch_get_main_queue()) {
                onPicked(image)
            }
        }
    }
}

@Composable
actual fun rememberImagePicker(onPicked: (PickedImage?) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    // Held for the composable's lifetime: the picker keeps only a weak delegate reference.
    val delegate = remember { PickerDelegate { callback.value(it) } }
    return remember {
        {
            val config = PHPickerConfiguration().apply {
                filter = PHPickerFilter.imagesFilter
                selectionLimit = 1
            }
            val picker = PHPickerViewController(configuration = config)
            picker.delegate = delegate
            topViewController()?.presentViewController(picker, animated = true, completion = null)
        }
    }
}
