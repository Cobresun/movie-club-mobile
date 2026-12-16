package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import cobresun.movieclub.app.core.presentation.toUIColor
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UISwitch
import platform.darwin.NSObject
import platform.objc.sel_registerName

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
@Composable
actual fun PlatformSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier, enabled: Boolean) {
    val currentOnCheckedChange = rememberUpdatedState(onCheckedChange)
    val target = remember { SwitchTarget { currentOnCheckedChange.value(it) } }
    val onTint = MaterialTheme.colorScheme.primary
    val onTintColor = remember(onTint) { onTint.toUIColor() }
    // The switch's own size, which differs between iOS versions (larger with Liquid Glass).
    val size = remember { UISwitch().sizeThatFits(CGSizeMake(0.0, 0.0)).useContents { DpSize(width.dp, height.dp) } }
    UIKitView(
        factory = {
            UISwitch().apply { addTarget(target, sel_registerName("valueChanged:"), UIControlEventValueChanged) }
        },
        // Touch UIKit only on real changes; a flip from the row (or the model) slides the thumb across.
        update = { switch ->
            if (switch.on != checked) switch.setOn(checked, animated = true)
            if (switch.enabled != enabled) switch.enabled = enabled
            if (switch.onTintColor != onTintColor) switch.onTintColor = onTintColor
        },
        modifier = modifier.size(size),
        // Above the Compose canvas, so the row's own background shows around the rounded track
        // (beneath it, the canvas leaves a hole that shows black at the corners).
        properties = UIKitInteropProperties(isNativeAccessibilityEnabled = true, placedAsOverlay = true),
    )
}

/** UIKit's target-action receiver: a flip of the switch itself. */
private class SwitchTarget(private val onChange: (Boolean) -> Unit) : NSObject() {
    @OptIn(BetaInteropApi::class)
    @ObjCAction
    fun valueChanged(sender: UISwitch) = onChange(sender.on)
}
