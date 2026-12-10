/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import `in`.melo.presentation.viewmodel.ColorSchemePair
import `in`.melo.sharedui.theme.DarkPalette
import `in`.melo.sharedui.theme.LightPalette
import androidx.core.graphics.ColorUtils

val LocalMeloDarkTheme = staticCompositionLocalOf { false }
val LocalShowScrollbar = staticCompositionLocalOf { true }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
fun MeloStatusBarStyle(
    color: Color,
    useDarkIcons: Boolean = ColorUtils.calculateLuminance(color.toArgb()) > 0.55,
    navigationColor: Color? = null,
    useDarkNavigationIcons: Boolean = navigationColor
        ?.let { ColorUtils.calculateLuminance(it.toArgb()) > 0.55 }
        ?: useDarkIcons
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val updateNavigationBar = navigationColor != null
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
        }

        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = useDarkIcons

            if (updateNavigationBar) {
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                isAppearanceLightNavigationBars = useDarkNavigationIcons
            }
        }
    }
}

// Wave Material 3 color schemes built around the Wave brand palette:
// Navy (#0B3C5D), Ocean Blue (#1565C0), Teal (#14B8A6), Indicator Mint (#CDEFEA),
// Light canvas (#F6FAFB) and Dark canvas (#0E1416). Explicit roles prevent Material's
// default lavender palette from leaking into sheets or transport controls.
private val BaseDarkColorScheme = darkColorScheme(
    primary = Color(0xFF14B8A6), onPrimary = Color(0xFF062421),
    primaryContainer = Color(0xFF0B3C5D), onPrimaryContainer = Color(0xFFCDEFEA),
    secondary = Color(0xFF4EA1F3), onSecondary = Color(0xFF051C33),
    secondaryContainer = Color(0xFF0F3047), onSecondaryContainer = Color(0xFFCDEFEA),
    tertiary = Color(0xFFCDEFEA), onTertiary = Color(0xFF0B3C5D),
    tertiaryContainer = Color(0xFF113F42), onTertiaryContainer = Color(0xFFCDEFEA),
    background = Color(0xFF0E1416), onBackground = Color(0xFFF1F8F9),
    surface = Color(0xFF141D21), onSurface = Color(0xFFF1F8F9),
    surfaceVariant = Color(0xFF1B272C), onSurfaceVariant = Color(0xFF96B0B8),
    surfaceContainerLowest = Color(0xFF0E1416), surfaceContainerLow = Color(0xFF121B1E),
    surfaceContainer = Color(0xFF172226), surfaceContainerHigh = Color(0xFF1F2E34),
    surfaceContainerHighest = Color(0xFF283A42), surfaceBright = Color(0xFF23343B),
    surfaceDim = Color(0xFF0B1012), surfaceTint = Color.Transparent,
    outline = Color(0xFF4E6872), outlineVariant = Color(0xFF24353C),
    inverseSurface = Color(0xFFE6F3F5), inverseOnSurface = Color(0xFF0B3C5D),
    inversePrimary = Color(0xFF0B3C5D),
    error = Color(0xFFEF5350), onError = Color(0xFF1A0606),
    errorContainer = Color(0xFF4C1C1C), onErrorContainer = Color(0xFFFFDAD6),
    primaryFixed = Color(0xFFCDEFEA), primaryFixedDim = Color(0xFF14B8A6),
    onPrimaryFixed = Color(0xFF0B3C5D), onPrimaryFixedVariant = Color(0xFF0B3C5D),
    secondaryFixed = Color(0xFFD6E9FF), secondaryFixedDim = Color(0xFF4EA1F3),
    onSecondaryFixed = Color(0xFF0B3C5D), onSecondaryFixedVariant = Color(0xFF1565C0),
    tertiaryFixed = Color(0xFFCDEFEA), tertiaryFixedDim = Color(0xFF8FE3D9),
    onTertiaryFixed = Color(0xFF0B3C5D), onTertiaryFixedVariant = Color(0xFF0E6E64),
)

private val BaseLightColorScheme = lightColorScheme(
    primary = Color(0xFF0B3C5D), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEFEA), onPrimaryContainer = Color(0xFF0B3C5D),
    secondary = Color(0xFF1565C0), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEFEA), onSecondaryContainer = Color(0xFF0B3C5D),
    tertiary = Color(0xFF14B8A6), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDEFEA), onTertiaryContainer = Color(0xFF0B3C5D),
    background = Color(0xFFF6FAFB), onBackground = Color(0xFF0B3C5D),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0B3C5D),
    surfaceVariant = Color(0xFFEAF4F6), onSurfaceVariant = Color(0xFF4A6B7C),
    surfaceContainerLowest = Color(0xFFF6FAFB), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFE8F4F5),
    surfaceContainerHighest = Color(0xFFDCEEEF), surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2EEF0), surfaceTint = Color.Transparent,
    outline = Color(0xFF7D9BA8), outlineVariant = Color(0xFFD5E6EA),
    inverseSurface = Color(0xFF0B3C5D), inverseOnSurface = Color(0xFFF6FAFB),
    inversePrimary = Color(0xFF14B8A6),
    error = Color(0xFFC62828), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    primaryFixed = Color(0xFFCDEFEA), primaryFixedDim = Color(0xFF9BE0D7),
    onPrimaryFixed = Color(0xFF0B3C5D), onPrimaryFixedVariant = Color(0xFF0B3C5D),
    secondaryFixed = Color(0xFFD6E9FF), secondaryFixedDim = Color(0xFFA8CEFA),
    onSecondaryFixed = Color(0xFF0B3C5D), onSecondaryFixedVariant = Color(0xFF1565C0),
    tertiaryFixed = Color(0xFFCDEFEA), tertiaryFixedDim = Color(0xFF14B8A6),
    onTertiaryFixed = Color(0xFF0B3C5D), onTertiaryFixedVariant = Color(0xFF0B3C5D),
)

// The page, surface and line colours come from the shared palette, so every screen draws from one set.
val DarkColorScheme = BaseDarkColorScheme.copy(
    background = DarkPalette.background, surface = DarkPalette.surface,
    surfaceVariant = DarkPalette.surfaceVariant, onSurfaceVariant = DarkPalette.onSurfaceVariant,
    outline = DarkPalette.outline,
)

val LightColorScheme = BaseLightColorScheme.copy(
    background = LightPalette.background, surface = LightPalette.surface,
    surfaceVariant = LightPalette.surfaceVariant, onSurfaceVariant = LightPalette.onSurfaceVariant,
    outline = LightPalette.outline,
)

@Composable
fun MeloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorSchemePairOverride: ColorSchemePair? = null,
    content: @Composable () -> Unit
) {
    // Melo keeps the interface monochrome regardless of wallpaper or album art.
    val finalColorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MeloStatusBarStyle(
        color = finalColorScheme.background,
        navigationColor = finalColorScheme.background
    )

    val reducedMotion = `in`.melo.presentation.utils.observeReducedMotion()
    CompositionLocalProvider(
        LocalMeloDarkTheme provides darkTheme,
        `in`.melo.presentation.utils.LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = finalColorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
