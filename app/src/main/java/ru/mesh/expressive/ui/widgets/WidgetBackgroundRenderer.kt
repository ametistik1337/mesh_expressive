package ru.mesh.expressive.ui.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Generates high-DPI bitmaps for M3 Expressive Glance widget backgrounds and wavy/circular indicators.
 * Necessary because RemoteViews on minSdk 26 cannot clip arbitrary progress paths or wavy strokes directly.
 */
object WidgetBackgroundRenderer {

    /**
     * Renders a pill/rounded card background where the left portion acts as a live progress bar.
     * Supports a gentle M3 Expressive wavy leading edge when progress is between 0.04 and 0.96.
     */
    fun renderProgressBackgroundBitmap(
        widthPx: Int = 600,
        heightPx: Int = 180,
        cornerRadiusPx: Float = 48f,
        progress: Float,
        trackColor: Color,
        fillColor: Color,
        outlineColor: Color,
        wavyEdge: Boolean = true
    ): Bitmap {
        val w = widthPx.coerceAtLeast(64)
        val h = heightPx.coerceAtLeast(32)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Base track background
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = trackColor.toArgb()
        }
        canvas.drawRect(rect, trackPaint)

        // Progress fill
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillColor.toArgb()
            }
            val targetX = w * clamped
            if (wavyEdge && clamped in 0.04f..0.96f) {
                val wavePath = Path()
                val amp = min(10f, w * 0.018f)
                val waves = 2.5f
                wavePath.moveTo(0f, 0f)
                wavePath.lineTo(targetX, 0f)
                val steps = 40
                for (i in 0..steps) {
                    val y = (i.toFloat() / steps) * h
                    val waveX = targetX + sin((i.toFloat() / steps) * 2.0 * PI * waves).toFloat() * amp
                    wavePath.lineTo(waveX.coerceIn(0f, w.toFloat()), y)
                }
                wavePath.lineTo(0f, h.toFloat())
                wavePath.close()
                canvas.drawPath(wavePath, fillPaint)
            } else {
                canvas.drawRect(0f, 0f, targetX, h.toFloat(), fillPaint)
            }
        }
        canvas.restore()

        // Subtle 1.5px tonal border for crisp M3 separation on any wallpaper
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = outlineColor.copy(alpha = 0.22f).toArgb()
        }
        val insetRect = RectF(1f, 1f, w - 1f, h - 1f)
        canvas.drawRoundRect(insetRect, cornerRadiusPx, cornerRadiusPx, borderPaint)

        return bitmap
    }

    /**
     * Renders an M3 Expressive wavy horizontal progress bar.
     */
    fun renderWavyProgressBitmap(
        widthPx: Int = 520,
        heightPx: Int = 32,
        progress: Float,
        trackColor: Color,
        indicatorColor: Color
    ): Bitmap {
        val w = widthPx.coerceAtLeast(80)
        val h = heightPx.coerceAtLeast(20)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cy = h / 2f
        val stroke = (h * 0.22f).coerceIn(5f, 10f)
        val pad = stroke

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = trackColor.toArgb()
        }

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = indicatorColor.toArgb()
        }

        val clamped = progress.coerceIn(0f, 1f)
        val activeEndX = pad + (w - 2 * pad) * clamped

        // Unfilled track
        if (clamped < 0.98f) {
            val startTrackX = if (clamped <= 0.01f) pad else (activeEndX + stroke * 1.1f).coerceAtMost(w - pad)
            if (startTrackX < w - pad) {
                canvas.drawLine(startTrackX, cy, w - pad, cy, trackPaint)
            }
        }

        // Filled wavy path
        if (clamped > 0.01f) {
            val amp = (h * 0.24f).coerceAtLeast(3f)
            val wavelength = 36f
            val path = Path()
            val span = (activeEndX - pad).coerceAtLeast(1f)
            val steps = (span / 3f).toInt().coerceIn(8, 200)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = pad + span * t
                val y = cy + sin((x - pad) / wavelength * 2.0 * PI).toFloat() * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, activePaint)
        }

        return bitmap
    }

    /**
     * Renders a circular ring progress indicator (used in Countdown & Attendance widgets).
     */
    fun renderCircularProgressBitmap(
        sizePx: Int = 140,
        progress: Float,
        trackColor: Color,
        indicatorColor: Color
    ): Bitmap {
        val s = sizePx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val stroke = (s * 0.11f).coerceIn(6f, 16f)
        val inset = stroke / 2f + 2f
        val arcRect = RectF(inset, inset, s - inset, s - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = trackColor.toArgb()
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = indicatorColor.toArgb()
            }
            canvas.drawArc(arcRect, -90f, 360f * clamped, false, activePaint)
        }

        return bitmap
    }

    /**
     * Renders a subtle 7-sided M3 scalloped cookie badge for rare gamification/rank highlights.
     */
    fun renderScallopedBadgeBitmap(
        sizePx: Int = 96,
        fillColor: Color
    ): Bitmap {
        val s = sizePx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = s / 2f
        val cy = s / 2f
        val maxR = s / 2f - 2f
        val amp = maxR * 0.09f
        val baseR = maxR - amp
        val points = 7

        val path = Path()
        val steps = 100
        val dTheta = (2.0 * PI) / steps
        val startTheta = -PI / 2.0
        for (i in 0 until steps) {
            val theta = startTheta + i * dTheta
            val r = (baseR + amp * cos(points * (theta - startTheta))).toFloat()
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor.toArgb()
        }
        canvas.drawPath(path, paint)
        return bitmap
    }

    /**
     * Renders an M3 Expressive card with independent corner radii (for Bento 2x2 and Segmented Lists).
     */
    fun renderAsymmetricCardBitmap(
        widthPx: Int = 360,
        heightPx: Int = 100,
        fillColor: Color,
        topLeftPx: Float,
        topRightPx: Float,
        bottomRightPx: Float,
        bottomLeftPx: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(32)
        val h = heightPx.coerceAtLeast(24)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radii = floatArrayOf(
            topLeftPx, topLeftPx,
            topRightPx, topRightPx,
            bottomRightPx, bottomRightPx,
            bottomLeftPx, bottomLeftPx
        )
        val path = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radii, Path.Direction.CW)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor.toArgb()
        }
        canvas.drawPath(path, paint)
        return bitmap
    }

    data class RenderedTextBitmap(
        val bitmap: Bitmap,
        val widthDp: Float,
        val heightDp: Float
    )

    private val widgetTypefaceCache = mutableMapOf<String, Typeface>()

    fun invalidateTypefaceCache(fontId: String) {
        widgetTypefaceCache.remove(fontId)
    }

    fun renderWidgetTextBitmap(
        context: Context,
        text: String,
        fontId: String,
        fontScale: Float,
        fontWeightDelta: Int,
        baseSp: Float,
        baseWeight: Int,
        color: Color,
        maxWidthDp: Float = 240f
    ): RenderedTextBitmap {
        val densityScale = 2.5f
        val safeSp = (baseSp * fontScale.coerceIn(0.85f, 1.25f)).coerceIn(8f, 44f)
        val targetWeight = (baseWeight + fontWeightDelta).coerceIn(100, 900)
        val baseTf = widgetTypefaceCache.getOrPut(fontId) {
            ru.mesh.expressive.ui.theme.typefaceForId(context, fontId) ?: Typeface.DEFAULT
        }
        val resolvedTf = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(baseTf, targetWeight, false)
        } else {
            baseTf
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            textSize = safeSp * densityScale
            typeface = resolvedTf
            isSubpixelText = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && fontId != ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM) {
                runCatching { fontVariationSettings = "'wght' $targetWeight" }
            }
        }
        val maxPx = (maxWidthDp * densityScale).coerceAtLeast(32f)
        val safeText = TextUtils.ellipsize(text, paint, maxPx, TextUtils.TruncateAt.END).toString()
        val measuredW = paint.measureText(safeText).coerceAtLeast(4f)
        val fm = paint.fontMetrics
        val textH = (fm.descent - fm.ascent).coerceAtLeast(8f)
        val wPx = (measuredW + 4f).toInt().coerceIn(8, 1200)
        val hPx = (textH + 4f).toInt().coerceIn(8, 400)
        val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawText(safeText, 2f, -fm.ascent + 2f, paint)
        return RenderedTextBitmap(
            bitmap = bitmap,
            widthDp = wPx / densityScale,
            heightDp = hPx / densityScale
        )
    }
}
