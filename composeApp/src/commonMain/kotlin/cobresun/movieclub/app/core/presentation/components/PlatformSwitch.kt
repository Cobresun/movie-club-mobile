package cobresun.movieclub.app.core.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * An on/off control: Material's `Switch` on Android, a UIKit `UISwitch` (in the app's primary
 * color) on iOS, so each platform gets the toggle its users know, with its own drag and haptics.
 */
@Composable
expect fun PlatformSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
)
