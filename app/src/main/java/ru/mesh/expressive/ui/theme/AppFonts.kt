package ru.mesh.expressive.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isSpecified
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.mesh.expressive.R

const val APP_FONT_SYSTEM = "SYSTEM"
const val APP_FONT_SF_PRO = "SF_PRO"
const val APP_FONT_IMPACT = "IMPACT"

data class AppFontOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val resId: Int?
)

val APP_FONT_OPTIONS: List<AppFontOption> = listOf(
    AppFontOption(APP_FONT_SYSTEM, "Системный", "Стандартный шрифт устройства", null),
    AppFontOption("GOOGLE_SANS_FLEX", "Google Sans Flex", "Фирменный выразительный гротеск", R.font.google_sans_flex),
    AppFontOption("NUNITO", "Nunito", "Мягкий округлый гротеск", R.font.nunito),
    AppFontOption("NOTHING_NDOT", "Nothing Ndot", "Точечный матричный с кириллицей", R.font.nothing_ndot),
    AppFontOption("JETBRAINS_MONO", "JetBrains Mono", "Моноширинный терминальный", R.font.jetbrains_mono),
    AppFontOption("INTER", "Inter", "Чистый экранный гротеск", R.font.inter),
    AppFontOption(APP_FONT_SF_PRO, "SF Pro", "Системный гротеск Apple", R.font.sf_pro),
    AppFontOption(APP_FONT_IMPACT, "Impact", "Плотный акцентный", R.font.impact),
    AppFontOption("MANROPE", "Manrope", "Современный геометрический", R.font.manrope),
    AppFontOption("MONTSERRAT", "Montserrat", "Выразительный геометрический", R.font.montserrat),
    AppFontOption("RUBIK", "Rubik", "Дружелюбный полуокруглый", R.font.rubik),
    AppFontOption("COMFORTAA", "Comfortaa", "Плавный округлый", R.font.comfortaa),
    AppFontOption("OSWALD", "Oswald", "Узкий акцентный", R.font.oswald),
    AppFontOption("PLAYFAIR_DISPLAY", "Playfair Display", "Классическая антиква с засечками", R.font.playfair_display),
    AppFontOption("CAVEAT", "Caveat", "Рукописный стиль", R.font.caveat),
    AppFontOption("UNBOUNDED", "Unbounded", "Широкий современный гротеск", R.font.unbounded),
    AppFontOption("JOST", "Jost", "Геометрический в духе Futura", R.font.jost),
    AppFontOption("TEKTUR", "Tektur", "Технологичный рубленный", R.font.tektur),
    AppFontOption("FIRA_SANS", "Fira Sans", "Гуманистический без засечек", R.font.fira_sans)
)

private val fontFamilyCache = mutableMapOf<String, FontFamily>()

private val STATIC_FONT_IDS = setOf("NOTHING_NDOT", "FIRA_SANS", APP_FONT_IMPACT)

object AppFontPreferences {
    private const val PREFS_NAME = "mesh_expressive_font_prefs"
    private const val KEY_SF_PRO_HEADINGS = "sf_pro_headings"

    private val _sfProHeadings = MutableStateFlow(false)
    val sfProHeadings: StateFlow<Boolean> = _sfProHeadings.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _sfProHeadings.value = prefs.getBoolean(KEY_SF_PRO_HEADINGS, false)
            initialized = true
        }
    }

    fun setSfProHeadings(context: Context, enabled: Boolean) {
        init(context)
        _sfProHeadings.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SF_PRO_HEADINGS, enabled)
            .apply()
    }
}

fun findFontOption(fontId: String): AppFontOption =
    APP_FONT_OPTIONS.firstOrNull { it.id == fontId } ?: APP_FONT_OPTIONS.first()

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
fun fontFamilyForId(fontId: String, fontWeightDelta: Int = 0): FontFamily? {
    val option = findFontOption(fontId)
    val resId = option.resId ?: return null
    val clampedDelta = fontWeightDelta.coerceIn(-100, 200)
    val cacheKey = "${option.id}_$clampedDelta"
    return fontFamilyCache.getOrPut(cacheKey) {
        if (option.id in STATIC_FONT_IDS) {
            FontFamily(
                Font(resId = resId, weight = FontWeight.Light),
                Font(resId = resId, weight = FontWeight.Normal),
                Font(resId = resId, weight = FontWeight.Medium),
                Font(resId = resId, weight = FontWeight.SemiBold),
                Font(resId = resId, weight = FontWeight.Bold),
                Font(resId = resId, weight = FontWeight.ExtraBold),
                Font(resId = resId, weight = FontWeight.Black)
            )
        } else {
            val weights = listOf(
                FontWeight.Light,
                FontWeight.Normal,
                FontWeight.Medium,
                FontWeight.SemiBold,
                FontWeight.Bold,
                FontWeight.ExtraBold,
                FontWeight.Black
            )
            FontFamily(
                weights.map { slotWeight ->
                    val targetWght = (slotWeight.weight + clampedDelta).coerceIn(100, 900)
                    Font(
                        resId = resId,
                        weight = slotWeight,
                        variationSettings = FontVariation.Settings(
                            FontVariation.weight(targetWght)
                        )
                    )
                }
            )
        }
    }
}

fun typefaceForId(context: Context, fontId: String): Typeface? {
    val resId = findFontOption(fontId).resId ?: return null
    return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
}

fun glanceFontFamilyForId(fontId: String): androidx.glance.text.FontFamily = when (fontId) {
    "JETBRAINS_MONO", "NOTHING_NDOT", "TEKTUR" -> androidx.glance.text.FontFamily.Monospace
    "PLAYFAIR_DISPLAY" -> androidx.glance.text.FontFamily.Serif
    "CAVEAT" -> androidx.glance.text.FontFamily.Cursive
    else -> androidx.glance.text.FontFamily.SansSerif
}

fun buildAppTypography(
    fontFamily: FontFamily?,
    fontScale: Float = 1.0f,
    fontWeightDelta: Int = 0,
    headingFontFamily: FontFamily? = null
): Typography {
    val base = Typography()
    val safeScale = fontScale.coerceIn(0.8f, 1.3f)
    if (fontFamily == null && headingFontFamily == null && safeScale == 1.0f && fontWeightDelta == 0) return base

    fun adjust(style: TextStyle, overrideFamily: FontFamily? = fontFamily): TextStyle {
        val baseWeight = style.fontWeight?.weight ?: 400
        val newWeight = if (fontWeightDelta != 0) {
            FontWeight((baseWeight + fontWeightDelta).coerceIn(100, 900))
        } else {
            style.fontWeight
        }
        return style.copy(
            fontFamily = overrideFamily ?: style.fontFamily,
            fontSize = if (safeScale != 1.0f && style.fontSize.isSpecified) style.fontSize * safeScale else style.fontSize,
            lineHeight = if (safeScale != 1.0f && style.lineHeight.isSpecified) style.lineHeight * safeScale else style.lineHeight,
            fontWeight = newWeight
        )
    }

    val resolvedHeadingFamily = headingFontFamily ?: fontFamily

    return base.copy(
        displayLarge = adjust(base.displayLarge, resolvedHeadingFamily),
        displayMedium = adjust(base.displayMedium, resolvedHeadingFamily),
        displaySmall = adjust(base.displaySmall, resolvedHeadingFamily),
        headlineLarge = adjust(base.headlineLarge, resolvedHeadingFamily),
        headlineMedium = adjust(base.headlineMedium, resolvedHeadingFamily),
        headlineSmall = adjust(base.headlineSmall, resolvedHeadingFamily),
        titleLarge = adjust(base.titleLarge, resolvedHeadingFamily),
        titleMedium = adjust(base.titleMedium, resolvedHeadingFamily),
        titleSmall = adjust(base.titleSmall, resolvedHeadingFamily),
        bodyLarge = adjust(base.bodyLarge),
        bodyMedium = adjust(base.bodyMedium),
        bodySmall = adjust(base.bodySmall),
        labelLarge = adjust(base.labelLarge),
        labelMedium = adjust(base.labelMedium),
        labelSmall = adjust(base.labelSmall)
    )
}
