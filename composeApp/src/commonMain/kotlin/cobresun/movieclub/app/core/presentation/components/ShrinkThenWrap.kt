package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Autosize for a short value ("14h 34m") in a narrow tile: it shrinks on one line down
 * to [minFontSize], and only when even that is too wide (large text sizes) does it wrap
 * between words instead of clipping, at the largest size that fits the text's
 * `maxLines` (give the `Text` `maxLines = 2` or more). Sizes are `sp`, so they still
 * follow the user's text size.
 */
class ShrinkThenWrap(
    private val minFontSize: TextUnit,
    private val maxFontSize: TextUnit,
    private val stepSize: TextUnit = 0.5.sp,
) : TextAutoSize {

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val singleLine = largestFitting(constraints, text) { it.lineCount == 1 && it.fits() }
        return singleLine ?: largestFitting(constraints, text) { it.fits() } ?: minFontSize
    }

    /** Largest size in [minFontSize]..[maxFontSize] (by [stepSize]) whose layout passes [ok]. */
    private fun TextAutoSizeLayoutScope.largestFitting(
        constraints: Constraints,
        text: AnnotatedString,
        ok: (TextLayoutResult) -> Boolean,
    ): TextUnit? {
        val step = stepSize.toPx()
        val smallest = minFontSize.toPx()
        val steps = ((maxFontSize.toPx() - smallest) / step).toInt().coerceAtLeast(0)
        fun passes(i: Int) = ok(performLayout(constraints, text, (smallest + i * step).toSp()))
        if (!passes(0)) return null
        var low = 0
        var high = steps
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (passes(mid)) low = mid else high = mid - 1
        }
        return (smallest + low * step).toSp()
    }

    private fun TextLayoutResult.fits() = !didOverflowWidth && !didOverflowHeight

    override fun equals(other: Any?): Boolean =
        other is ShrinkThenWrap && other.minFontSize == minFontSize && other.maxFontSize == maxFontSize && other.stepSize == stepSize

    override fun hashCode(): Int = (minFontSize.hashCode() * 31 + maxFontSize.hashCode()) * 31 + stepSize.hashCode()
}
