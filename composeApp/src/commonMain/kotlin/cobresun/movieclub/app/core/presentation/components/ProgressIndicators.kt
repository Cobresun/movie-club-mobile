package cobresun.movieclub.app.core.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.theme.usesMaterialExpressive

/**
 * The spinner for a page, sheet or upload that is loading (not for small inline spinners in
 * buttons or rows, which stay a plain [CircularProgressIndicator]). Android draws Material 3
 * Expressive's wavy indicator; iOS keeps the plain one.
 */
@Composable
fun PageLoadingIndicator(modifier: Modifier = Modifier) {
    if (usesMaterialExpressive) CircularWavyProgressIndicator(modifier)
    else CircularProgressIndicator(modifier)
}

/**
 * A determinate bar for progress toward a goal (nominations made, ...). Android draws a wavy
 * bar that animates as [progress] advances and flattens when nearly done; iOS keeps a plain
 * rounded bar. Not for static proportions such as a coverage stat.
 */
@Composable
fun GoalProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = ProgressIndicatorDefaults.linearColor,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
) {
    if (usesMaterialExpressive) {
        val reduced = rememberReducedMotion()
        val shown by animateFloatAsState(
            progress,
            animationSpec = if (reduced) snap() else WavyProgressIndicatorDefaults.ProgressAnimationSpec,
        )
        LinearWavyProgressIndicator(
            progress = { shown },
            modifier = modifier.fillMaxWidth(),
            color = color,
            trackColor = trackColor,
            stopSize = 0.dp,
            // A still bar for reduced motion: the wave scrolls otherwise.
            amplitude = if (reduced) { _ -> 0f } else WavyProgressIndicatorDefaults.indicatorAmplitude,
        )
    } else {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = color,
            trackColor = trackColor,
            drawStopIndicator = {},
        )
    }
}
