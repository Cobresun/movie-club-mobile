package cobresun.movieclub.app.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIContentSizeCategoryAccessibilityExtraExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityMedium
import platform.UIKit.UIContentSizeCategoryDidChangeNotification
import platform.UIKit.UIContentSizeCategoryExtraExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraSmall
import platform.UIKit.UIContentSizeCategoryLarge
import platform.UIKit.UIContentSizeCategoryMedium
import platform.UIKit.UIContentSizeCategorySmall

/**
 * Applies a Dynamic Type change (Settings → Text Size, Control Center) at once. Compose reads
 * the text size only when its view controller starts, so without this a change showed up only
 * after relaunching. Until the size changes, Compose's own font scale is kept untouched.
 */
@Composable
fun FollowDynamicType(content: @Composable () -> Unit) {
    var changedScale by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val observer = center.addObserverForName(UIContentSizeCategoryDidChangeNotification, null, NSOperationQueue.mainQueue) { _ ->
            changedScale = fontScaleFor(UIApplication.sharedApplication.preferredContentSizeCategory)
        }
        onDispose { center.removeObserver(observer) }
    }
    val density = LocalDensity.current
    // Always provided (rather than only after a change) so the content's place in the
    // composition, and with it all remembered state, stays the same.
    CompositionLocalProvider(LocalDensity provides Density(density.density, changedScale ?: density.fontScale)) {
        content()
    }
}

/** Compose Multiplatform's own Dynamic Type mapping, so a live change matches a relaunch. */
private fun fontScaleFor(category: String?): Float? = when (category) {
    UIContentSizeCategoryExtraSmall -> 0.8f
    UIContentSizeCategorySmall -> 0.85f
    UIContentSizeCategoryMedium -> 0.9f
    UIContentSizeCategoryLarge -> 1f
    UIContentSizeCategoryExtraLarge -> 1.1f
    UIContentSizeCategoryExtraExtraLarge -> 1.2f
    UIContentSizeCategoryExtraExtraExtraLarge -> 1.3f
    UIContentSizeCategoryAccessibilityMedium -> 1.4f
    UIContentSizeCategoryAccessibilityLarge -> 1.5f
    UIContentSizeCategoryAccessibilityExtraLarge -> 1.6f
    UIContentSizeCategoryAccessibilityExtraExtraLarge -> 1.7f
    UIContentSizeCategoryAccessibilityExtraExtraExtraLarge -> 1.8f
    else -> null
}
