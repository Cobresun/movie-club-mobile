package cobresun.movieclub.app.core.presentation

import androidx.compose.ui.graphics.Color
import platform.UIKit.UIColor

/** A Compose color for a native view (sRGB components). */
internal fun Color.toUIColor(): UIColor = UIColor.colorWithRed(
    red = red.toDouble(),
    green = green.toDouble(),
    blue = blue.toDouble(),
    alpha = alpha.toDouble(),
)
