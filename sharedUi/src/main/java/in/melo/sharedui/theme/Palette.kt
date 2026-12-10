package `in`.melo.sharedui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/** Wave brand tokens. */
val WaveNavy = Color(0xFF0B3C5D)
val WaveOcean = Color(0xFF1565C0)
val WaveTeal = Color(0xFF14B8A6)
val WaveMintIndicator = Color(0xFFCDEFEA)
val WaveLightBackground = Color(0xFFF6FAFB)
val WaveDarkBackground = Color(0xFF0E1416)

/** The accent a fresh install starts with; the user can change it. */
val DefaultAccent = WaveTeal

/** The Light theme's page: Wave's cool off-white canvas so pure white cards lift cleanly off it. */
val LightBackground = WaveLightBackground

val DarkPalette: ColorScheme = darkColorScheme(
    primary = WaveTeal,
    onPrimary = Color(0xFF062421),
    primaryContainer = WaveNavy,
    onPrimaryContainer = WaveMintIndicator,
    secondary = Color(0xFF4EA1F3),
    onSecondary = Color(0xFF051C33),
    secondaryContainer = Color(0xFF0F3047),
    onSecondaryContainer = WaveMintIndicator,
    tertiary = WaveMintIndicator,
    onTertiary = WaveNavy,
    background = WaveDarkBackground,
    onBackground = Color(0xFFF1F8F9),
    surface = Color(0xFF141D21),
    onSurface = Color(0xFFF1F8F9),
    surfaceVariant = Color(0xFF1B272C),
    onSurfaceVariant = Color(0xFF96B0B8),
    outline = Color(0xFF395059),
)

val LightPalette: ColorScheme = lightColorScheme(
    primary = WaveNavy,
    onPrimary = Color.White,
    primaryContainer = WaveMintIndicator,
    onPrimaryContainer = WaveNavy,
    secondary = WaveOcean,
    onSecondary = Color.White,
    secondaryContainer = WaveMintIndicator,
    onSecondaryContainer = WaveNavy,
    tertiary = WaveTeal,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = WaveNavy,
    surface = Color.White,
    onSurface = WaveNavy,
    surfaceVariant = Color(0xFFEAF4F6),
    onSurfaceVariant = Color(0xFF4A6B7C),
    outline = Color(0xFFD5E6EA),
)

/** The Vibrant theme's page colour where the app is in it; null otherwise. */
val LocalVibrantBackground = staticCompositionLocalOf<Color?> { null }

/** Dark's colours on [background] in place of black, surfaces and grey text lifted off it by fixed steps. */
fun vibrantPalette(background: Color): ColorScheme = DarkPalette.copy(
    background = background,
    surface = lerp(background, Color.White, 0.05f),
    surfaceVariant = lerp(background, Color.White, 0.12f),
    onSurfaceVariant = lerp(background, Color.White, 0.70f),
    outline = lerp(background, Color.White, 0.18f),
)

/** The Vibrant theme's colours for an [accent]. */
fun vibrantScheme(accent: Color): ColorScheme = vibrantPalette(vibrantBackground(accent))

private const val VIBRANT_DARKEN = 0.22134f
private const val VIBRANT_MIN_VALUE = 0.08568f
private const val VIBRANT_MAX_VALUE = 0.16422f

/** The accent's own hue, darkened so the page is plainly that colour and white text still reads on it. */
fun vibrantBackground(accent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    hsv[1] = if (hsv[1] < 0.08f) hsv[1] else hsv[1].coerceIn(0.45f, 0.88f)
    hsv[2] = (hsv[2] * VIBRANT_DARKEN).coerceIn(VIBRANT_MIN_VALUE, VIBRANT_MAX_VALUE)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The same hue as [accent], a little brighter. */
fun vibrantBrighter(accent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    hsv[1] = hsv[1] * 0.82f
    hsv[2] = (hsv[2] * 1.18f + 0.08f).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** One of the Vibrant theme's moving colours: [color] held to the page's brightness band, then made [brighter]. */
fun vibrantBlob(color: Color, brighter: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[2] = (hsv[2].coerceIn(0.6f, 0.85f) * (1f + brighter)).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The Vibrant page colour easing to a new [accent]; null when the theme is off. */
@Composable
fun rememberVibrantFill(vibrantOn: Boolean, accent: Color): Color? {
    if (!vibrantOn) return null
    val fill by animateColorAsState(
        targetValue = vibrantBackground(accent),
        animationSpec = tween(900),
        label = "vibrantBackground",
    )
    return fill
}
