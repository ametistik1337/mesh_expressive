package ru.mesh.expressive.feature.cdz

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private object CdzAudioController {
    private var player: MediaPlayer? = null
    var activeKey by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(0)

    fun toggle(file: File, key: String): Boolean {
        if (activeKey == key && player != null) {
            val mp = player ?: return false
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                mp.start()
                isPlaying = true
            }
            return true
        }
        stop()
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    this@CdzAudioController.isPlaying = false
                    this@CdzAudioController.positionMs = 0
                }
                start()
            }
            player = mp
            activeKey = key
            durationMs = mp.duration.coerceAtLeast(0)
            positionMs = 0
            isPlaying = true
            true
        }.getOrElse {
            stop()
            false
        }
    }

    fun updateProgress() {
        val mp = player ?: return
        if (isPlaying) {
            positionMs = runCatching { mp.currentPosition }.getOrDefault(positionMs)
        }
    }

    fun stopIfOwned(key: String) {
        if (activeKey == key) stop()
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        activeKey = null
        isPlaying = false
        positionMs = 0
        durationMs = 0
    }
}

@Composable
internal fun CdzAtomicAudio(
    block: JSONObject,
    modifier: Modifier = Modifier,
    fallbackTitle: String = "",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val blockKey = remember(block) {
        cdzMediaIdCandidates(block).firstOrNull()
            ?: cdzDirectAudioUrl(block).ifBlank { block.toString().hashCode().toString() }
    }
    val title = block.optString("description")
        .ifBlank { block.optString("title") }
        .ifBlank { fallbackTitle }
        .trim()
        .ifBlank { "Аудиофайл" }

    var loading by remember(blockKey) { mutableStateOf(false) }
    var failed by remember(blockKey) { mutableStateOf(false) }
    var cachedFile by remember(blockKey) { mutableStateOf<File?>(null) }

    val isActive = CdzAudioController.activeKey == blockKey
    val isPlaying = isActive && CdzAudioController.isPlaying
    val duration = if (isActive) CdzAudioController.durationMs else 0
    val position = if (isActive) CdzAudioController.positionMs else 0

    LaunchedEffect(isActive, isPlaying) {
        while (isActive && isPlaying) {
            CdzAudioController.updateProgress()
            delay(200L)
        }
    }

    DisposableEffect(blockKey) {
        onDispose { CdzAudioController.stopIfOwned(blockKey) }
    }

    fun handlePlayClick() {
        if (loading) return
        val existing = cachedFile
        if (existing != null && existing.exists() && existing.length() > 0L) {
            if (!CdzAudioController.toggle(existing, blockKey)) failed = true
            return
        }
        loading = true
        failed = false
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                resolveAndDownloadAudio(context.applicationContext, block, blockKey)
            }
            loading = false
            if (file != null) {
                cachedFile = file
                if (!CdzAudioController.toggle(file, blockKey)) failed = true
            } else {
                failed = true
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(
                        onClickLabel = if (isPlaying) "Пауза" else "Воспроизвести",
                        onClick = ::handlePlayClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    loading -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    isPlaying -> Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Пауза",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Воспроизвести",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isActive && duration > 0) {
                        Text(
                            text = "${formatAudioMs(position)} / ${formatAudioMs(duration)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    } else if (failed) {
                        Text(
                            text = "Ошибка",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                if (isActive && duration > 0) {
                    LinearProgressIndicator(
                        progress = { (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun formatAudioMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

private fun resolveAndDownloadAudio(context: Context, block: JSONObject, key: String): File? {
    val dir = File(context.cacheDir, "cdz_audio").apply { mkdirs() }
    val hash = MessageDigest.getInstance("SHA-256")
        .digest(key.toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(24)
    val outFile = File(dir, "$hash.audio")
    if (outFile.exists() && outFile.length() > 0L) return outFile

    val direct = cdzDirectAudioUrl(block)
    val url = if (direct.isNotBlank()) {
        direct
    } else {
        cdzMediaIdCandidates(block).firstNotNullOfOrNull { id ->
            fetchMaterialAudioUrl(id)
        }.orEmpty()
    }
    if (url.isBlank()) return null

    return runCatching {
        val conn = openCdzConnection(url)
        val status = conn.responseCode
        val contentType = conn.contentType.orEmpty().lowercase()
        if (status !in 200..299 || contentType.startsWith("text/html")) {
            conn.disconnect()
            return@runCatching null
        }
        val tmp = File(dir, "$hash.tmp")
        conn.inputStream.use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
        }
        conn.disconnect()
        if (tmp.length() > 0L && tmp.renameTo(outFile)) outFile else null
    }.getOrNull()
}

private fun fetchMaterialAudioUrl(materialId: String): String? {
    val metaUrl = "https://uchebnik.mos.ru/cms/api/v5/materials/$materialId"
    return runCatching {
        val conn = openCdzConnection(metaUrl)
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return@runCatching null
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        cdzAudioUrlFromMetadata(JSONObject(body))
    }.getOrNull()
}

private fun openCdzConnection(url: String): HttpURLConnection {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10_000
    conn.readTimeout = 25_000
    conn.instanceFollowRedirects = true
    conn.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/147.0 Mobile Safari/537.36"
    )
    conn.setRequestProperty("Referer", "https://uchebnik.mos.ru/")
    CookieManager.getInstance().getCookie(url)
        ?.takeIf { it.isNotBlank() }
        ?.let { cookies -> conn.setRequestProperty("Cookie", cookies) }
    return conn
}
