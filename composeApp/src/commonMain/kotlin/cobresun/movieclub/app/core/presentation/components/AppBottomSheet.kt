package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Handle on a shown [AppBottomSheet], so its owner can animate it away before acting. */
@Stable
interface AppSheetState {
    /** False once the sheet has been hidden, by [hide] or by the user. */
    val isVisible: Boolean

    /** Animates the sheet away; returns once it is gone. */
    suspend fun hide()
}

/** State for [AppBottomSheet]; [confirmHide] returning false blocks swipe and tap-outside dismissal. */
@Composable
expect fun rememberAppSheetState(confirmHide: () -> Boolean = { true }): AppSheetState

/**
 * The app's one bottom sheet, the native counterpart of the web's `VBottomSheet`:
 * sized to its content, at most nearly the window tall, and lifted above the keyboard
 * and navigation bar. Android draws a Material sheet; iOS presents a real UIKit sheet
 * (`UISheetPresentationController`) hosting the content, for the system's grabber,
 * motion, dimming and swipe-to-dismiss.
 */
@Composable
expect fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: AppSheetState = rememberAppSheetState(),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    sheetGesturesEnabled: Boolean = true,
    /** Like web's `transparentHandle`: the grabber floats over content (e.g. a hero image) that reaches the top edge. */
    transparentHandle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
)

/**
 * Where a tap landed while the sheet was still sliding in, in the sheet's own coordinates
 * (iOS only). UIKit hands such taps to the dimming view behind the sheet, so nothing in
 * the sheet sees them; [focusOnEarlyTap] lets a text field take one once the sheet settles.
 */
val LocalSheetEarlyTap = compositionLocalOf<DpOffset?> { null }

/**
 * Focuses this text field when the first tap on it came while its sheet was still sliding
 * in (see [LocalSheetEarlyTap]), so that tap isn't lost. Does nothing elsewhere.
 */
fun Modifier.focusOnEarlyTap(focusRequester: FocusRequester): Modifier = composed {
    val tap = LocalSheetEarlyTap.current
    val density = LocalDensity.current
    // Each early tap is looked at once, as soon as this field's place in the sheet is known.
    var handled by remember { mutableStateOf<DpOffset?>(null) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val pending = tap != null && tap != handled
    LaunchedEffect(tap, bounds) {
        val at = tap?.takeIf { it != handled } ?: return@LaunchedEffect
        val area = bounds ?: return@LaunchedEffect
        handled = at
        if (area.contains(with(density) { Offset(at.x.toPx(), at.y.toPx()) })) focusRequester.requestFocus()
    }
    if (pending) onGloballyPositioned { bounds = it.boundsInRoot() } else this
}

/**
 * How long to let a dropdown menu inside a sheet fade out before closing the sheet. On iOS the
 * menu is drawn in its own window layer, which stops animating once the sheet slides away, so
 * closing both at once left the menu hanging over the screen behind for a moment.
 */
const val MENU_EXIT_MILLIS = 120L
