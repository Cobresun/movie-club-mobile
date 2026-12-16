package cobresun.movieclub.app.core.presentation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/**
 * Keeps this whole element, plus [margin] above and below, in view while something in it
 * has focus: when something inside asks to be scrolled into view (a text field's cursor),
 * and again each time the keyboard settles at a new height. Put it on an outlined text
 * field so its bottom border and supporting text clear the keyboard, not just the line
 * with the cursor.
 */
@Composable
fun Modifier.bringWholeIntoView(margin: Dp = 16.dp): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    if (focused) {
        LaunchedEffect(requester) {
            snapshotFlow { ime.getBottom(density) }.collectLatest {
                delay(KEYBOARD_SETTLE_MILLIS) // the keyboard reports its height every frame as it slides
                val marginPx = with(density) { margin.toPx() }
                requester.bringIntoView(Rect(0f, -marginPx, size.width.toFloat(), size.height + marginPx))
            }
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onSizeChanged { size = it }
        .onFocusChanged { focused = it.hasFocus }
        .then(BringWholeIntoViewElement(margin))
}

private const val KEYBOARD_SETTLE_MILLIS = 60L

private data class BringWholeIntoViewElement(val margin: Dp) : ModifierNodeElement<BringWholeIntoViewNode>() {
    override fun create() = BringWholeIntoViewNode(margin)
    override fun update(node: BringWholeIntoViewNode) {
        node.margin = margin
    }
}

private class BringWholeIntoViewNode(var margin: Dp) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val marginPx = requireDensity().run { margin.toPx() }
        val own = requireLayoutCoordinates()
        // Forwarded to the nearest scrollable ancestor (this node's own parent).
        bringIntoView {
            if (!own.isAttached) return@bringIntoView null
            val whole = Rect(Offset.Zero, own.size.toSize())
            whole.copy(top = whole.top - marginPx, bottom = whole.bottom + marginPx)
        }
    }
}
