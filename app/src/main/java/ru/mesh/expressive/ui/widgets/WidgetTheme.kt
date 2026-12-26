package ru.mesh.expressive.ui.widgets

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.ui.theme.ACCENT_CUSTOM_ID
import ru.mesh.expressive.ui.theme.ACCENT_MONET_ID
import ru.mesh.expressive.ui.theme.ACCENT_WALLPAPER_ID
import ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM
import ru.mesh.expressive.ui.theme.MdOnPrimaryContainerDark
import ru.mesh.expressive.ui.theme.MdOnPrimaryContainerLight
import ru.mesh.expressive.ui.theme.MdOnPrimaryDark
import ru.mesh.expressive.ui.theme.MdOnPrimaryLight
import ru.mesh.expressive.ui.theme.MdOnSecondaryContainerDark
import ru.mesh.expressive.ui.theme.MdOnSecondaryContainerLight
import ru.mesh.expressive.ui.theme.MdOnSecondaryDark
import ru.mesh.expressive.ui.theme.MdOnSecondaryLight
import ru.mesh.expressive.ui.theme.MdOnSurfaceDark
import ru.mesh.expressive.ui.theme.MdOnSurfaceLight
import ru.mesh.expressive.ui.theme.MdOnSurfaceVariantDark
import ru.mesh.expressive.ui.theme.MdOnSurfaceVariantLight
import ru.mesh.expressive.ui.theme.MdOnTertiaryContainerDark
import ru.mesh.expressive.ui.theme.MdOnTertiaryContainerLight
import ru.mesh.expressive.ui.theme.MdOnTertiaryDark
import ru.mesh.expressive.ui.theme.MdOnTertiaryLight
import ru.mesh.expressive.ui.theme.MdPrimaryContainerDark
import ru.mesh.expressive.ui.theme.MdPrimaryContainerLight
import ru.mesh.expressive.ui.theme.MdPrimaryDark
import ru.mesh.expressive.ui.theme.MdPrimaryLight
import ru.mesh.expressive.ui.theme.MdSecondaryContainerDark
import ru.mesh.expressive.ui.theme.MdSecondaryContainerLight
import ru.mesh.expressive.ui.theme.MdSecondaryDark
import ru.mesh.expressive.ui.theme.MdSecondaryLight
import ru.mesh.expressive.ui.theme.MdSurfaceContainerDark
import ru.mesh.expressive.ui.theme.MdSurfaceContainerHighDark
import ru.mesh.expressive.ui.theme.MdSurfaceContainerHighLight
import ru.mesh.expressive.ui.theme.MdSurfaceContainerHighestDark
import ru.mesh.expressive.ui.theme.MdSurfaceContainerHighestLight
import ru.mesh.expressive.ui.theme.MdSurfaceContainerLight
import ru.mesh.expressive.ui.theme.MdSurfaceContainerLowDark
import ru.mesh.expressive.ui.theme.MdSurfaceContainerLowLight
import ru.mesh.expressive.ui.theme.MdSurfaceContainerLowestDark
import ru.mesh.expressive.ui.theme.MdSurfaceContainerLowestLight
import ru.mesh.expressive.ui.theme.MdSurfaceDark
import ru.mesh.expressive.ui.theme.MdSurfaceLight
import ru.mesh.expressive.ui.theme.MdSurfaceVariantDark
import ru.mesh.expressive.ui.theme.MdSurfaceVariantLight
import ru.mesh.expressive.ui.theme.MdTertiaryContainerDark
import ru.mesh.expressive.ui.theme.MdTertiaryContainerLight
import ru.mesh.expressive.ui.theme.MdTertiaryDark
import ru.mesh.expressive.ui.theme.MdTertiaryLight
import ru.mesh.expressive.ui.theme.PRESET_ACCENTS
import ru.mesh.expressive.ui.theme.ScoreBlueContainerDark
import ru.mesh.expressive.ui.theme.ScoreBlueContainerLight
import ru.mesh.expressive.ui.theme.ScoreBlueDark
import ru.mesh.expressive.ui.theme.ScoreBlueLight
import ru.mesh.expressive.ui.theme.ScoreGreenContainerDark
import ru.mesh.expressive.ui.theme.ScoreGreenContainerLight
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreGreenLight
import ru.mesh.expressive.ui.theme.ScoreOrangeContainerDark
import ru.mesh.expressive.ui.theme.ScoreOrangeContainerLight
import ru.mesh.expressive.ui.theme.ScoreOrangeDark
import ru.mesh.expressive.ui.theme.ScoreOrangeLight
import ru.mesh.expressive.ui.theme.ScoreRedContainerDark
import ru.mesh.expressive.ui.theme.ScoreRedContainerLight
import ru.mesh.expressive.ui.theme.ScoreRedDark
import ru.mesh.expressive.ui.theme.ScoreRedLight
import ru.mesh.expressive.ui.theme.generateM3ColorScheme

/**
 * M3 Expressive tokens for Widgets (concentric corner formula: R_inner = max(0, R_outer - padding)).
 */
object WidgetTokens {
    val OuterRadius = 24.dp
    val OuterPadding = 12.dp
    val InnerRadius = 12.dp // 24 - 12 = 12
    val CompactRadius = 20.dp
    val ChipRadius = 8.dp
}

data class WidgetFontPrefs(
    val fontId: String = APP_FONT_SYSTEM,
    val fontScale: Float = 1.0f,
    val weightDelta: Int = 0
)

val LocalWidgetFontPrefs = compositionLocalOf<WidgetFontPrefs?> { null }

data class WidgetPalette(
    val light: ColorScheme,
    val dark: ColorScheme,
    val isDarkActive: Boolean,
    val containerAlpha: Float = 1f,
    val fontPrefs: WidgetFontPrefs = WidgetFontPrefs()
) {
    val active: ColorScheme get() = if (isDarkActive) dark else light
}

private val DefaultLightScheme = lightColorScheme(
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

private val DefaultDarkScheme = darkColorScheme(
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

object WidgetThemeResolver {

    fun resolvePalette(context: Context): WidgetPalette {
        val session = SessionManager(context)
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDark = when (session.themeMode) {
            "DARK" -> true
            "LIGHT" -> false
            else -> systemDark
        }
        val accentId = if (session.widgetUseAppTheme) session.accentPresetId else ACCENT_MONET_ID
        val lightBase = resolveScheme(context, accentId, session, darkTheme = false)
        val darkBase = resolveScheme(context, accentId, session, darkTheme = true)

        val darkFinal = if (session.widgetUseAppTheme && session.isAmoledDark) {
            darkBase.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF121212),
                surfaceContainerHigh = Color(0xFF1A1A1A),
                surfaceContainerHighest = Color(0xFF222222),
                surfaceVariant = Color(0xFF161616)
            )
        } else {
            darkBase
        }

        val alpha = (session.widgetAlphaPercent.coerceIn(50, 100)) / 100f
        val fontPrefs = WidgetFontPrefs(
            fontId = session.widgetFontId,
            fontScale = session.widgetFontScale,
            weightDelta = session.widgetFontWeightDelta
        )
        return WidgetPalette(
            light = lightBase,
            dark = darkFinal,
            isDarkActive = isDark,
            containerAlpha = alpha,
            fontPrefs = fontPrefs
        )
    }

    private fun resolveScheme(
        context: Context,
        accentId: String,
        session: SessionManager,
        darkTheme: Boolean
    ): ColorScheme {
        return when {
            accentId == ACCENT_MONET_ID -> {
                if (session.isMonetEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                } else {
                    if (darkTheme) DefaultDarkScheme else DefaultLightScheme
                }
            }
            accentId == ACCENT_WALLPAPER_ID -> generateM3ColorScheme(Color(session.wallpaperAccentArgb), darkTheme)
            accentId == ACCENT_CUSTOM_ID -> generateM3ColorScheme(Color(session.customAccentArgb), darkTheme)
            else -> {
                val preset = PRESET_ACCENTS.find { it.id == accentId }
                if (preset != null) {
                    generateM3ColorScheme(preset.seedColor, darkTheme)
                } else {
                    if (darkTheme) DefaultDarkScheme else DefaultLightScheme
                }
            }
        }
    }

    fun scoreColors(markValue: Int, dark: Boolean): Pair<Color, Color> = when {
        markValue >= 5 -> if (dark) ScoreGreenContainerDark to ScoreGreenDark else ScoreGreenContainerLight to ScoreGreenLight
        markValue == 4 -> if (dark) ScoreBlueContainerDark to ScoreBlueDark else ScoreBlueContainerLight to ScoreBlueLight
        markValue == 3 -> if (dark) ScoreOrangeContainerDark to ScoreOrangeDark else ScoreOrangeContainerLight to ScoreOrangeLight
        else -> if (dark) ScoreRedContainerDark to ScoreRedDark else ScoreRedContainerLight to ScoreRedLight
    }

    fun gpaColors(gpa: Double, dark: Boolean, fiveColorThreshold: Double = 4.5): Pair<Color, Color> = when {
        gpa >= fiveColorThreshold -> scoreColors(5, dark)
        gpa >= 3.5 -> scoreColors(4, dark)
        gpa >= 2.5 -> scoreColors(3, dark)
        else -> scoreColors(2, dark)
    }
}

@Composable
fun MeshGlanceTheme(
    palette: WidgetPalette,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalWidgetFontPrefs provides palette.fontPrefs) {
        GlanceTheme(
            colors = ColorProviders(
                light = palette.light,
                dark = palette.dark
            ),
            content = content
        )
    }
}
