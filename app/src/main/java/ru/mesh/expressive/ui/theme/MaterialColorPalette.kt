package ru.mesh.expressive.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import ru.mesh.expressive.data.local.MaterialColorScope
import ru.mesh.expressive.data.local.MaterialColorsConfig
import kotlin.math.ceil
import kotlin.math.floor

val LocalMaterialColors = compositionLocalOf { MaterialColorsConfig() }

/**
 * Палитра «Material Colors»: оттенки оценок и средних баллов, производные
 * от акцентного цвета активной темы.
 */
class MaterialColorPalette(
    val config: MaterialColorsConfig,
    val accent: Color,
    val isDark: Boolean
) {
    private val accentHct = HctColorEngine.colorToHct(accent)
    private val hue = accentHct.hue
    private val chroma = if (accentHct.chroma < 3.0) 0.0 else accentHct.chroma.coerceIn(20.0, 46.0)
    private val accentTone = accentHct.tone

    fun hasScope(scope: MaterialColorScope): Boolean =
        config.enabled && scope in config.scopes

    fun gradeBrightness(grade: Int): Float = config.gradeBrightnessFor(grade)

    fun averageBrightness(average: Double): Float = config.averageBrightnessFor(average)

    /** Контейнер плашки оценки. */
    fun gradeContainer(grade: Int): Color {
        val custom = config.gradeColorFor(grade)
        if (config.customEnabled && custom != null) return Color(custom)
        return containerFor(gradeBrightness(grade))
    }

    /** Текст/иконка на плашке оценки — контрастный оттенок выбранного цвета. */
    fun gradeContent(grade: Int): Color {
        val custom = config.gradeColorFor(grade)
        if (config.customEnabled && custom != null) return contentForCustom(Color(custom))
        return contentFor(gradeBrightness(grade))
    }

    /**
     * Пользовательский цвет среднего балла. Для дробных значений (например 4.47)
     * плавно смешивает цвета соседних опорных баллов; незаданные опорные точки
     * берутся из авто-палитры.
     */
    fun averageCustomColor(average: Double): Color? {
        if (!config.customEnabled || config.averageColors.isEmpty()) return null
        if (average <= 0.0) return null
        val value = average.coerceIn(2.0, 5.0)
        val lower = floor(value).toInt().coerceIn(2, 5)
        val upper = ceil(value).toInt().coerceIn(2, 5)
        if (lower == upper) {
            return config.averageColorFor(lower)?.let { Color(it) }
        }
        val lowerColor = config.averageColorFor(lower)?.let { Color(it) }
            ?: containerFor(config.averageBrightnessFor(lower.toDouble()))
        val upperColor = config.averageColorFor(upper)?.let { Color(it) }
            ?: containerFor(config.averageBrightnessFor(upper.toDouble()))
        val fraction = (value - lower).toFloat().coerceIn(0f, 1f)
        return lerp(lowerColor, upperColor, fraction)
    }

    fun averageContainer(average: Double): Color =
        averageCustomColor(average) ?: containerFor(averageBrightness(average))

    fun averageContent(average: Double): Color {
        val custom = averageCustomColor(average)
        if (custom != null) return contentForCustom(custom)
        return contentFor(averageBrightness(average))
    }

    /**
     * Цвет крупного значения среднего балла: выше балл — светлее акцент,
     * ниже — темнее. Для своего цвета сохраняем выбранный оттенок, но
     * подтягиваем яркость, чтобы текст оставался читаемым на поверхности.
     */
    fun averageAccent(average: Double): Color {
        val custom = averageCustomColor(average)
        if (custom != null) return readableAccent(custom)
        val brightness = averageBrightness(average)
        val tone = (accentTone + (brightness - 1f) * 40f).coerceIn(
            if (isDark) 55.0 else 20.0,
            if (isDark) 96.0 else 70.0
        )
        return HctColorEngine.solveColor(hue, chroma, tone)
    }

    /** Подтягивает яркость пользовательского цвета до читаемой на фоне темы. */
    private fun readableAccent(color: Color): Color {
        val minLum = if (isDark) 0.30f else 0f
        val maxLum = if (isDark) 1f else 0.24f
        val lum = luminance(color)
        if (lum in minLum..maxLum) return color
        val target = if (isDark) Color.White else Color.Black
        var low = 0f
        var high = 1f
        repeat(14) {
            val mid = (low + high) * 0.5f
            val candidate = lerp(color, target, mid)
            val candidateLum = luminance(candidate)
            if (isDark) {
                if (candidateLum < minLum) low = mid else high = mid
            } else {
                if (candidateLum > maxLum) low = mid else high = mid
            }
        }
        return lerp(color, target, high)
    }

    private fun luminance(color: Color): Float =
        androidx.core.graphics.ColorUtils.calculateLuminance(color.toArgb()).toFloat()

    private fun normalized(brightness: Float): Float =
        ((brightness - 0.25f) / 1f).coerceIn(0f, 1f)

    private fun containerFor(brightness: Float): Color {
        val t = normalized(brightness)
        val tone = if (isDark) 12.0 + 24.0 * t else 96.0 - 24.0 * t
        return HctColorEngine.solveColor(hue, chroma, tone)
    }

    private fun contentFor(brightness: Float): Color {
        val t = normalized(brightness)
        val tone = if (isDark) 92.0 - 4.0 * t else 30.0 - 12.0 * t
        return HctColorEngine.solveColor(hue, chroma, tone)
    }

    /** Контрастный тон для произвольного пользовательского цвета. */
    private fun contentForCustom(background: Color): Color {
        val luminance = androidx.core.graphics.ColorUtils.calculateLuminance(background.toArgb())
        val whiteContrast = 1.05 / (luminance + 0.05)
        val blackContrast = (luminance + 0.05) / 0.05
        val hct = HctColorEngine.colorToHct(background)
        val tone = if (whiteContrast >= blackContrast) 96.0 else 15.0
        return HctColorEngine.solveColor(hct.hue, hct.chroma.coerceAtLeast(6.0), tone)
    }
}

@Composable
fun rememberMaterialColorPalette(): MaterialColorPalette {
    val config = LocalMaterialColors.current
    val accent = MaterialTheme.colorScheme.primary
    val isDark = LocalIsDarkTheme.current
    return remember(config, accent, isDark) {
        MaterialColorPalette(config, accent, isDark)
    }
}
