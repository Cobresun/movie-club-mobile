package cobresun.movieclub.app.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand Colors (match the web app)
val Blue80 = Color(0xFF2196F3)      // Primary
val Blue40 = Color(0xFF1976D2)      // Darker variant
val Blue90 = Color(0xFF64B5F6)      // Lighter variant
val Blue30 = Color(0xFF0D47A1)      // Very dark
val Highlight = Color(0xFF6FBAFF)   // Web "highlight" – Up Next, active accents
val HighlightContainer = Color(0xFF1C3A5A)

// Surface Colors
val DarkGray10 = Color(0xFF0A0C0F)  // Darkest
val DarkGray20 = Color(0xFF1A1D23)  // Lowest container
val DarkGray30 = Color(0xFF222831)  // Web background
val DarkGray35 = Color(0xFF2A303A)  // Low container
val DarkGray40 = Color(0xFF2F343C)  // Container
val DarkGray50 = Color(0xFF393E46)  // Web surface (cards, chips)
val DarkGray55 = Color(0xFF444A53)  // Highest container
val DarkGray60 = Color(0xFF5A6069)  // Outline
val DarkGray80 = Color(0xFFA7ADB5)  // Subdued text
val DarkGray90 = Color(0xFFE0E0E0)  // Very light gray

// Accent Colors
val Gold80 = Color(0xFFFFD54F)      // Star / score accent
val Gold40 = Color(0xFF8A6D00)

/**
 * Categorical series colors for statistics charts (one per member, by position
 * in the club's member list so a member keeps their color across charts).
 */
val ChartSeriesColors = listOf(
    Color(0xFF6FBAFF), // highlight blue
    Color(0xFFFFB454), // amber
    Color(0xFF7BD88F), // green
    Color(0xFFF178B6), // pink
    Color(0xFFB39DFF), // violet
    Color(0xFF4DD0E1), // cyan
    Color(0xFFFF8A65), // coral
    Color(0xFFD4E157), // lime
)

fun chartSeriesColor(index: Int): Color = ChartSeriesColors[index.mod(ChartSeriesColors.size)]

// Error Colors
val Red80 = Color(0xFFEF5350)
val Red40 = Color(0xFF8E2424)
val Red90 = Color(0xFFFFCDD2)

// Light Surface Colors (cool grays from the same family as the dark ones)
val LightGray99 = Color(0xFFFFFFFF)
val LightGray97 = Color(0xFFF5F7FA)  // Background
val LightGray95 = Color(0xFFEEF1F5)  // Low container
val LightGray93 = Color(0xFFE8EBF0)  // Container
val LightGray90 = Color(0xFFE1E5EB)  // Cards, chips
val LightGray87 = Color(0xFFD9DEE5)  // Highest container
val LightGray78 = Color(0xFFC3C9D2)  // Outline variant
val LightGray50 = Color(0xFF79808B)  // Outline
val LightGray35 = Color(0xFF4F5663)  // Subdued text
val Ink10 = Color(0xFF15181D)        // Text
val HighlightDeep = Color(0xFF1565C0)        // Light-scheme accent (the highlight, darkened for contrast)
val HighlightDeepContainer = Color(0xFFD6E8FF)
val Gold30 = Color(0xFF6B5400)
val GoldContainerLight = Color(0xFFFFE9A6)
val Red50 = Color(0xFFC62828)
val RedContainerLight = Color(0xFFFFDAD6)
val Red10 = Color(0xFF410002)

// Pure Colors
val White = Color(0xFFFFFFFF)
val Black = Color(0xFF000000)

/**
 * Movie Club Material 3 Dark Color Scheme.
 *
 * Mirrors the web palette: #222831 background, #393E46 surfaces, #2196F3 primary
 * and #6FBAFF highlight (secondary). Gold (tertiary) is reserved for scores.
 */
val MovieClubDarkColorScheme = darkColorScheme(
    primary = Blue80,
    onPrimary = White,
    primaryContainer = Blue40,
    onPrimaryContainer = White,

    secondary = Highlight,
    onSecondary = DarkGray10,
    secondaryContainer = HighlightContainer,
    onSecondaryContainer = Highlight,

    tertiary = Gold80,
    onTertiary = DarkGray10,
    tertiaryContainer = Gold40,
    onTertiaryContainer = White,

    error = Red80,
    onError = DarkGray10,
    errorContainer = Red40,
    onErrorContainer = Red90,

    background = DarkGray30,
    onBackground = White,

    surface = DarkGray30,
    onSurface = White,
    surfaceVariant = DarkGray50,
    onSurfaceVariant = DarkGray80,
    surfaceDim = DarkGray20,
    surfaceBright = DarkGray55,
    surfaceContainerLowest = DarkGray20,
    surfaceContainerLow = DarkGray35,
    surfaceContainer = DarkGray40,
    surfaceContainerHigh = DarkGray50,
    surfaceContainerHighest = DarkGray55,

    outline = DarkGray60,
    outlineVariant = DarkGray50,

    surfaceTint = Blue80,
    inverseSurface = DarkGray90,
    inverseOnSurface = DarkGray20,
    inversePrimary = Blue30,

    scrim = Black
)

/**
 * Movie Club Material 3 Light Color Scheme.
 *
 * The same roles on light cool-gray surfaces. Accents are darkened (#1976D2 primary,
 * #1565C0 highlight, deep gold) so text and icons keep at least 4.5:1 on the surfaces.
 */
val MovieClubLightColorScheme = lightColorScheme(
    primary = Blue40,
    onPrimary = White,
    primaryContainer = Blue90,
    onPrimaryContainer = Blue30,

    secondary = HighlightDeep,
    onSecondary = White,
    secondaryContainer = HighlightDeepContainer,
    onSecondaryContainer = Blue30,

    tertiary = Gold40,
    onTertiary = White,
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = Gold30,

    error = Red50,
    onError = White,
    errorContainer = RedContainerLight,
    onErrorContainer = Red10,

    background = LightGray97,
    onBackground = Ink10,

    surface = LightGray97,
    onSurface = Ink10,
    surfaceVariant = LightGray90,
    onSurfaceVariant = LightGray35,
    surfaceDim = LightGray87,
    surfaceBright = LightGray99,
    surfaceContainerLowest = LightGray99,
    surfaceContainerLow = LightGray95,
    surfaceContainer = LightGray93,
    surfaceContainerHigh = LightGray90,
    surfaceContainerHighest = LightGray87,

    outline = LightGray50,
    outlineVariant = LightGray78,

    surfaceTint = Blue40,
    inverseSurface = DarkGray30,
    inverseOnSurface = DarkGray90,
    inversePrimary = Blue90,

    scrim = Black
)

/**
 * Club Wrapped story cards: fixed gradients (the web's tailwind from/via/to
 * stops) with white type, so a shared card looks the same everywhere.
 */
object WrappedColors {
    val Ink = White
    val Backdrop = DarkGray10
    private val Slate900 = Color(0xFF0F172A)
    /** Dark text on an [Ink] fill, e.g. a revealed trivia answer. */
    val InkOn = Slate900

    val Violet = listOf(Color(0xFF7C3AED), Color(0xFF86198F), Slate900)   // violet-600, fuchsia-800
    val Blue = listOf(Blue80, Color(0xFF1E40AF), Slate900)                // primary, blue-800
    val Emerald = listOf(Color(0xFF10B981), Color(0xFF115E59), Slate900)  // emerald-500, teal-800
    val Rose = listOf(Color(0xFFF43F5E), Color(0xFF9F1239), Slate900)     // rose-500, rose-800
    val Amber = listOf(Color(0xFFF59E0B), Color(0xFFC2410C), Slate900)    // amber-500, orange-700
    val Sky = listOf(Color(0xFF0EA5E9), Color(0xFF3730A3), Slate900)      // sky-500, indigo-800
}

/**
 * Reelated's temperatures (web green/yellow/red): a guess's closeness bar, drawn
 * translucent behind its text, and the "Closest yet" chip. Fixed hues like
 * [chartSeriesColor]; the chip text has a light-scheme shade for contrast.
 */
object ReelatedColors {
    val Hot = Color(0xFF16A34A)    // green-600
    val Warm = Color(0xFFEAB308)   // yellow-500
    val Cold = Color(0xFFEF4444)   // red-500
    val HotTextDark = Color(0xFF86EFAC)  // green-300
    val HotTextLight = Color(0xFF166534) // green-800
    val Confetti = listOf(Blue80, Highlight, Color(0xFF4ADE80), Color(0xFFFDE047), White)
}
