package ru.mesh.expressive.data.local

/**
 * Куда применять «Material Colors»: цвета, производные от акцента темы.
 */
enum class MaterialColorScope(val id: String) {
    AVERAGE_WIDGET("widget"),
    AVERAGE_TAB("average"),
    GRADES("grades");

    companion object {
        fun fromId(id: String): MaterialColorScope? = entries.find { it.id == id }

        fun fromIds(ids: Collection<String>): Set<MaterialColorScope> =
            ids.mapNotNull { fromId(it) }.toSet()
    }
}

/**
 * Настройки Material Colors. Значения яркости нормализованы:
 * 1.0 = 100 % (базовый акцент темы).
 */
data class MaterialColorsConfig(
    val enabled: Boolean = false,
    val scopes: Set<MaterialColorScope> = MaterialColorScope.entries.toSet(),
    val customEnabled: Boolean = false,
    val gradeBrightness: Map<Int, Float> = DEFAULT_GRADE_BRIGHTNESS,
    val averageBrightness: Map<Int, Float> = DEFAULT_AVERAGE_BRIGHTNESS,
    /** Пользовательские цвета плашек оценок (ARGB), заданные вручную. */
    val gradeColors: Map<Int, Int> = emptyMap(),
    /** Пользовательские цвета среднего балла (ARGB) для опорных значений 2.00…5.00. */
    val averageColors: Map<Int, Int> = emptyMap()
) {
    fun gradeBrightnessFor(grade: Int): Float {
        val key = grade.coerceIn(2, 5)
        return if (customEnabled) {
            gradeBrightness[key] ?: defaultGradeBrightness(key)
        } else {
            defaultGradeBrightness(key)
        }
    }

    fun gradeColorFor(grade: Int): Int? = gradeColors[grade.coerceIn(2, 5)]

    fun averageColorFor(point: Int): Int? = averageColors[point.coerceIn(2, 5)]

    fun averageBrightnessFor(average: Double): Float {
        if (average <= 0.0) return 1f
        val value = average.coerceIn(2.0, 5.0)
        if (!customEnabled) {
            // База 4.00 = 100 %, каждый балл ±25 %, но не выходим за 75…125 %.
            return (1f + (value.toFloat() - 4f) * 0.25f).coerceIn(0.75f, 1.25f)
        }
        val lower = kotlin.math.floor(value).toInt().coerceIn(2, 5)
        val upper = kotlin.math.ceil(value).toInt().coerceIn(2, 5)
        val lowerBrightness = averageBrightness[lower] ?: defaultAverageBrightness(lower)
        val upperBrightness = averageBrightness[upper] ?: defaultAverageBrightness(upper)
        val fraction = (value - lower).toFloat()
        return (lowerBrightness + (upperBrightness - lowerBrightness) * fraction)
            .coerceIn(0.5f, 1.25f)
    }

    companion object {
        val DEFAULT_GRADE_BRIGHTNESS: Map<Int, Float> = mapOf(
            2 to 0.25f,
            3 to 0.50f,
            4 to 0.75f,
            5 to 1.00f
        )

        // 5.00 → 125 %, 4.00 → 100 %, ниже 3.00 → 75 %.
        val DEFAULT_AVERAGE_BRIGHTNESS: Map<Int, Float> = mapOf(
            2 to 0.75f,
            3 to 0.75f,
            4 to 1.00f,
            5 to 1.25f
        )

        fun defaultGradeBrightness(grade: Int): Float =
            DEFAULT_GRADE_BRIGHTNESS[grade.coerceIn(2, 5)] ?: 1f

        fun defaultAverageBrightness(point: Int): Float =
            DEFAULT_AVERAGE_BRIGHTNESS[point.coerceIn(2, 5)] ?: 1f
    }
}
