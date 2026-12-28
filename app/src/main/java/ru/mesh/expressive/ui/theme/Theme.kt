package ru.mesh.expressive.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = MdPrimaryLight,
    onPrimary = MdOnPrimaryLight,
    primaryContainer = MdPrimaryContainerLight,
    onPrimaryContainer = MdOnPrimaryContainerLight,
    secondary = MdSecondaryLight,
    onSecondary = MdOnSecondaryLight,
    secondaryContainer = MdSecondaryContainerLight,
    onSecondaryContainer = MdOnSecondaryContainerLight,
    tertiary = MdTertiaryLight,
    onTertiary = MdOnTertiaryLight,
    tertiaryContainer = MdTertiaryContainerLight,
    onTertiaryContainer = MdOnTertiaryContainerLight,
    surface = MdSurfaceLight,
    onSurface = MdOnSurfaceLight,
    surfaceVariant = MdSurfaceVariantLight,
    onSurfaceVariant = MdOnSurfaceVariantLight,
    surfaceContainer = MdSurfaceContainerLight,
    surfaceContainerHigh = MdSurfaceContainerHighLight,
    surfaceContainerHighest = MdSurfaceContainerHighestLight,
    surfaceContainerLow = MdSurfaceContainerLowLight,
    surfaceContainerLowest = MdSurfaceContainerLowestLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MdPrimaryDark,
    onPrimary = MdOnPrimaryDark,
    primaryContainer = MdPrimaryContainerDark,
    onPrimaryContainer = MdOnPrimaryContainerDark,
    secondary = MdSecondaryDark,
    onSecondary = MdOnSecondaryDark,
    secondaryContainer = MdSecondaryContainerDark,
    onSecondaryContainer = MdOnSecondaryContainerDark,
    tertiary = MdTertiaryDark,
    onTertiary = MdOnTertiaryDark,
    tertiaryContainer = MdTertiaryContainerDark,
    onTertiaryContainer = MdOnTertiaryContainerDark,
    surface = MdSurfaceDark,
    onSurface = MdOnSurfaceDark,
    surfaceVariant = MdSurfaceVariantDark,
    onSurfaceVariant = MdOnSurfaceVariantDark,
    surfaceContainer = MdSurfaceContainerDark,
    surfaceContainerHigh = MdSurfaceContainerHighDark,
    surfaceContainerHighest = MdSurfaceContainerHighestDark,
    surfaceContainerLow = MdSurfaceContainerLowDark,
    surfaceContainerLowest = MdSurfaceContainerLowestDark
)

val LocalIsDarkTheme = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun MeshExpressiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true, // Monet Dynamic Color enabled by default on Android 12+
    amoledDark: Boolean = false,
    accentId: String = ACCENT_MONET_ID,
    customAccentArgb: Int = 0xFF6750A4.toInt(),
    wallpaperAccentArgb: Int = 0xFF6750A4.toInt(),
    translucentCards: Boolean = false,
    cardAlpha: Float = 0.75f,
    hasWallpaper: Boolean = false,
    liquidGlass: Boolean = false,
    fontId: String = APP_FONT_SYSTEM,
    fontScale: Float = 1.0f,
    fontWeightDelta: Int = 0,
    sfProHeadings: Boolean? = null,
    content: @Composable () -> Unit
) {
    val baseColorScheme = when {
        accentId == ACCENT_MONET_ID -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) DarkColorScheme else LightColorScheme
            }
        }
        accentId == ACCENT_WALLPAPER_ID -> generateM3ColorScheme(Color(wallpaperAccentArgb), darkTheme)
        accentId == ACCENT_CUSTOM_ID -> generateM3ColorScheme(Color(customAccentArgb), darkTheme)
        else -> {
            val preset = PRESET_ACCENTS.find { it.id == accentId }
            if (preset != null) {
                generateM3ColorScheme(preset.seedColor, darkTheme)
            } else {
                if (darkTheme) DarkColorScheme else LightColorScheme
            }
        }
    }

    val amoledColorScheme = if (darkTheme && amoledDark) {
        baseColorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF1A1A1A),
            surfaceContainerHighest = Color(0xFF222222),
            surfaceVariant = Color(0xFF161616)
        )
    } else {
        baseColorScheme
    }

    val translucentColorScheme = if (translucentCards) {
        val clampedAlpha = if (liquidGlass && hasWallpaper) {
            if (darkTheme) 0.14f else 0.18f
        } else {
            cardAlpha.coerceIn(0.35f, 1f)
        }
        amoledColorScheme.copy(
            surfaceContainerLowest = amoledColorScheme.surfaceContainerLowest.copy(alpha = clampedAlpha),
            surfaceContainerLow = amoledColorScheme.surfaceContainerLow.copy(alpha = clampedAlpha),
            surfaceContainer = amoledColorScheme.surfaceContainer.copy(alpha = clampedAlpha),
            surfaceContainerHigh = amoledColorScheme.surfaceContainerHigh.copy(alpha = clampedAlpha),
            surfaceContainerHighest = amoledColorScheme.surfaceContainerHighest.copy(alpha = clampedAlpha),
            surfaceVariant = amoledColorScheme.surfaceVariant.copy(alpha = clampedAlpha),
            primaryContainer = amoledColorScheme.primaryContainer.copy(alpha = clampedAlpha),
            secondaryContainer = amoledColorScheme.secondaryContainer.copy(alpha = clampedAlpha),
            tertiaryContainer = amoledColorScheme.tertiaryContainer.copy(alpha = clampedAlpha),
            errorContainer = amoledColorScheme.errorContainer.copy(alpha = clampedAlpha)
        )
    } else {
        amoledColorScheme
    }

    val colorScheme = if (hasWallpaper) {
        translucentColorScheme.copy(
            background = Color.Transparent,
            surface = Color.Transparent
        )
    } else {
        translucentColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    @Suppress("DEPRECATION")
    val customRippleTheme = androidx.compose.runtime.remember(colorScheme) {
        object : androidx.compose.material.ripple.RippleTheme {
            @Composable
            override fun defaultColor() = colorScheme.primary

            @Composable
            override fun rippleAlpha() = androidx.compose.material.ripple.RippleAlpha(
                draggedAlpha = 0.08f,
                focusedAlpha = 0.08f,
                hoveredAlpha = 0.06f,
                pressedAlpha = 0.10f
            )
        }
    }

    val themeContext = LocalContext.current
    androidx.compose.runtime.remember(themeContext) {
        AppFontPreferences.init(themeContext)
        DownloadableFontManager.init(themeContext)
        CustomFontManager.init(themeContext)
    }
    val sfProHeadingsPref by AppFontPreferences.sfProHeadings.collectAsState()
    val fontVersion by DownloadableFontManager.fontVersion.collectAsState()
    val customFontVersion by CustomFontManager.fontVersion.collectAsState()
    val effectiveSfProHeadings = sfProHeadings ?: sfProHeadingsPref

    val typography = androidx.compose.runtime.remember(
        fontId,
        fontScale,
        fontWeightDelta,
        effectiveSfProHeadings,
        fontVersion,
        customFontVersion
    ) {
        val headingFamily = if (effectiveSfProHeadings) {
            fontFamilyForId(APP_FONT_SF_PRO, fontWeightDelta)
        } else {
            null
        }
        buildAppTypography(
            fontFamily = fontFamilyForId(fontId, fontWeightDelta),
            fontScale = fontScale,
            fontWeightDelta = fontWeightDelta,
            headingFontFamily = headingFamily
        )
    }

    @Suppress("DEPRECATION")
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material.ripple.LocalRippleTheme provides customRippleTheme,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
