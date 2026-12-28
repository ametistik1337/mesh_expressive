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
const val APP_FONT_GOOGLE_SANS_FLEX = "GOOGLE_SANS_FLEX"
const val APP_FONT_SF_PRO = "SF_PRO"
const val APP_FONT_IMPACT = "IMPACT"

private const val FONTS_RELEASE_BASE =
    "https://github.com/ametistik1337/mesh_expressive/releases/download/fonts-pack-v1"

data class AppFontOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val resId: Int?,
    val downloadFileName: String? = null,
    val downloadUrl: String? = null,
    val approxSizeLabel: String? = null,
    val isCustom: Boolean = false
) {
    val isDownloadable: Boolean
        get() = !isCustom && resId == null && !downloadUrl.isNullOrBlank() && !downloadFileName.isNullOrBlank()
}

val APP_FONT_OPTIONS: List<AppFontOption> = listOf(
    AppFontOption(APP_FONT_SYSTEM, "Системный", "Стандартный шрифт устройства", null),
    AppFontOption(
        id = APP_FONT_GOOGLE_SANS_FLEX,
        displayName = "Google Sans Flex",
        subtitle = "Фирменный выразительный гротеск",
        resId = null,
        downloadFileName = "google_sans_flex.ttf",
        downloadUrl = "$FONTS_RELEASE_BASE/google_sans_flex.ttf",
        approxSizeLabel = "8.4 МБ"
    ),
    AppFontOption("NUNITO", "Nunito", "Мягкий округлый гротеск", R.font.nunito),
    AppFontOption("NOTHING_NDOT", "Nothing Ndot", "Точечный матричный с кириллицей", R.font.nothing_ndot),
    AppFontOption("JETBRAINS_MONO", "JetBrains Mono", "Моноширинный терминальный", R.font.jetbrains_mono),
    AppFontOption("INTER", "Inter", "Чистый экранный гротеск", R.font.inter),
    AppFontOption(
        id = APP_FONT_SF_PRO,
        displayName = "SF Pro",
        subtitle = "Системный гротеск Apple",
        resId = null,
        downloadFileName = "sf_pro.ttf",
        downloadUrl = "$FONTS_RELEASE_BASE/sf_pro.ttf",
        approxSizeLabel = "5.9 МБ"
    ),
    AppFontOption(
        id = APP_FONT_IMPACT,
        displayName = "Impact",
        subtitle = "Плотный акцентный",
        resId = null,
        downloadFileName = "impact.ttf",
        downloadUrl = "$FONTS_RELEASE_BASE/impact.ttf",
        approxSizeLabel = "305 КБ"
    ),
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

fun invalidateFontCache(fontId: String) {
    val prefix = "${fontId}_"
    fontFamilyCache.keys.removeAll { it.startsWith(prefix) }
}

fun findFontOption(fontId: String): AppFontOption =
    APP_FONT_OPTIONS.firstOrNull { it.id == fontId }
        ?: CustomFontManager.findOption(fontId)
        ?: APP_FONT_OPTIONS.first()

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
fun fontFamilyForId(fontId: String, fontWeightDelta: Int = 0): FontFamily? {
    val option = findFontOption(fontId)
    val resId = option.resId
    val customFile = if (option.isCustom) {
        CustomFontManager.resolveFontFile(option.id)
    } else {
        null
    }
    val downloadedFile = if (resId == null && option.isDownloadable) {
        DownloadableFontManager.resolveDownloadedFile(option.id)
    } else {
        null
    }
    val fontFile = customFile ?: downloadedFile
    if (resId == null && fontFile == null) return null

    val clampedDelta = fontWeightDelta.coerceIn(-100, 200)
    val cacheKey = "${option.id}_$clampedDelta"
    fontFamilyCache[cacheKey]?.let { return it }

    val built = runCatching {
        val weights = listOf(
            FontWeight.Light,
            FontWeight.Normal,
            FontWeight.Medium,
            FontWeight.SemiBold,
            FontWeight.Bold,
            FontWeight.ExtraBold,
            FontWeight.Black
        )
        val isStatic = if (option.isCustom) {
            !CustomFontManager.isVariableFont(option.id)
        } else {
            option.id in STATIC_FONT_IDS
        }
        FontFamily(
            weights.map { slotWeight ->
                if (isStatic) {
                    if (resId != null) {
                        Font(resId = resId, weight = slotWeight)
                    } else {
                        Font(file = fontFile!!, weight = slotWeight)
                    }
                } else {
                    val targetWght = (slotWeight.weight + clampedDelta).coerceIn(100, 900)
                    val settings = FontVariation.Settings(FontVariation.weight(targetWght))
                    if (resId != null) {
                        Font(resId = resId, weight = slotWeight, variationSettings = settings)
                    } else {
                        Font(file = fontFile!!, weight = slotWeight, variationSettings = settings)
                    }
                }
            }
        )
    }.getOrNull() ?: return null

    fontFamilyCache[cacheKey] = built
    return built
}

fun typefaceForId(context: Context, fontId: String): Typeface? {
    if (CustomFontManager.isCustomFontId(fontId)) {
        val customFile = CustomFontManager.getFontFile(context, fontId) ?: return null
        return runCatching { Typeface.createFromFile(customFile) }.getOrNull()
    }
    val option = findFontOption(fontId)
    val resId = option.resId
    if (resId != null) {
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
    }
    val file = DownloadableFontManager.getDownloadedFontFile(context, option) ?: return null
    return runCatching { Typeface.createFromFile(file) }.getOrNull()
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
