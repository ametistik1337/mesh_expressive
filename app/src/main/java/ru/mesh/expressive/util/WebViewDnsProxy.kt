package ru.mesh.expressive.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import ru.mesh.expressive.MeshApplication
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Лёгкий локальный loopback CONNECT-прокси для обхода багов DNS (ERR_NAME_NOT_RESOLVED)
 * внутри Chromium WebView при включённом VPN / split tunneling.
 */
object WebViewDnsProxy {
    private val running = AtomicBoolean(false)
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var executor = Executors.newCachedThreadPool()

    fun enableIfSupported(context: Context): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            return false
        }
        val port = ensureStarted(context.applicationContext) ?: return false
        return runCatching {
            val cfg = ProxyConfig.Builder()
                .addProxyRule("127.0.0.1:$port")
                .addDirect()
                .build()
            ProxyController.getInstance().setProxyOverride(cfg, { it.run() }, {})
            RegionDiagnosticsLog.log("CDZ_WEBVIEW", "WebViewDnsProxy enabled on 127.0.0.1:$port")
            true
        }.getOrElse { e ->
            RegionDiagnosticsLog.log("CDZ_WEBVIEW", "ProxyController failed: ${e.message}")
            false
        }
    }

    fun disable() {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            runCatching {
                ProxyController.getInstance().clearProxyOverride({ it.run() }, {})
            }
        }
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    @Synchronized
    private fun ensureStarted(appContext: Context): Int? {
        val existing = serverSocket
        if (running.get() && existing != null && !existing.isClosed) {
            return existing.localPort
        }
        return runCatching {
            val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
            val ss = ServerSocket(0, 32, loopback)
            serverSocket = ss
            running.set(true)
            if (executor.isShutdown) {
                executor = Executors.newCachedThreadPool()
            }
            executor.execute {
                while (running.get() && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    executor.execute { handleClient(appContext, client) }
                }
            }
            ss.localPort
        }.getOrNull()
    }

    private fun handleClient(appContext: Context, client: Socket) {
        try {
            client.soTimeout = 30_000
            val input = BufferedInputStream(client.getInputStream())
            val out = client.getOutputStream()
            val headerBytes = readHeaders(input)
            if (headerBytes.isEmpty()) {
                client.close()
                return
            }
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val firstLine = headerText.lineSequence().firstOrNull().orEmpty()
            val parts = firstLine.split(' ')
            if (parts.size < 2) {
                client.close()
                return
            }
            val method = parts[0].uppercase()
            val target = parts[1]

            if (method == "CONNECT") {
                val hostPort = target.split(':')
                val host = hostPort[0]
                val port = hostPort.getOrNull(1)?.toIntOrNull() ?: 443
                val upstream = connectUpstream(appContext, host, port)
                if (upstream == null) {
                    out.write("HTTP/1.1 502 Bad Gateway\r\n\r\n".toByteArray())
                    out.flush()
                    client.close()
                    return
                }
                out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                out.flush()
                relayBidirectional(client, input, out, upstream)
            } else {
                val uri = java.net.URI(target)
                val host = uri.host ?: run {
                    client.close()
                    return
                }
                val port = if (uri.port > 0) uri.port else 80
                val upstream = connectUpstream(appContext, host, port)
                if (upstream == null) {
                    out.write("HTTP/1.1 502 Bad Gateway\r\n\r\n".toByteArray())
                    out.flush()
                    client.close()
                    return
                }
                val pathAndQuery = buildString {
                    append(uri.rawPath?.ifEmpty { "/" } ?: "/")
                    uri.rawQuery?.let { append('?').append(it) }
                }
                val rewritten = headerText.replaceFirst(firstLine, "$method $pathAndQuery ${parts.getOrElse(2) { "HTTP/1.1" }}")
                upstream.getOutputStream().apply {
                    write(rewritten.toByteArray(Charsets.ISO_8859_1))
                    flush()
                }
                relayBidirectional(client, input, out, upstream)
            }
        } catch (_: Exception) {
            runCatching { client.close() }
        }
    }

    private fun connectUpstream(appContext: Context, host: String, port: Int): Socket? {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net: Network? = cm?.let { MeshApplication.selectBestPhysicalNetwork(it) }
        val addrs = runCatching {
            net?.getAllByName(host)?.toList() ?: InetAddress.getAllByName(host).toList()
        }.getOrNull().orEmpty()
        for (addr in addrs) {
            val sock = runCatching {
                val s = net?.socketFactory?.createSocket() ?: Socket()
                s.connect(InetSocketAddress(addr, port), 10_000)
                s.soTimeout = 30_000
                s
            }.getOrNull()
            if (sock != null) return sock
        }
        return null
    }

    private fun readHeaders(input: InputStream): ByteArray {
        val buf = java.io.ByteArrayOutputStream()
        var state = 0
        while (buf.size() < 32_768) {
            val b = input.read()
            if (b == -1) break
            buf.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> break
                else -> 0
            }
        }
        return buf.toByteArray()
    }

    private fun relayBidirectional(
        client: Socket,
        clientIn: InputStream,
        clientOut: OutputStream,
        upstream: Socket
    ) {
        val upIn = upstream.getInputStream()
        val upOut = upstream.getOutputStream()
        val t1 = Thread {
            runCatching { copyStream(clientIn, upOut) }
            runCatching { upstream.shutdownOutput() }
        }
        t1.start()
        runCatching { copyStream(upIn, clientOut) }
        runCatching { client.shutdownOutput() }
        runCatching { t1.join(1500L) }
        runCatching { upstream.close() }
        runCatching { client.close() }
    }

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16_384)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            output.flush()
        }
    }
}
