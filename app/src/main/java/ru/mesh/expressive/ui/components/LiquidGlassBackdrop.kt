package ru.mesh.expressive.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Physically-based Apple iOS 26 Liquid Glass AGSL shader (API 33+).
 *
 * Uses a 4th-order squircle convex bevel heightfield + 3D Snell's law refraction,
 * Fresnel rim reflectance, and dynamic screen-space lighting.
 *
 * Liquid Glass keeps a per-channel IOR split for a subtle prismatic edge.
 * Frosted Glass uses a single IOR, a diffuse rim and no sharp refracted layer,
 * so it reads as milky matte glass without rainbow fringing.
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader blurredBg;
uniform shader sharpBg;
uniform float2 uSize;
uniform float2 uPos;         // element top-left in screen px
uniform float4 uRadii;       // topRight, bottomRight, topLeft, bottomLeft (IQ convention)
uniform float2 uLightDir;    // normalized dynamic light direction
uniform float uBevelPx;      // width of curved glass bevel from edge inward
uniform float uThicknessPx;  // virtual optical thickness of the glass lens
uniform float uIsDark;       // 1.0 dark, 0.0 light
uniform float uFrosted;      // 1.0 frosted (neutral edges, no dispersion)
uniform float4 uDimColor;    // subtle adaptive tint

float sdRoundBox4(float2 p, float2 b, float4 r) {
    r.xy = (p.x > 0.0) ? r.xy : r.zw;
    r.x  = (p.y > 0.0) ? r.y  : r.x;
    float2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

float2 sdfNormal(float2 p, float2 b, float4 r) {
    float eps = 1.0;
    float dx = sdRoundBox4(p + float2(eps, 0.0), b, r) - sdRoundBox4(p - float2(eps, 0.0), b, r);
    float dy = sdRoundBox4(p + float2(0.0, eps), b, r) - sdRoundBox4(p - float2(0.0, eps), b, r);
    float len = max(length(float2(dx, dy)), 0.0001);
    return float2(dx, dy) / len;
}

float2 snellOffset(float3 N, float ior, float thickness) {
    // Incident ray from viewer straight into glass: I = (0, 0, -1)
    float eta = 1.0 / ior;
    float cosI = clamp(N.z, 0.0, 1.0);
    float k = 1.0 - eta * eta * (1.0 - cosI * cosI);
    if (k <= 0.0) {
        return -N.xy * thickness;
    }
    // Refracted ray direction R = eta * I + (eta * cosI - sqrt(k)) * N
    float3 R = float3(0.0, 0.0, -eta) + (eta * cosI - sqrt(k)) * N;
    float rz = min(R.z, -0.22);
    return (R.xy / (-rz)) * thickness;
}

half3 boostSaturation(half3 c, float sat) {
    half luma = dot(c, half3(0.2126, 0.7152, 0.0722));
    return clamp(mix(half3(luma), c, half(sat)), half3(0.0), half3(1.0));
}

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float2 p = fragCoord - halfSize;

    float d = sdRoundBox4(p, halfSize, uRadii);
    if (d > 1.0) {
        return half4(0.0);
    }

    float inset = max(-d, 0.0);
    float bevelW = max(uBevelPx, 1.0);
    float2 centerMag = -p * 0.025;

    // Fast path for flat interior (skips 4x SDF normals, 3x Snell dispersion, and sharp texture reads)
    if (inset >= bevelW && inset > 10.0) {
        half3 glassColor = blurredBg.eval(fragCoord + centerMag + uPos).rgb;
        glassColor = boostSaturation(glassColor, uFrosted > 0.5 ? 1.04 : (uIsDark > 0.5 ? 1.28 : 1.22));
        glassColor = mix(glassColor, half3(uDimColor.rgb), half(uDimColor.a * mix(0.55, 0.80, uFrosted)));
        return half4(clamp(glassColor, half3(0.0), half3(1.0)), half(1.0));
    }

    float x = clamp(inset / bevelW, 0.0, 1.0);

    // 4th-order convex squircle heightfield: flat interior (x=1), steep curved rim (x=0)
    float u = 1.0 - x;
    float u4 = u * u * u * u;
    float h = pow(max(1.0 - u4, 0.0001), 0.25);
    // Analytical slope dh/dx (capped to avoid infinite grazing angle artifacts)
    float slope = clamp((u * u * u) / max(h * h * h, 0.14), 0.0, 4.0) * (1.0 - smoothstep(0.88, 1.0, x));

    // Outward 2D SDF normal -> 3D glass surface normal
    float2 n2 = sdfNormal(p, halfSize, uRadii);
    float3 N = normalize(float3(n2.x * slope, n2.y * slope, 1.0));

    // Liquid Glass: chromatic dispersion for a lively crystal edge.
    // Frosted Glass: one IOR for all channels, so edges stay neutral and
    // never produce rainbow fringing (real frosted glass does not do that).
    float2 offR;
    float2 offG;
    float2 offB;
    if (uFrosted > 0.5) {
        float2 off = snellOffset(N, 1.48, uThicknessPx * 0.55);
        offR = off;
        offG = off;
        offB = off;
    } else {
        offR = snellOffset(N, 1.40, uThicknessPx);
        offG = snellOffset(N, 1.49, uThicknessPx);
        offB = snellOffset(N, 1.60, uThicknessPx);
    }

    // Subtle interior lens magnification (1.025x) so glass feels optically thick even in center
    float2 uvR = fragCoord + offR + centerMag + uPos;
    float2 uvG = fragCoord + offG + centerMag + uPos;
    float2 uvB = fragCoord + offB + centerMag + uPos;

    // Sample crisp refracted wallpaper at bevel & soft crystal blur in interior.
    // Frosted glass stays diffuse all the way to the rim: almost no sharp layer.
    float bevelFactor = pow(1.0 - x, 1.55);
    float sharpWeight = clamp(bevelFactor * mix(0.96, 0.04, uFrosted), 0.0, 0.96);

    half3 blurSample = half3(
        blurredBg.eval(uvR).r,
        blurredBg.eval(uvG).g,
        blurredBg.eval(uvB).b
    );
    half3 sharpSample = half3(
        sharpBg.eval(uvR).r,
        sharpBg.eval(uvG).g,
        sharpBg.eval(uvB).b
    );

    half3 glassColor = mix(blurSample, sharpSample, half(sharpWeight));

    // Clean vibrancy boost (iOS 26 glass amplifies underlying colors instead of graying them out).
    // Frosted glass is deliberately neutral and slightly desaturated.
    glassColor = boostSaturation(glassColor, uFrosted > 0.5 ? 1.04 : (uIsDark > 0.5 ? 1.28 : 1.22));

    // Very light adaptive tint in interior only; bevel remains crystal clear.
    // Frosted gets a denser milky tint so dark mode reads noticeably darker.
    float tintStrength = uDimColor.a * mix(0.55, 0.04, bevelFactor) * mix(1.0, 1.45, uFrosted);
    glassColor = mix(glassColor, half3(uDimColor.rgb), half(tintStrength));

    // Physical Fresnel reflectance along curved edge
    float fresnel = pow(1.0 - clamp(N.z, 0.0, 1.0), 2.2);

    // Dynamic dual-arc directional specular highlight (brighter on light-facing corners + counter-gleam)
    float align = dot(-n2, uLightDir);
    float primaryArc = pow(max(align, 0.0), 2.2);
    float secondaryArc = pow(max(-align, 0.0), 2.8);

    // Crisp 1.5px razor specular rim + subtle inner bevel sheen.
    // Frosted glass gets a soft diffuse highlight instead of a razor streak.
    float razorRim = (1.0 - smoothstep(0.35, 2.0, inset)) * mix(1.0, 0.30, uFrosted);
    float innerSheen = smoothstep(0.0, 0.30, 1.0 - x) * fresnel;

    // Tinted specular (takes slight hue from underlying wallpaper like real glass)
    half3 specTint = mix(half3(1.0), boostSaturation(glassColor, 1.5), half(uFrosted > 0.5 ? 0.08 : 0.22));
    float specGain = (uIsDark > 0.5 ? 0.85 : 0.98) * mix(1.0, 0.45, uFrosted);
    half3 rimLight = specTint * half((primaryArc * 1.15 + secondaryArc * 0.52 + 0.14) * razorRim * specGain);
    half3 bevelLight = specTint * half((primaryArc * 0.36 + secondaryArc * 0.16 + 0.06) * innerSheen * (uIsDark > 0.5 ? 0.65 : 0.78));

    // Subtle dark refraction lip right inside bottom-right edge for tactile thickness
    float shadowLip = smoothstep(1.5, 4.5, inset) * (1.0 - smoothstep(4.5, 10.0, inset));
    float darkEdge = shadowLip * (0.08 + 0.14 * max(-align, 0.0)) * (uIsDark > 0.5 ? 0.9 : 0.45);

    glassColor = glassColor - half3(darkEdge) + rimLight + bevelLight;

    float alpha = 1.0 - smoothstep(-0.75, 0.75, d);
    return half4(clamp(glassColor, half3(0.0), half3(1.0)), half(alpha));
}
"""

internal data class CornerRadiiPx(
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float
)

private fun extractCornerRadii(outline: Outline, size: Size): CornerRadiiPx {
    val maxR = min(size.width, size.height) * 0.5f
    return when (outline) {
        is Outline.Rounded -> {
            val rr = outline.roundRect
            CornerRadiiPx(
                topLeft = min(rr.topLeftCornerRadius.x, maxR),
                topRight = min(rr.topRightCornerRadius.x, maxR),
                bottomRight = min(rr.bottomRightCornerRadius.x, maxR),
                bottomLeft = min(rr.bottomLeftCornerRadius.x, maxR)
            )
        }
        is Outline.Rectangle -> CornerRadiiPx(0f, 0f, 0f, 0f)
        is Outline.Generic -> {
            val r = min(24f, maxR)
            CornerRadiiPx(r, r, r, r)
        }
    }
}

internal fun DrawScope.drawLiquidGlassBackdrop(
    state: BlurredWallpaperState,
    shape: Shape,
    posX: Float,
    posY: Float,
    isDarkTheme: Boolean,
    cache: LiquidGlassDrawCache? = null
) {
    val blurredBmp = state.androidBitmap ?: return
    val sharpBmp = state.sharpAndroidBitmap ?: blurredBmp
    val radii = if (cache != null && cache.lastShape == shape && cache.lastSize == size && cache.lastRadii != null) {
        cache.lastRadii!!
    } else {
        val outline = shape.createOutline(size, layoutDirection, this)
        extractCornerRadii(outline, size).also {
            cache?.lastShape = shape
            cache?.lastSize = size
            cache?.lastRadii = it
        }
    }

    // Dynamic light angle shifts with element screen position (scroll & layout reactive)
    val normY = (posY / state.screenHeightPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val normX = (posX / state.screenWidthPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val lightAngle = (-0.74f + (normY - 0.5f) * 0.45f + (normX - 0.5f) * 0.22f) * PI.toFloat()
    val lightDirX = cos(lightAngle)
    val lightDirY = sin(lightAngle)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val rendered = runCatching {
            drawLiquidGlassAgsl(
                blurredBmp = blurredBmp,
                sharpBmp = sharpBmp,
                state = state,
                posX = posX,
                posY = posY,
                radii = radii,
                lightDirX = lightDirX,
                lightDirY = lightDirY,
                isDarkTheme = isDarkTheme,
                cache = cache
            )
        }.getOrDefault(false)
        if (rendered) return
    }

    drawLiquidGlassCanvasFallback(
        blurredBmp = blurredBmp,
        sharpBmp = sharpBmp,
        state = state,
        radii = radii,
        posX = posX,
        posY = posY,
        lightDirX = lightDirX,
        lightDirY = lightDirY,
        isDarkTheme = isDarkTheme
    )
}

internal class LiquidGlassDrawCache {
    var lastShape: Shape? = null
    var lastSize: Size = Size.Unspecified
    var lastRadii: CornerRadiiPx? = null
}

private object SharedLiquidGlassShader {
    @Volatile
    var runtimeShader: Any? = null
    @Volatile
    var shaderBrush: ShaderBrush? = null

    private var boundBlurredBmp: Bitmap? = null
    private var boundSharpBmp: Bitmap? = null
    private var boundScreenW: Int = -1
    private var boundScreenH: Int = -1

    fun getOrCreate(): Pair<RuntimeShader, ShaderBrush>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val existingRs = runtimeShader as? RuntimeShader
        val existingBrush = shaderBrush
        if (existingRs != null && existingBrush != null) {
            return existingRs to existingBrush
        }
        return synchronized(this) {
            val rs = (runtimeShader as? RuntimeShader) ?: RuntimeShader(LIQUID_GLASS_AGSL).also {
                runtimeShader = it
            }
            val brush = shaderBrush ?: ShaderBrush(rs).also {
                shaderBrush = it
            }
            rs to brush
        }
    }

    fun ensureWallpaperBound(
        rs: RuntimeShader,
        blurredBmp: Bitmap,
        sharpBmp: Bitmap,
        screenW: Int,
        screenH: Int
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (boundBlurredBmp === blurredBmp &&
            boundSharpBmp === sharpBmp &&
            boundScreenW == screenW &&
            boundScreenH == screenH
        ) {
            return
        }
        val blurShader = BitmapShader(blurredBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(
                    screenW.toFloat() / blurredBmp.width.toFloat().coerceAtLeast(1f),
                    screenH.toFloat() / blurredBmp.height.toFloat().coerceAtLeast(1f)
                )
            })
        }
        val sharpShader = BitmapShader(sharpBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(
                    screenW.toFloat() / sharpBmp.width.toFloat().coerceAtLeast(1f),
                    screenH.toFloat() / sharpBmp.height.toFloat().coerceAtLeast(1f)
                )
            })
        }
        rs.setInputShader("blurredBg", blurShader)
        rs.setInputShader("sharpBg", sharpShader)
        boundBlurredBmp = blurredBmp
        boundSharpBmp = sharpBmp
        boundScreenW = screenW
        boundScreenH = screenH
    }
}

internal fun prewarmLiquidGlassShader() {
    SharedLiquidGlassShader.getOrCreate()
}

private fun DrawScope.drawLiquidGlassAgsl(
    blurredBmp: Bitmap,
    sharpBmp: Bitmap,
    state: BlurredWallpaperState,
    posX: Float,
    posY: Float,
    radii: CornerRadiiPx,
    lightDirX: Float,
    lightDirY: Float,
    isDarkTheme: Boolean,
    @Suppress("UNUSED_PARAMETER") cache: LiquidGlassDrawCache?
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    if (blurredBmp.isRecycled || sharpBmp.isRecycled) return false
    val w = size.width
    val h = size.height
    if (w < 2f || h < 2f) return false

    val (rs, brush) = SharedLiquidGlassShader.getOrCreate() ?: return false
    SharedLiquidGlassShader.ensureWallpaperBound(
        rs = rs,
        blurredBmp = blurredBmp,
        sharpBmp = sharpBmp,
        screenW = state.screenWidthPx,
        screenH = state.screenHeightPx
    )

    // Proportional bevel & optical thickness so both small pills and large cards refract cleanly
    val minSide = min(w, h)
    val bevelPx = min(30.dp.toPx(), minSide * 0.42f).coerceAtLeast(12f)
    val thicknessPx = min(46.dp.toPx(), minSide * 0.52f).coerceAtLeast(18f)

    rs.apply {
        setFloatUniform("uSize", w, h)
        setFloatUniform("uPos", posX, posY)
        setFloatUniform("uRadii", radii.topRight, radii.bottomRight, radii.topLeft, radii.bottomLeft)
        setFloatUniform("uLightDir", lightDirX, lightDirY)
        setFloatUniform("uBevelPx", bevelPx)
        setFloatUniform("uThicknessPx", thicknessPx)
        setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)
        setFloatUniform("uFrosted", if (state.frostedGlass) 1f else 0f)
        setFloatUniform(
            "uDimColor",
            state.dimColor.red,
            state.dimColor.green,
            state.dimColor.blue,
            state.dimColor.alpha
        )
    }

    drawRect(brush = brush)
    return true
}

private fun DrawScope.drawLiquidGlassCanvasFallback(
    blurredBmp: Bitmap,
    sharpBmp: Bitmap,
    state: BlurredWallpaperState,
    radii: CornerRadiiPx,
    posX: Float,
    posY: Float,
    lightDirX: Float,
    lightDirY: Float,
    isDarkTheme: Boolean
) {
    val native = drawContext.canvas.nativeCanvas
    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    val saveMain = native.save()
    try {
        val scaleX = state.screenWidthPx.toFloat() / blurredBmp.width.toFloat().coerceAtLeast(1f)
        val scaleY = state.screenHeightPx.toFloat() / blurredBmp.height.toFloat().coerceAtLeast(1f)
        native.translate(-posX, -posY)
        native.scale(scaleX, scaleY)
        native.drawBitmap(blurredBmp, 0f, 0f, paint)
    } finally {
        native.restoreToCount(saveMain)
    }

    val bevelPx = min(14.dp.toPx(), min(size.width, size.height) * 0.24f)
    val outerPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                topLeftCornerRadius = CornerRadius(radii.topLeft, radii.topLeft),
                topRightCornerRadius = CornerRadius(radii.topRight, radii.topRight),
                bottomRightCornerRadius = CornerRadius(radii.bottomRight, radii.bottomRight),
                bottomLeftCornerRadius = CornerRadius(radii.bottomLeft, radii.bottomLeft)
            )
        )
    }
    val innerPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = bevelPx,
                top = bevelPx,
                right = (size.width - bevelPx).coerceAtLeast(bevelPx),
                bottom = (size.height - bevelPx).coerceAtLeast(bevelPx),
                topLeftCornerRadius = CornerRadius((radii.topLeft - bevelPx).coerceAtLeast(0f)),
                topRightCornerRadius = CornerRadius((radii.topRight - bevelPx).coerceAtLeast(0f)),
                bottomRightCornerRadius = CornerRadius((radii.bottomRight - bevelPx).coerceAtLeast(0f)),
                bottomLeftCornerRadius = CornerRadius((radii.bottomLeft - bevelPx).coerceAtLeast(0f))
            )
        )
    }
    val rimRing = Path().apply { op(outerPath, innerPath, PathOperation.Difference) }

    // Frosted glass is diffuse everywhere: don't overlay the crisp refracted layer.
    if (!state.frostedGlass) {
        val saveRim = native.save()
        try {
            drawContext.canvas.clipPath(rimRing)
            val lensZoom = 1.08f
            val scaleX = state.screenWidthPx.toFloat() / sharpBmp.width.toFloat().coerceAtLeast(1f)
            val scaleY = state.screenHeightPx.toFloat() / sharpBmp.height.toFloat().coerceAtLeast(1f)
            native.translate(size.width * 0.5f, size.height * 0.5f)
            native.scale(lensZoom, lensZoom)
            native.translate(-size.width * 0.5f - posX, -size.height * 0.5f - posY)
            native.scale(scaleX, scaleY)
            paint.alpha = 200
            native.drawBitmap(sharpBmp, 0f, 0f, paint)
        } finally {
            native.restoreToCount(saveRim)
        }
    }

    if (state.dimColor.alpha > 0f) {
        drawRect(state.dimColor.copy(alpha = state.dimColor.alpha * 0.45f))
    }

    val start = Offset(
        size.width * (0.5f - lightDirX * 0.6f),
        size.height * (0.5f - lightDirY * 0.6f)
    )
    val end = Offset(
        size.width * (0.5f + lightDirX * 0.6f),
        size.height * (0.5f + lightDirY * 0.6f)
    )
    // Frosted rim is a soft diffuse highlight, not a glossy crystal line.
    val rimScale = if (state.frostedGlass) 0.55f else 1f
    val rimBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = (if (isDarkTheme) 0.72f else 0.90f) * rimScale),
            0.28f to Color.White.copy(alpha = (if (isDarkTheme) 0.16f else 0.28f) * rimScale),
            0.72f to Color.White.copy(alpha = (if (isDarkTheme) 0.06f else 0.12f) * rimScale),
            1.0f to Color.White.copy(alpha = (if (isDarkTheme) 0.38f else 0.52f) * rimScale)
        ),
        start = start,
        end = end
    )
    drawPath(
        path = outerPath,
        brush = rimBrush,
        style = Stroke(width = if (state.frostedGlass) 1.1.dp.toPx() else 1.6.dp.toPx())
    )
}
