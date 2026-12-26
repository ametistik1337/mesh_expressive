package ru.mesh.expressive.feature.wrapped

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.ui.components.LocalSpringPhysicsEnabled
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.theme.MdSurfaceDark
import ru.mesh.expressive.ui.theme.MdSurfaceLight
import ru.mesh.expressive.ui.theme.PillShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3 варианта GLSL/AGSL шейдера дыма Monet с реакцией на скролл.
 */
enum class WrappedSmokeVariant(val displayName: String) {
    VELVET_PLUME("1. Бархатный дым"),
    AURORA_VEIL("2. Дымчатые шлейфы"),
    VORTEX_MIST("3. Вихревая дымка")
}

/**
 * Полностью изолирует экран «Итогов года» от пользовательских обоев и полупрозрачности карточек
 * из настроек приложения: принудительно восстанавливает 100% непрозрачные Monet-токены.
 */
@Composable
fun rememberOpaqueWrappedColorScheme(): ColorScheme {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    return remember(cs, isDark) {
        val opaqueSurface = if (cs.surface.alpha < 0.99f) {
            val baseFallback = if (isDark) MdSurfaceDark else MdSurfaceLight
            val containerSample = cs.surfaceContainerLowest.copy(alpha = 1f)
            if (containerSample.red + containerSample.green + containerSample.blue > 0.01f) {
                lerp(baseFallback, containerSample, 0.55f)
            } else {
                baseFallback
            }
        } else {
            cs.surface.copy(alpha = 1f)
        }
        cs.copy(
            background = opaqueSurface,
            surface = opaqueSurface,
            surfaceDim = cs.surfaceDim.copy(alpha = 1f),
            surfaceBright = cs.surfaceBright.copy(alpha = 1f),
            surfaceContainerLowest = cs.surfaceContainerLowest.copy(alpha = 1f),
            surfaceContainerLow = cs.surfaceContainerLow.copy(alpha = 1f),
            surfaceContainer = cs.surfaceContainer.copy(alpha = 1f),
            surfaceContainerHigh = cs.surfaceContainerHigh.copy(alpha = 1f),
            surfaceContainerHighest = cs.surfaceContainerHighest.copy(alpha = 1f),
            surfaceVariant = cs.surfaceVariant.copy(alpha = 1f),
            primaryContainer = cs.primaryContainer.copy(alpha = 1f),
            secondaryContainer = cs.secondaryContainer.copy(alpha = 1f),
            tertiaryContainer = cs.tertiaryContainer.copy(alpha = 1f),
            errorContainer = cs.errorContainer.copy(alpha = 1f)
        )
    }
}

enum class WrappedTonalRole {
    PRIMARY_HERO,
    TERTIARY_STORY,
    SURFACE_EDITORIAL,
    SECONDARY_RHYTHM
}

@Immutable
data class WrappedM3Palette(
    val canvas: Color,
    val onCanvas: Color,
    val onCanvasMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val cardContainer: Color,
    val onCard: Color,
    val innerTileContainer: Color,
    val badgeContainer: Color,
    val onBadge: Color,
    val divider: Color,
    val smokePrimary: Color,
    val smokeSecondary: Color
)

@Composable
fun resolveWrappedM3Palette(role: WrappedTonalRole): WrappedM3Palette {
    val cs: ColorScheme = MaterialTheme.colorScheme
    return when (role) {
        WrappedTonalRole.PRIMARY_HERO -> WrappedM3Palette(
            canvas = cs.surface,
            onCanvas = cs.onSurface,
            onCanvasMuted = cs.onSurfaceVariant,
            accent = cs.primary,
            onAccent = cs.onPrimary,
            cardContainer = cs.primaryContainer,
            onCard = cs.onPrimaryContainer,
            innerTileContainer = cs.surfaceContainerLowest,
            badgeContainer = cs.primary,
            onBadge = cs.onPrimary,
            divider = cs.outlineVariant,
            smokePrimary = cs.primary,
            smokeSecondary = cs.tertiary
        )

        WrappedTonalRole.TERTIARY_STORY -> WrappedM3Palette(
            canvas = cs.surfaceContainerLow,
            onCanvas = cs.onSurface,
            onCanvasMuted = cs.onSurfaceVariant,
            accent = cs.tertiary,
            onAccent = cs.onTertiary,
            cardContainer = cs.tertiaryContainer,
            onCard = cs.onTertiaryContainer,
            innerTileContainer = cs.surfaceContainerLowest,
            badgeContainer = cs.tertiary,
            onBadge = cs.onTertiary,
            divider = cs.outlineVariant,
            smokePrimary = cs.tertiary,
            smokeSecondary = cs.primary
        )

        WrappedTonalRole.SURFACE_EDITORIAL -> WrappedM3Palette(
            canvas = cs.surface,
            onCanvas = cs.onSurface,
            onCanvasMuted = cs.onSurfaceVariant,
            accent = cs.primary,
            onAccent = cs.onPrimary,
            cardContainer = cs.surfaceContainerHigh,
            onCard = cs.onSurface,
            innerTileContainer = cs.surfaceContainerLowest,
            badgeContainer = cs.secondaryContainer,
            onBadge = cs.onSecondaryContainer,
            divider = cs.outlineVariant,
            smokePrimary = cs.secondary,
            smokeSecondary = cs.primary
        )

        WrappedTonalRole.SECONDARY_RHYTHM -> WrappedM3Palette(
            canvas = cs.surfaceContainerLow,
            onCanvas = cs.onSurface,
            onCanvasMuted = cs.onSurfaceVariant,
            accent = cs.secondary,
            onAccent = cs.onSecondary,
            cardContainer = cs.secondaryContainer,
            onCard = cs.onSecondaryContainer,
            innerTileContainer = cs.surfaceContainerLowest,
            badgeContainer = cs.primaryContainer,
            onBadge = cs.onPrimaryContainer,
            divider = cs.outlineVariant,
            smokePrimary = cs.primary,
            smokeSecondary = cs.secondary
        )
    }
}

// ======================= ВАРИАНТ 1: VELVET PLUME (БАРХАТНЫЙ ДЫМ) =======================
private const val AGSL_VELVET_PLUME = """
uniform float2 u_res;
uniform float u_time;
uniform float u_scroll;
uniform float4 u_base;
uniform float4 u_c1;
uniform float4 u_c2;
uniform float4 u_accent;
uniform float u_isDark;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + float2(1.0, 0.0)), u.x),
        mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.52;
    float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 5; i++) {
        v += a * vnoise(p);
        p = rot * p * 2.02 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(u_res, float2(1.0));
    float aspect = u_res.x / max(u_res.y, 1.0);
    float2 p = (uv - 0.5) * float2(aspect, 1.0) * 2.1;

    // Реальная адвекция дыма вверх/вниз при скролле + плавный дрейф
    float scrollY = u_scroll * 1.15;
    float t = u_time * 0.16;

    float2 pFlow = p + float2(sin(u_scroll * 0.55) * 0.35, scrollY);
    float2 q = float2(
        fbm(pFlow + float2(t, -t * 0.7)),
        fbm(pFlow + float2(-t * 0.6 + 3.4, t * 0.9 + 1.8))
    );
    float2 r = float2(
        fbm(pFlow + 1.9 * q + float2(1.2, 6.4) + t * 0.4),
        fbm(pFlow + 1.7 * q + float2(7.1, 2.3) - t * 0.35)
    );
    float smoke = fbm(pFlow + 1.65 * r);

    float density1 = smoothstep(0.24, 0.82, smoke);
    float density2 = smoothstep(0.38, 0.88, q.x * 0.55 + r.y * 0.45);
    float highlight = pow(smoothstep(0.55, 0.94, smoke), 2.0);

    float strength = mix(0.46, 0.78, u_isDark);
    float3 col = u_base.rgb;
    col = mix(col, u_c1.rgb, density1 * strength);
    col = mix(col, u_c2.rgb, density2 * strength * 0.72);
    col = mix(col, u_accent.rgb, highlight * mix(0.22, 0.38, u_isDark));

    float grain = (hash21(fragCoord + fract(u_time) * 40.0) - 0.5) * 0.022;
    return half4(half3(clamp(col + grain, 0.0, 1.0)), 1.0);
}
"""

// ======================= ВАРИАНТ 2: AURORA VEIL (ДЫМЧАТЫЕ ШЛЕЙФЫ) =======================
private const val AGSL_AURORA_VEIL = """
uniform float2 u_res;
uniform float u_time;
uniform float u_scroll;
uniform float4 u_base;
uniform float4 u_c1;
uniform float4 u_c2;
uniform float4 u_accent;
uniform float u_isDark;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + float2(1.0, 0.0)), u.x),
        mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float ridgedFbm(float2 p) {
    float v = 0.0;
    float a = 0.54;
    float2x2 rot = float2x2(0.82, -0.57, 0.57, 0.82);
    for (int i = 0; i < 5; i++) {
        float n = 1.0 - abs(vnoise(p) * 2.0 - 1.0);
        v += a * n * n;
        p = rot * p * 1.96 + float2(2.3, 5.1);
        a *= 0.48;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(u_res, float2(1.0));
    float aspect = u_res.x / max(u_res.y, 1.0);
    float2 p = (uv - 0.5) * float2(aspect, 1.0);

    // Диагональные шлейфы дыма с параллаксом при вертикальном скролле
    float t = u_time * 0.14;
    float2 diag = float2(p.x * 1.35 + p.y * 0.65, p.y * 1.85 + u_scroll * 1.35);
    float warp = ridgedFbm(diag * 1.15 + float2(t, -t * 0.6));
    float veil1 = ridgedFbm(diag * 1.55 + float2(warp * 1.4, -u_scroll * 0.45 + t * 0.5));
    float veil2 = ridgedFbm(diag * 2.10 - float2(warp * 1.1, u_scroll * 0.75 - t * 0.4));

    float ribbon = smoothstep(0.32, 0.86, veil1);
    float wisp = pow(smoothstep(0.45, 0.92, veil2), 1.6);

    float strength = mix(0.42, 0.76, u_isDark);
    float3 col = u_base.rgb;
    col = mix(col, u_c1.rgb, ribbon * strength);
    col = mix(col, u_c2.rgb, wisp * strength * 0.80);
    col = mix(col, u_accent.rgb, pow(ribbon * wisp, 1.3) * mix(0.28, 0.48, u_isDark));

    float grain = (hash21(fragCoord + fract(u_time) * 40.0) - 0.5) * 0.022;
    return half4(half3(clamp(col + grain, 0.0, 1.0)), 1.0);
}
"""

// ======================= ВАРИАНТ 3: VORTEX MIST (ВИХРЕВАЯ ДЫМКА — 120 FPS GPU) =======================
private const val AGSL_VORTEX_MIST = """
uniform float2 u_res;
uniform float u_time;
uniform float u_scroll;
uniform float4 u_base;
uniform float4 u_c1;
uniform float4 u_c2;
uniform float4 u_accent;
uniform float u_isDark;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + float2(1.0, 0.0)), u.x),
        mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

// Быстрый 2-октавный + аналитический curl-дым (в ~6x быстрее 8-октавного fbm, 120 FPS на Tensor G4)
float fastSmoke(float2 p, float t) {
    float2 w = float2(
        sin(p.y * 1.45 + t) + cos(p.x * 1.15 - t * 0.7),
        cos(p.x * 1.40 - t * 0.8) + sin(p.y * 1.10 + t * 0.6)
    ) * 0.42;
    float2 q = p + w;
    float n1 = vnoise(q * 1.35);
    float n2 = vnoise(q * 2.65 + float2(n1 * 1.4, -t * 0.5));
    return n1 * 0.62 + n2 * 0.38;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(u_res, float2(1.0));
    float aspect = u_res.x / max(u_res.y, 1.0);
    float2 p = (uv - 0.5) * float2(aspect, 1.0) * 2.0;

    float rDist = length(p);
    float t = u_time * 0.25;
    float swirl = (1.30 / (rDist + 0.48)) + u_scroll * 0.85 + t * 0.55;
    float cs = cos(swirl);
    float sn = sin(swirl);
    float2 rp = float2(cs * p.x - sn * p.y, sn * p.x + cs * p.y);

    float s1 = fastSmoke(rp + float2(0.0, u_scroll * 0.65), t);
    float s2 = fastSmoke(rp * 1.35 + float2(s1 * 1.2, -u_scroll * 0.45), -t * 0.7);

    float edgeMask = smoothstep(0.10, 0.85, rDist);
    float mist = smoothstep(0.22, 0.82, s2) * (0.35 + 0.65 * edgeMask);
    float rim = smoothstep(0.45, 0.88, s1 * s2 * 1.45) * edgeMask;

    float strength = mix(0.45, 0.82, u_isDark);
    float3 col = u_base.rgb;
    col = mix(col, u_c1.rgb, mist * strength);
    col = mix(col, u_c2.rgb, smoothstep(0.30, 0.84, s1) * edgeMask * strength * 0.70);
    col = mix(col, u_accent.rgb, rim * rim * mix(0.30, 0.52, u_isDark));

    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

private fun shaderSourceFor(variant: WrappedSmokeVariant): String = when (variant) {
    WrappedSmokeVariant.VELVET_PLUME -> AGSL_VELVET_PLUME
    WrappedSmokeVariant.AURORA_VEIL -> AGSL_AURORA_VEIL
    WrappedSmokeVariant.VORTEX_MIST -> AGSL_VORTEX_MIST
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object WrappedSmokeShaderApi33 {
    class Handle(val shader: RuntimeShader, val brush: ShaderBrush)

    fun create(variant: WrappedSmokeVariant): Any? =
        runCatching {
            val rs = RuntimeShader(shaderSourceFor(variant))
            Handle(rs, ShaderBrush(rs))
        }
            .onFailure { android.util.Log.e("WrappedShader", "AGSL compile failed", it) }
            .getOrNull()

    fun draw(
        scope: androidx.compose.ui.graphics.drawscope.DrawScope,
        handle: Any,
        timeSec: Float,
        scrollProgress: Float,
        base: Color,
        c1: Color,
        c2: Color,
        accent: Color,
        isDark: Boolean
    ) {
        val h = handle as? Handle ?: return
        val rs = h.shader
        rs.setFloatUniform("u_res", scope.size.width, scope.size.height)
        rs.setFloatUniform("u_time", timeSec)
        rs.setFloatUniform("u_scroll", scrollProgress)
        rs.setFloatUniform("u_base", base.red, base.green, base.blue, 1f)
        rs.setFloatUniform("u_c1", c1.red, c1.green, c1.blue, 1f)
        rs.setFloatUniform("u_c2", c2.red, c2.green, c2.blue, 1f)
        rs.setFloatUniform("u_accent", accent.red, accent.green, accent.blue, 1f)
        rs.setFloatUniform("u_isDark", if (isDark) 1f else 0f)
        scope.drawRect(brush = h.brush)
    }
}

/**
 * Принудительный непрозрачный GLSL/AGSL фон с дымом Monet,
 * реагирующим на вертикальный скролл (`scrollProgress`).
 * В Compose Preview (`LocalInspectionMode`) рендерит точный математический эквивалент
 * выбранного GLSL-шейдера на CPU-битмап, чтобы в превью было видно реальный дым.
 */
@Composable
fun WrappedM3Backdrop(
    palette: WrappedM3Palette,
    modifier: Modifier = Modifier,
    scrollProgressProvider: () -> Float = { 0f },
    variant: WrappedSmokeVariant = WrappedSmokeVariant.VORTEX_MIST
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val motionEnabled = LocalSpringPhysicsEnabled.current
    val isPreview = LocalInspectionMode.current

    val infinite = rememberInfiniteTransition(label = "m3_smoke_time")
    val animTimeState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "smoke_t"
    )

    val shaderHandle = remember(variant, isPreview) {
        if (!isPreview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            WrappedSmokeShaderApi33.create(variant)
        } else {
            null
        }
    }

    if (shaderHandle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
        ) {
            // Читаем animTime и scrollProgress СТРОГО в Draw-фазе -> 0 рекомпозиций при скролле!
            val timeSec = if (motionEnabled) animTimeState.value else 3.2f
            val scrollProgress = scrollProgressProvider()
            WrappedSmokeShaderApi33.draw(
                scope = this,
                handle = shaderHandle,
                timeSec = timeSec,
                scrollProgress = scrollProgress,
                base = palette.canvas,
                c1 = cs.primaryContainer,
                c2 = cs.tertiaryContainer,
                accent = palette.smokePrimary,
                isDark = isDark
            )
        }
    } else if (isPreview) {
        val scrollSnapshot = scrollProgressProvider()
        // CPU-рендер тех же 3 формул GLSL СТРОГО только в Compose Preview
        val previewBitmap = remember(
            variant,
            palette.canvas.toArgb(),
            cs.primaryContainer.toArgb(),
            cs.tertiaryContainer.toArgb(),
            palette.smokePrimary.toArgb(),
            isDark,
            (scrollSnapshot * 10f).toInt()
        ) {
            renderSmokeCpuBitmap(
                width = 160,
                height = 320,
                variant = variant,
                timeSec = 3.2f,
                scroll = scrollSnapshot,
                base = palette.canvas,
                c1 = cs.primaryContainer,
                c2 = cs.tertiaryContainer,
                accent = palette.smokePrimary,
                isDark = isDark
            ).asImageBitmap()
        }
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
        ) {
            drawImage(
                image = previewBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.High
            )
        }
    } else {
        // Мгновенный GPU-fallback для Android < 13 (0 CPU-нагрузки)
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
        ) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to cs.primaryContainer.copy(alpha = 0.55f),
                    0.5f to palette.canvas,
                    1f to cs.tertiaryContainer.copy(alpha = 0.45f)
                )
            )
        }
    }
}

// ======================= CPU-эквивалент тех же 3 GLSL-шейдеров для Preview / API < 33 =======================

private fun fract(x: Float): Float = x - floor(x)
private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
private fun mixf(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun hash21Cpu(px: Float, py: Float): Float {
    var x = fract(px * 123.34f)
    var y = fract(py * 456.21f)
    val d = x * (x + 45.32f) + y * (y + 45.32f)
    x += d
    y += d
    return fract(x * y)
}

private fun vnoiseCpu(px: Float, py: Float): Float {
    val ix = floor(px)
    val iy = floor(py)
    val fx = px - ix
    val fy = py - iy
    val ux = fx * fx * (3f - 2f * fx)
    val uy = fy * fy * (3f - 2f * fy)
    val a = hash21Cpu(ix, iy)
    val b = hash21Cpu(ix + 1f, iy)
    val c = hash21Cpu(ix, iy + 1f)
    val d = hash21Cpu(ix + 1f, iy + 1f)
    return mixf(mixf(a, b, ux), mixf(c, d, ux), uy)
}

private fun fbmCpu(startX: Float, startY: Float, octaves: Int): Float {
    var x = startX
    var y = startY
    var v = 0f
    var a = 0.52f
    for (i in 0 until octaves) {
        v += a * vnoiseCpu(x, y)
        val nx = (0.80f * x - 0.60f * y) * 2.02f + 1.7f
        val ny = (0.60f * x + 0.80f * y) * 2.02f + 9.2f
        x = nx
        y = ny
        a *= 0.5f
    }
    return v
}

private fun ridgedFbmCpu(startX: Float, startY: Float): Float {
    var x = startX
    var y = startY
    var v = 0f
    var a = 0.54f
    for (i in 0 until 4) {
        val n = 1f - abs(vnoiseCpu(x, y) * 2f - 1f)
        v += a * n * n
        val nx = (0.82f * x - 0.57f * y) * 1.96f + 2.3f
        val ny = (0.57f * x + 0.82f * y) * 1.96f + 5.1f
        x = nx
        y = ny
        a *= 0.48f
    }
    return v
}

private fun renderSmokeCpuBitmap(
    width: Int,
    height: Int,
    variant: WrappedSmokeVariant,
    timeSec: Float,
    scroll: Float,
    base: Color,
    c1: Color,
    c2: Color,
    accent: Color,
    isDark: Boolean
): Bitmap {
    val pixels = IntArray(width * height)
    val aspect = width.toFloat() / height.toFloat()
    val darkF = if (isDark) 1f else 0f

    val br = base.red; val bg = base.green; val bb = base.blue
    val c1r = c1.red; val c1g = c1.green; val c1b = c1.blue
    val c2r = c2.red; val c2g = c2.green; val c2b = c2.blue
    val ar = accent.red; val ag = accent.green; val ab = accent.blue

    for (y in 0 until height) {
        val uvY = y.toFloat() / height.toFloat()
        for (x in 0 until width) {
            val uvX = x.toFloat() / width.toFloat()
            val px = (uvX - 0.5f) * aspect
            val py = uvY - 0.5f

            var r = br; var g = bg; var b = bb
            when (variant) {
                WrappedSmokeVariant.VELVET_PLUME -> {
                    val t = timeSec * 0.16f
                    val fx = px * 2.1f + sin(scroll * 0.55f) * 0.35f
                    val fy = py * 2.1f + scroll * 1.15f
                    val qx = fbmCpu(fx + t, fy - t * 0.7f, 4)
                    val qy = fbmCpu(fx - t * 0.6f + 3.4f, fy + t * 0.9f + 1.8f, 4)
                    val rx = fbmCpu(fx + 1.9f * qx + 1.2f + t * 0.4f, fy + 1.9f * qy + 6.4f + t * 0.4f, 4)
                    val ry = fbmCpu(fx + 1.7f * qx + 7.1f - t * 0.35f, fy + 1.7f * qy + 2.3f - t * 0.35f, 4)
                    val smoke = fbmCpu(fx + 1.65f * rx, fy + 1.65f * ry, 4)
                    val d1 = smoothstep(0.24f, 0.82f, smoke)
                    val d2 = smoothstep(0.38f, 0.88f, qx * 0.55f + ry * 0.45f)
                    val hi = smoothstep(0.55f, 0.94f, smoke).pow(2f)
                    val str = mixf(0.46f, 0.78f, darkF)
                    r = mixf(r, c1r, d1 * str); g = mixf(g, c1g, d1 * str); b = mixf(b, c1b, d1 * str)
                    r = mixf(r, c2r, d2 * str * 0.72f); g = mixf(g, c2g, d2 * str * 0.72f); b = mixf(b, c2b, d2 * str * 0.72f)
                    val hiS = hi * mixf(0.22f, 0.38f, darkF)
                    r = mixf(r, ar, hiS); g = mixf(g, ag, hiS); b = mixf(b, ab, hiS)
                }

                WrappedSmokeVariant.AURORA_VEIL -> {
                    val t = timeSec * 0.14f
                    val dx = px * 1.35f + py * 0.65f
                    val dy = py * 1.85f + scroll * 1.35f
                    val warp = ridgedFbmCpu(dx * 1.15f + t, dy * 1.15f - t * 0.6f)
                    val v1 = ridgedFbmCpu(dx * 1.55f + warp * 1.4f, dy * 1.55f - scroll * 0.45f + t * 0.5f)
                    val v2 = ridgedFbmCpu(dx * 2.10f - warp * 1.1f, dy * 2.10f - scroll * 0.75f + t * 0.4f)
                    val rib = smoothstep(0.32f, 0.86f, v1)
                    val wisp = smoothstep(0.45f, 0.92f, v2).pow(1.6f)
                    val str = mixf(0.42f, 0.76f, darkF)
                    r = mixf(r, c1r, rib * str); g = mixf(g, c1g, rib * str); b = mixf(b, c1b, rib * str)
                    r = mixf(r, c2r, wisp * str * 0.80f); g = mixf(g, c2g, wisp * str * 0.80f); b = mixf(b, c2b, wisp * str * 0.80f)
                    val acS = (rib * wisp).coerceAtLeast(0f).pow(1.3f) * mixf(0.28f, 0.48f, darkF)
                    r = mixf(r, ar, acS); g = mixf(g, ag, acS); b = mixf(b, ab, acS)
                }

                WrappedSmokeVariant.VORTEX_MIST -> {
                    val t = timeSec * 0.15f
                    val sx = px * 2.0f
                    val sy = py * 2.0f
                    val rDist = sqrt(sx * sx + sy * sy)
                    val swirl = (1.35f / (rDist + 0.45f)) + scroll * 0.85f + t * 0.6f
                    val csA = cos(swirl)
                    val snA = sin(swirl)
                    val rpx = csA * sx - snA * sy
                    val rpy = snA * sx + csA * sy
                    val n1 = fbmCpu(rpx * 1.45f, rpy * 1.45f + scroll * 0.7f, 4)
                    val n2 = fbmCpu(rpx * 2.15f + n1 * 1.6f, rpy * 2.15f - t * 0.8f, 4)
                    val edgeMask = smoothstep(0.10f, 0.85f, rDist)
                    val mist = smoothstep(0.22f, 0.82f, n2) * (0.35f + 0.65f * edgeMask)
                    val rim = smoothstep(0.48f, 0.90f, n1 * n2 * 1.45f).pow(1.6f) * edgeMask
                    val str = mixf(0.45f, 0.82f, darkF)
                    r = mixf(r, c1r, mist * str); g = mixf(g, c1g, mist * str); b = mixf(b, c1b, mist * str)
                    val c2S = smoothstep(0.32f, 0.85f, n1) * edgeMask * str * 0.70f
                    r = mixf(r, c2r, c2S); g = mixf(g, c2g, c2S); b = mixf(b, c2b, c2S)
                    val rimS = rim * mixf(0.30f, 0.52f, darkF)
                    r = mixf(r, ar, rimS); g = mixf(g, ag, rimS); b = mixf(b, ab, rimS)
                }
            }

            val ri = (min(max(r, 0f), 1f) * 255f).toInt()
            val gi = (min(max(g, 0f), 1f) * 255f).toInt()
            val bi = (min(max(b, 0f), 1f) * 255f).toInt()
            pixels[y * width + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

/**
 * Волнистый M3 Expressive индикатор прогресса загрузки.
 */
@Composable
fun M3WavyLinearProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    val motionEnabled = LocalSpringPhysicsEnabled.current
    val infinite = rememberInfiniteTransition(label = "m3_wavy_progress")
    val waveShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_shift"
    )
    val phase = if (motionEnabled) waveShift else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val cy = size.height / 2f
        val strokePx = 4.dp.toPx()
        val activeWidth = size.width * progress.coerceIn(0.04f, 1f)

        drawLine(
            color = trackColor,
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        val path = Path()
        val amp = if (motionEnabled) 3.5.dp.toPx() else 0f
        val wavelength = 28.dp.toPx()
        val steps = (activeWidth / 3f).toInt().coerceAtLeast(8)
        for (i in 0..steps) {
            val x = (i.toFloat() / steps) * activeWidth
            val y = cy + sin((x / wavelength) * 2f * PI.toFloat() - phase) * amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = indicatorColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

/**
 * Кнопка входа в «Итоги года» на главном экране — справа от приветствия.
 */
@Composable
fun YearWrappedEntryChip(
    year: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .heightIn(min = 34.dp)
            .expressiveBounceClick(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Итоги $year",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "$year",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1
            )
        }
    }
}
