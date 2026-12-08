package ru.mesh.expressive.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import ru.mesh.expressive.BuildConfig

/**
 * Встроенный официальный кабинет Обркарты.
 *
 * Позволяет войти по номеру телефона, посмотреть баланс, историю операций и
 * пополнить карту, не покидая приложение. Платёжные данные вводятся на
 * защищённой странице Обркарты и приложением не сохраняются.
 *
 * После входа официальный сайт сохраняет пару token/deviceId в localStorage.
 * [onSessionCaptured] получает её, чтобы карточка «Обркарты» могла показать
 * ребёнка, номер карты и баланс без повторного открытия WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObrkartaCabinetDialog(
    url: String,
    onDismiss: () -> Unit,
    onSessionCaptured: ((token: String, deviceId: String) -> Unit)? = null
) {
    val uriHandler = LocalUriHandler.current
    // При включённых обоях тема делает surface/background прозрачными, и под
    // верхней панелью диалога просвечивает дневник. Берём непрозрачный цвет.
    val chromeColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f)
    val latestOnSessionCaptured by rememberUpdatedState(onSessionCaptured)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("Обркарта") }
    var currentUrl by remember(url) { mutableStateOf(url) }

    DisposableEffect(Unit) {
        onDispose {
            val webView = webViewRef
            webViewRef = null
            runCatching {
                webView?.stopLoading()
                (webView?.parent as? android.view.ViewGroup)?.removeView(webView)
                webView?.destroy()
            }
        }
    }

    // После входа страница обновляется без onPageFinished (SPA), поэтому
    // периодически проверяем localStorage, пока кабинет открыт.
    LaunchedEffect(webViewRef) {
        val webView = webViewRef ?: return@LaunchedEffect
        while (true) {
            delay(1_500)
            runCatching {
                webView.evaluateJavascript(OBRKARTA_MOBILE_FIT_JS, null)
                webView.evaluateJavascript(OBRKARTA_CAPTURE_JS, null)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler {
            val webView = webViewRef
            if (webView != null && webView.canGoBack()) {
                webView.goBack()
            } else {
                onDismiss()
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = chromeColor,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = pageTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                            }
                        },
                        actions = {
                            IconButton(onClick = { webViewRef?.reload() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить")
                            }
                            IconButton(onClick = { uriHandler.openUri(currentUrl) }) {
                                Icon(
                                    Icons.Rounded.OpenInBrowser,
                                    contentDescription = "Открыть в браузере"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = chromeColor
                        )
                    )
                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        ) { padding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                factory = { ctx ->
                    WebView(ctx).apply {
                        addJavascriptInterface(
                            ObrkartaSessionBridge(mainHandler) { token, deviceId ->
                                latestOnSessionCaptured?.invoke(token, deviceId)
                            },
                            "ObrkartaBridge"
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.userAgentString =
                            (settings.userAgentString ?: "") + " MeshExpressive/" + BuildConfig.VERSION_NAME

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: Bitmap?
                            ) {
                                progress = 5
                                if (url != null) currentUrl = url
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                runCatching {
                                    view?.evaluateJavascript(OBRKARTA_MOBILE_FIT_JS, null)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                progress = 100
                                if (url != null) currentUrl = url
                                val title = view?.title
                                if (!title.isNullOrBlank()) pageTitle = title
                                CookieManager.getInstance().flush()
                                runCatching {
                                    view?.evaluateJavascript(OBRKARTA_MOBILE_FIT_JS, null)
                                    view?.evaluateJavascript(OBRKARTA_CAPTURE_JS, null)
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url ?: return false
                                val scheme = target.scheme ?: return false
                                if (scheme == "http" || scheme == "https") return false
                                return runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                    true
                                }.getOrDefault(true)
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }

                        loadUrl(url)
                        webViewRef = this
                    }
                }
            )
        }
    }
}

/**
 * Сайт ЛК Обркарты — десктопный: на узком экране (`body { min-width: 768px }`)
 * форма входа и кабинет обрезаются по горизонтали, а часть меню уходит за
 * правый край. Снимаем min-width и, если страница всё равно шире экрана,
 * расширяем layout viewport до её естественной ширины — WebView сам
 * вписывает страницу в экран целиком.
 */
private const val OBRKARTA_MOBILE_FIT_JS = """
(function() {
  try {
    if (!document.getElementById('mesh-obrkarta-mobile-fit')) {
      var style = document.createElement('style');
      style.id = 'mesh-obrkarta-mobile-fit';
      style.textContent = 'body,#root{min-width:0 !important;}';
      (document.head || document.documentElement).appendChild(style);
    }
    var root = document.getElementById('root');
    var need = Math.max(
      document.documentElement ? document.documentElement.scrollWidth : 0,
      document.body ? document.body.scrollWidth : 0,
      root ? root.scrollWidth : 0
    );
    var viewport = Math.ceil(window.innerWidth);
    if (need > viewport + 8) {
      var meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement('meta');
        meta.setAttribute('name', 'viewport');
        (document.head || document.documentElement).appendChild(meta);
      }
      meta.setAttribute('content', 'width=' + Math.min(need, 1400));
      if (window.scrollX || window.scrollY) window.scrollTo(0, 0);
    }
  } catch (e) {}
})();
"""

/**
 * Забирает из localStorage официального кабинета пару token/deviceId.
 *
 * Сайт хранит её в `_obrazAccessToken` (JSON `{token, deviceId}`). На случай
 * смены ключа перебираем все записи с словом `token` в значении.
 */
private const val OBRKARTA_CAPTURE_JS = """
(function() {
  try {
    function asText(value) {
      if (typeof value === 'string') return value;
      if (typeof value === 'number' && isFinite(value)) return String(value);
      return '';
    }
    var keys = ['_obrazAccessToken', '_obrAccessToken'];
    try {
      for (var i = 0; i < localStorage.length; i++) {
        var k = localStorage.key(i);
        if (k && keys.indexOf(k) < 0) keys.push(k);
      }
    } catch (e) {}
    for (var j = 0; j < keys.length; j++) {
      var key = keys[j];
      if (!key) continue;
      var raw = null;
      try { raw = localStorage.getItem(key); } catch (e) { continue; }
      if (!raw || raw.indexOf('token') < 0) continue;
      try {
        var value = JSON.parse(raw);
        if (!value || typeof value !== 'object') continue;
        var token = asText(value.token || value.accessToken || value.access_token);
        var device = asText(value.deviceId || value.device_id || value.deviceID);
        if (token && device) {
          ObrkartaBridge.onSession(token, device);
          return;
        }
      } catch (e) {}
    }
  } catch (e) {}
})();
"""

private class ObrkartaSessionBridge(
    private val mainHandler: Handler,
    private val onCaptured: (String, String) -> Unit
) {
    @Volatile
    private var delivered = false

    @JavascriptInterface
    fun onSession(token: String?, deviceId: String?) {
        val cleanToken = token?.trim().orEmpty()
        val cleanDevice = deviceId?.trim().orEmpty()
        if (cleanToken.isEmpty() || cleanDevice.isEmpty()) return
        synchronized(this) {
            if (delivered) return
            delivered = true
        }
        mainHandler.post { onCaptured(cleanToken, cleanDevice) }
    }
}
