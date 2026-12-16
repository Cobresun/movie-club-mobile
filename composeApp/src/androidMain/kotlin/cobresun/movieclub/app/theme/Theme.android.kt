package cobresun.movieclub.app.theme

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

@Composable
internal actual fun SystemChromeAppearance(darkTheme: Boolean, followSystem: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
    // Android 12+ keeps the app's appearance, so the next launch's splash screen (drawn
    // before any app code runs) matches it instead of the device theme. Settle first: the
    // saved choice arrives a moment after the default, and each change is a config change.
    // "Match system" clears the override at once, since isSystemInDarkTheme reads it too.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        LaunchedEffect(darkTheme, followSystem) {
            if (!followSystem) delay(APPEARANCE_SETTLE_MILLIS)
            val uiModes = view.context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager ?: return@LaunchedEffect
            uiModes.setApplicationNightMode(
                when {
                    followSystem -> UiModeManager.MODE_NIGHT_AUTO
                    darkTheme -> UiModeManager.MODE_NIGHT_YES
                    else -> UiModeManager.MODE_NIGHT_NO
                },
            )
        }
    }
}

private const val APPEARANCE_SETTLE_MILLIS = 500L

actual val usesMaterialExpressive: Boolean = true
