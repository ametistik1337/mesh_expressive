package ru.mesh.expressive.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon

import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class BlurredWallpaperState(
    val bitmap: ImageBitmap? = null,
    val androidBitmap: Bitmap? = null,
    val sharpAndroidBitmap: Bitmap? = null,
    val dimColor: Color = Color.Transparent,
    val screenWidthPx: Int = 1,
    val screenHeightPx: Int = 1,
    val isDarkTheme: Boolean = true,
    val liquidGlass: Boolean = false,
    val frostedGlass: Boolean = false
)

val LocalBlurredWallpaper = compositionLocalOf { BlurredWallpaperState() }

val LocalInsideBlurredContainer = compositionLocalOf { false }

class LiveBackdropBlurState {
    var contentNode: Any? = null
    var blurredNode: Any? = null
    var sourcePosInRoot: Offset = Offset.Zero
    var blurRadiusPx: Float = 0f
}

val LocalLiveBackdropBlur = compositionLocalOf<LiveBackdropBlurState?> { null }

@Composable
fun rememberLiveBackdropBlurState(blurRadiusDp: Float): LiveBackdropBlurState? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurRadiusDp <= 0.5f) {
        return null
    }
    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadiusDp.dp.toPx() }.coerceIn(1f, 80f)
    val state = remember {
        LiveBackdropBlurState().apply {
            contentNode = RenderNode("liveBackdropContent")
            blurredNode = RenderNode("liveBackdropBlurred")
        }
    }
    state.blurRadiusPx = radiusPx
    (state.blurredNode as? RenderNode)?.setRenderEffect(
        RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    )
    return state
}

fun Modifier.liveBackdropSource(state: LiveBackdropBlurState?): Modifier = composed {
    if (state == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@composed this
    this
        .onGloballyPositioned { coords ->
            state.sourcePosInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            val cNode = state.contentNode as? RenderNode
            val bNode = state.blurredNode as? RenderNode
            if (cNode == null || bNode == null) {
                drawContent()
                return@drawWithContent
            }
            val w = size.width.roundToInt().coerceAtLeast(1)
            val h = size.height.roundToInt().coerceAtLeast(1)
            cNode.setPosition(0, 0, w, h)
            val recCanvas = cNode.beginRecording(w, h)
            val composeRecCanvas = androidx.compose.ui.graphics.Canvas(recCanvas)
            val prevCanvas = drawContext.canvas
            drawContext.canvas = composeRecCanvas
            try {
                drawContent()
            } finally {
                drawContext.canvas = prevCanvas
                cNode.endRecording()
            }
            bNode.setPosition(0, 0, w, h)
            val bCanvas = bNode.beginRecording(w, h)
            try {
                bCanvas.drawRenderNode(cNode)
            } finally {
                bNode.endRecording()
            }
            drawContext.canvas.nativeCanvas.drawRenderNode(cNode)
        }
}

fun Modifier.liveDockBackdropBlur(shape: Shape): Modifier = composed {
    val liveState = LocalLiveBackdropBlur.current
    val wpState = LocalBlurredWallpaper.current
    if (wpState.liquidGlass && wpState.androidBitmap != null) {
        var posX by remember { mutableFloatStateOf(0f) }
        var posY by remember { mutableFloatStateOf(0f) }
        val glassCache = remember { LiquidGlassDrawCache() }
        return@composed this
            .onPlaced { coords ->
                val p = coords.positionInRoot()
                if (posX != p.x) posX = p.x
                if (posY != p.y) posY = p.y
            }
            .clip(shape)
            .drawBehind {
                drawLiquidGlassBackdrop(
                    state = wpState,
                    shape = shape,
                    posX = posX,
                    posY = posY,
                    isDarkTheme = wpState.isDarkTheme,
                    cache = glassCache
                )
            }
    }
    val base = this.cardBackdropBlur(shape)
    if (liveState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        var posInRoot by remember { mutableStateOf(Offset.Zero) }
        return@composed base
            .onGloballyPositioned { coords ->
                posInRoot = coords.positionInRoot()
            }
            .clip(shape)
            .drawBehind {
                val bNode = liveState.blurredNode as? RenderNode ?: return@drawBehind
                val nc = drawContext.canvas.nativeCanvas
                if (nc.isHardwareAccelerated) {
                    nc.save()
                    nc.translate(
                        liveState.sourcePosInRoot.x - posInRoot.x,
                        liveState.sourcePosInRoot.y - posInRoot.y
                    )
                    nc.drawRenderNode(bNode)
                    nc.restore()
                }
            }
    }
    base
}

@Composable
fun rememberBlurredWallpaperState(
    wallpaperPath: String?,
    dimAlpha: Float,
    blurRadius: Float,
    isDarkTheme: Boolean,
    targetWidthPx: Int = 0,
    targetHeightPx: Int = 0,
    liquidGlass: Boolean = false,
    frostedGlass: Boolean = false
): BlurredWallpaperState {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    val screenW = (if (targetWidthPx > 0) targetWidthPx else dm.widthPixels).coerceAtLeast(1)
    val screenH = (if (targetHeightPx > 0) targetHeightPx else dm.heightPixels).coerceAtLeast(1)
    val glassActive = liquidGlass || frostedGlass
    // Frosted Glass темнее только в тёмной теме; светлую не трогаем.
    val effectiveDim = if (frostedGlass && isDarkTheme) maxOf(dimAlpha, 0.45f) else dimAlpha

    val scrimColor = if (isDarkTheme) {
        Color.Black.copy(alpha = effectiveDim.coerceIn(0f, 1f))
    } else {
        Color.White.copy(alpha = (effectiveDim * 0.85f).coerceIn(0f, 1f))
    }

    var blurredAndroidBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sharpAndroidBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blurredBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(wallpaperPath, blurRadius, screenW, screenH, liquidGlass, frostedGlass) {
        if (wallpaperPath.isNullOrBlank() || (!glassActive && blurRadius <= 0.5f)) {
            blurredAndroidBitmap = null
            sharpAndroidBitmap = null
            blurredBitmap = null
            return@LaunchedEffect
        }
        val file = File(wallpaperPath)
        if (!file.exists()) {
            blurredAndroidBitmap = null
            sharpAndroidBitmap = null
            blurredBitmap = null
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.Default) {
            runCatching {
                val maxSide = max(screenW, screenH).coerceAtLeast(1)
                val scale = min(0.5f, 1080f / maxSide)
                val targetW = (screenW * scale).roundToInt().coerceAtLeast(64)
                val targetH = (screenH * scale).roundToInt().coerceAtLeast(64)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / (sample * 2) >= targetW && opts.outHeight / (sample * 2) >= targetH) {
                    sample *= 2
                }
                val decOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = BitmapFactory.decodeFile(file.absolutePath, decOpts) ?: return@runCatching null
                val exifRot = runCatching {
                    when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
                val oriented = if (exifRot != 0f) {
                    val rotM = Matrix().apply { postRotate(exifRot) }
                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, rotM, true)
                    if (rotated !== raw) raw.recycle()
                    rotated
                } else {
                    raw
                }
                val cropRatio = max(targetW.toFloat() / oriented.width, targetH.toFloat() / oriented.height)
                val drawW = oriented.width * cropRatio
                val drawH = oriented.height * cropRatio
                val dx = (targetW - drawW) * 0.5f
                val dy = (targetH - drawH) * 0.5f
                val cropped = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(cropped)
                val cropMatrix = Matrix().apply {
                    postScale(cropRatio, cropRatio)
                    postTranslate(dx, dy)
                }
                canvas.drawBitmap(oriented, cropMatrix, Paint(Paint.FILTER_BITMAP_FLAG))
                oriented.recycle()
                val sharp = if (glassActive) {
                    prewarmLiquidGlassShader()
                    cropped.copy(Bitmap.Config.ARGB_8888, false)
                } else null
                val r = when {
                    // Frosted Glass: заметно более плотное размытие, чем у Liquid Glass.
                    frostedGlass -> 18
                    liquidGlass -> 6
                    else -> (blurRadius * (scale * 2.4f)).roundToInt().coerceIn(1, 35)
                }
                stackBlurInPlace(cropped, r)
                cropped to sharp
            }.getOrNull()
        }
        blurredAndroidBitmap = result?.first
        sharpAndroidBitmap = result?.second
        blurredBitmap = result?.first?.asImageBitmap()
    }

    return remember(
        blurredBitmap,
        blurredAndroidBitmap,
        sharpAndroidBitmap,
        scrimColor,
        screenW,
        screenH,
        isDarkTheme,
        glassActive,
        frostedGlass
    ) {
        BlurredWallpaperState(
            bitmap = blurredBitmap,
            androidBitmap = blurredAndroidBitmap,
            sharpAndroidBitmap = sharpAndroidBitmap,
            dimColor = scrimColor,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            isDarkTheme = isDarkTheme,
            liquidGlass = glassActive,
            frostedGlass = frostedGlass
        )
    }
}

private val backdropBitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

fun Modifier.cardBackdropBlur(
    shape: Shape,
    extraOffsetY: () -> Float = { 0f }
): Modifier = composed {
    val state = LocalBlurredWallpaper.current
    val bmp = state.androidBitmap ?: return@composed this
    var posX by remember { mutableFloatStateOf(0f) }
    var posY by remember { mutableFloatStateOf(0f) }
    val glassCache = remember { LiquidGlassDrawCache() }
    this
        .onPlaced { coords ->
            val p = coords.positionInRoot()
            if (posX != p.x) posX = p.x
            if (posY != p.y) posY = p.y
        }
        .clip(shape)
        .drawBehind {
            val yTop = posY + extraOffsetY()
            if (yTop + size.height < -32f || yTop > state.screenHeightPx + 32f) {
                return@drawBehind
            }
            if (state.liquidGlass) {
                drawLiquidGlassBackdrop(
                    state = state,
                    shape = shape,
                    posX = posX,
                    posY = yTop,
                    isDarkTheme = state.isDarkTheme,
                    cache = glassCache
                )
                return@drawBehind
            }
            val native = drawContext.canvas.nativeCanvas
            val saveCount = native.save()
            try {
                val scaleX = state.screenWidthPx.toFloat() / bmp.width.toFloat().coerceAtLeast(1f)
                val scaleY = state.screenHeightPx.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                native.translate(-posX, -(posY + extraOffsetY()))
                native.scale(scaleX, scaleY)
                native.drawBitmap(bmp, 0f, 0f, backdropBitmapPaint)
            } finally {
                native.restoreToCount(saveCount)
            }
            if (state.dimColor.alpha > 0f) {
                drawRect(state.dimColor)
            }
        }
}

/**
 * Фон дока. В стеклянных темах под полупрозрачной панелью показываем размытое
 * живое содержимое экрана, а не картинку обоев. Без стекла сохраняем прежний
 * размытый обойный фон, чтобы прозрачность дока выглядела как раньше.
 */
fun Modifier.glassDockBackdrop(shape: Shape): Modifier = composed {
    val wpState = LocalBlurredWallpaper.current
    if (!wpState.liquidGlass) {
        return@composed this.cardBackdropBlur(shape)
    }
    val liveState = LocalLiveBackdropBlur.current
    if (liveState == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return@composed this
    }
    var posInRoot by remember { mutableStateOf(Offset.Zero) }
    this
        .onGloballyPositioned { coords ->
            posInRoot = coords.positionInRoot()
        }
        .clip(shape)
        .drawBehind {
            val bNode = liveState.blurredNode as? RenderNode ?: return@drawBehind
            val nc = drawContext.canvas.nativeCanvas
            if (nc.isHardwareAccelerated) {
                nc.save()
                nc.translate(
                    liveState.sourcePosInRoot.x - posInRoot.x,
                    liveState.sourcePosInRoot.y - posInRoot.y
                )
                nc.drawRenderNode(bNode)
                nc.restore()
            }
        }
}

internal fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)
    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1
    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(max(w, h))
    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum)
    for (i in dv.indices) dv[i] = i / divsum

    var yw = 0
    var yi = 0
    val stack = Array(div) { IntArray(3) }
    val r1 = radius + 1

    for (y in 0 until h) {
        var rsum = 0; var gsum = 0; var bsum = 0
        var routsum = 0; var goutsum = 0; var boutsum = 0
        var rinsum = 0; var ginsum = 0; var binsum = 0
        for (i in -radius..radius) {
            val p = pix[yi + min(wm, max(i, 0))]
            val sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            val rbs = r1 - kotlin.math.abs(i)
            rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
            if (i > 0) { rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2] }
            else { routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2] }
        }
        var stackpointer = radius
        for (x in 0 until w) {
            r[yi] = dv[rsum]; g[yi] = dv[gsum]; b[yi] = dv[bsum]
            rsum -= routsum; gsum -= goutsum; bsum -= boutsum
            val stackstart = stackpointer - radius + div
            val sir = stack[stackstart % div]
            routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
            if (y == 0) vmin[x] = min(x + radius + 1, wm)
            val p = pix[yw + vmin[x]]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
            rsum += rinsum; gsum += ginsum; bsum += binsum
            stackpointer = (stackpointer + 1) % div
            val sir2 = stack[stackpointer % div]
            routsum += sir2[0]; goutsum += sir2[1]; boutsum += sir2[2]
            rinsum -= sir2[0]; ginsum -= sir2[1]; binsum -= sir2[2]
            yi++
        }
        yw += w
    }
    for (x in 0 until w) {
        var rsum = 0; var gsum = 0; var bsum = 0
        var routsum = 0; var goutsum = 0; var boutsum = 0
        var rinsum = 0; var ginsum = 0; var binsum = 0
        var yp = -radius * w
        for (i in -radius..radius) {
            yi = max(0, yp) + x
            val sir = stack[i + radius]
            sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
            val rbs = r1 - kotlin.math.abs(i)
            rsum += r[yi] * rbs; gsum += g[yi] * rbs; bsum += b[yi] * rbs
            if (i > 0) { rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2] }
            else { routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2] }
            if (i < hm) yp += w
        }
        yi = x
        var stackpointer = radius
        for (y in 0 until h) {
            pix[yi] = (-0x1000000 and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
            rsum -= routsum; gsum -= goutsum; bsum -= boutsum
            val stackstart = stackpointer - radius + div
            val sir = stack[stackstart % div]
            routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
            if (x == 0) vmin[y] = min(y + r1, hm) * w
            val p = x + vmin[y]
            sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
            rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
            rsum += rinsum; gsum += ginsum; bsum += binsum
            stackpointer = (stackpointer + 1) % div
            val sir2 = stack[stackpointer]
            routsum += sir2[0]; goutsum += sir2[1]; boutsum += sir2[2]
            rinsum -= sir2[0]; ginsum -= sir2[1]; binsum -= sir2[2]
            yi += w
        }
    }
    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
}

@Composable
fun WallpaperBackground(
    wallpaperPath: String?,
    dimAlpha: Float,
    blurRadius: Float,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    if (wallpaperPath.isNullOrBlank()) return
    val file = remember(wallpaperPath) { File(wallpaperPath) }
    if (!file.exists()) return

    val context = LocalContext.current
    val imageModifier = Modifier.fillMaxSize()

    val scrimColor = if (isDarkTheme) {
        Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 1f))
    } else {
        Color.White.copy(alpha = (dimAlpha * 0.85f).coerceIn(0f, 1f))
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(file)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = imageModifier
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )
    }
}

@Composable
fun WallpaperCropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (String) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var activeFrameW by remember { mutableFloatStateOf(0f) }
    var activeFrameH by remember { mutableFloatStateOf(0f) }
    val cropModes = remember { listOf("CROP" to "Обрезка", "STRETCH" to "Растянуть") }
    var selectedCropMode by remember { mutableStateOf(cropModes.first()) }

    LaunchedEffect(imageUri) {
        isLoading = true
        sourceBitmap = withContext(Dispatchers.IO) {
            decodeSampledBitmap(context, imageUri, maxDim = 3840)
        }
        scale = 1f
        offset = Offset.Zero
        isLoading = false
    }

    val screenAspect = remember(configuration) {
        val w = configuration.screenWidthDp.coerceAtLeast(1).toFloat()
        val h = configuration.screenHeightDp.coerceAtLeast(1).toFloat()
        w / h
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0E0E12)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Отмена",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Обрезка обоев",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        enabled = !isSaving && sourceBitmap != null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Сбросить",
                            tint = Color.White
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val maxW = constraints.maxWidth.toFloat()
                    val maxH = constraints.maxHeight.toFloat()
                    val frameW: Float
                    val frameH: Float
                    if (maxW / maxH > screenAspect) {
                        frameH = maxH
                        frameW = frameH * screenAspect
                    } else {
                        frameW = maxW
                        frameH = frameW / screenAspect
                    }

                    val frameWidthDp = with(density) { frameW.toDp() }
                    val frameHeightDp = with(density) { frameH.toDp() }
                    activeFrameW = frameW
                    activeFrameH = frameH
                    val bmp = sourceBitmap

                    if (isLoading) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else if (bmp == null) {
                        Text(
                            text = "Не удалось загрузить изображение",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    } else {
                        val bmpW = bmp.width.toFloat()
                        val bmpH = bmp.height.toFloat()
                        val baseScale = max(frameW / bmpW, frameH / bmpH)
                        val baseWidthDp = with(density) { (bmpW * baseScale).toDp() }
                        val baseHeightDp = with(density) { (bmpH * baseScale).toDp() }

                        fun clampOffset(candidate: Offset, targetScale: Float): Offset {
                            val maxPanX = ((bmpW * baseScale * targetScale) - frameW).coerceAtLeast(0f) / 2f
                            val maxPanY = ((bmpH * baseScale * targetScale) - frameH).coerceAtLeast(0f) / 2f
                            return Offset(
                                x = candidate.x.coerceIn(-maxPanX, maxPanX),
                                y = candidate.y.coerceIn(-maxPanY, maxPanY)
                            )
                        }

                        val isStretchMode = selectedCropMode.first == "STRETCH"
                        Box(
                            modifier = Modifier
                                .size(frameWidthDp, frameHeightDp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Black)
                                .then(
                                    if (!isStretchMode) {
                                        Modifier.pointerInput(bmp, frameW, frameH) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                                val newOffset = clampOffset(offset + pan, newScale)
                                                scale = newScale
                                                offset = newOffset
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isStretchMode) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .size(baseWidthDp, baseHeightDp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = offset.x
                                            translationY = offset.y
                                        }
                                )

                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val lineColor = Color.White.copy(alpha = 0.35f)
                                    val strokePx = 1.dp.toPx()
                                    val thirdW = size.width / 3f
                                    val thirdH = size.height / 3f

                                    for (i in 1..2) {
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(thirdW * i, 0f),
                                            end = Offset(thirdW * i, size.height),
                                            strokeWidth = strokePx
                                        )
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(0f, thirdH * i),
                                            end = Offset(size.width, thirdH * i),
                                            strokeWidth = strokePx
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(24.dp)
                                    )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    M3ConnectedButtonGroup(
                        items = cropModes,
                        selectedItem = selectedCropMode,
                        onItemSelected = { selectedCropMode = it },
                        label = { it.second },
                        showCheckmark = true,
                        scrollable = false
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Отмена",
                            color = Color.White
                        )
                    }

                    Button(
                        onClick = {
                            val bmp = sourceBitmap ?: return@Button
                            if (isSaving) return@Button
                            isSaving = true
                            val stretchMode = selectedCropMode.first == "STRETCH"
                            scope.launch {
                                val savedPath = withContext(Dispatchers.IO) {
                                    cropAndSaveWallpaper(
                                        context = context,
                                        bitmap = bmp,
                                        frameW = activeFrameW,
                                        frameH = activeFrameH,
                                        scale = scale,
                                        offset = offset,
                                        stretchToScreen = stretchMode
                                    )
                                }
                                isSaving = false
                                if (savedPath != null) {
                                    onCropped(savedPath)
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !isSaving && sourceBitmap != null,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Применить",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    } catch (_: Exception) {
        null
    }
}

private fun cropAndSaveWallpaper(
    context: Context,
    bitmap: Bitmap,
    frameW: Float,
    frameH: Float,
    scale: Float,
    offset: Offset,
    stretchToScreen: Boolean = false
): String? {
    return try {
        val safeFrameW = frameW.coerceAtLeast(1f)
        val safeFrameH = frameH.coerceAtLeast(1f)
        val finalBitmap = if (stretchToScreen) {
            val screenAspect = safeFrameW / safeFrameH
            val targetH = max(bitmap.height, 2160).coerceAtMost(3200)
            val targetW = (targetH * screenAspect).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            val bmpW = bitmap.width.toFloat()
            val bmpH = bitmap.height.toFloat()
            val baseScale = max(safeFrameW / bmpW, safeFrameH / bmpH)
            val effectiveScale = baseScale * scale

            val centerBmpX = bmpW / 2f - offset.x / effectiveScale
            val centerBmpY = bmpH / 2f - offset.y / effectiveScale
            val visBmpW = safeFrameW / effectiveScale
            val visBmpH = safeFrameH / effectiveScale

            val cropLeft = (centerBmpX - visBmpW / 2f).roundToInt().coerceIn(0, bitmap.width - 1)
            val cropTop = (centerBmpY - visBmpH / 2f).roundToInt().coerceIn(0, bitmap.height - 1)
            val cropW = visBmpW.roundToInt().coerceIn(1, bitmap.width - cropLeft)
            val cropH = visBmpH.roundToInt().coerceIn(1, bitmap.height - cropTop)

            Bitmap.createBitmap(bitmap, cropLeft, cropTop, cropW, cropH)
        }

        context.filesDir.listFiles { _, name ->
            name.startsWith("custom_wallpaper_") && (name.endsWith(".jpg") || name.endsWith(".png"))
        }?.forEach { oldFile ->
            oldFile.delete()
        }

        val outFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (finalBitmap != bitmap) {
            finalBitmap.recycle()
        }
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}
