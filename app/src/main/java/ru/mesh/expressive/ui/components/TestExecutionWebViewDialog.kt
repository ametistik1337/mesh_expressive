package ru.mesh.expressive.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.webkit.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.*
import ru.mesh.expressive.ui.components.Button
import ru.mesh.expressive.ui.components.OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import ru.mesh.expressive.feature.cdz.CdzAiAssistantSheet
import ru.mesh.expressive.feature.cdz.CdzAiBatchSaveReport
import ru.mesh.expressive.feature.cdz.CdzImageDestination
import ru.mesh.expressive.feature.cdz.CdzPromptMode
import ru.mesh.expressive.ui.theme.ExpressiveBottomSheetShape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestExecutionWebViewDialog(viewModel: MeshMainViewModel) {
    val activeUrl by viewModel.activeTestExecutionUrl.collectAsState()
    val activeTitle by viewModel.activeTestExecutionTitle.collectAsState()
    val profile by viewModel.studentProfile.collectAsState()
    val context = LocalContext.current
    val isAppDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current

    if (activeUrl != null) {
        val targetUrl = activeUrl!!
        var progress by remember { mutableIntStateOf(0) }
        var isPageLoading by remember { mutableStateOf(true) }
        var isCdzDarkTheme by remember(targetUrl, isAppDark) { mutableStateOf(isAppDark) }
        val isCdzDarkThemeState = rememberUpdatedState(isCdzDarkTheme)
        var webViewRef by remember { mutableStateOf<WebView?>(null) }
        var webViewInstanceKey by remember(targetUrl) { mutableIntStateOf(0) }
        var loadErrorText by remember(targetUrl) { mutableStateOf<String?>(null) }
        var autoDnsProxyRetried by remember(targetUrl) { mutableStateOf(false) }
        val coroutineScope = rememberCoroutineScope()
        val pendingNonceRef = remember { java.util.concurrent.atomic.AtomicReference<String?>(null) }
        val pendingAiSolveRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
        var pendingCdzExport by remember { mutableStateOf<PendingCdzExportData?>(null) }
        var webViewPromptMode by remember { mutableStateOf(CdzPromptMode.NORMAL) }
        var webViewExportFeedback by remember { mutableStateOf<String?>(null) }
        var webViewScriptText by remember(targetUrl) { mutableStateOf("") }
        var webViewApplyingScript by remember { mutableStateOf(false) }
        var webViewReport by remember(targetUrl) { mutableStateOf<CdzAiBatchSaveReport?>(null) }
        val aiEndpoint = remember(targetUrl) { ru.mesh.expressive.data.ai.AiEndpointStore(viewModel.sessionManager).activeReadyEndpoint() }
        val aiRepository = remember { ru.mesh.expressive.data.repository.AiRepository() }
        var aiSheetVisible by remember { mutableStateOf(false) }
        var aiStreaming by remember { mutableStateOf(false) }
        var aiResponseText by remember { mutableStateOf("") }
        var aiErrorText by remember { mutableStateOf<String?>(null) }
        var aiJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

        fun startWebViewAiSolve(extractedPrompt: String) {
            val endpoint = aiEndpoint ?: return
            aiJob?.cancel()
            aiSheetVisible = true
            aiStreaming = true
            aiResponseText = ""
            aiErrorText = null
            aiJob = coroutineScope.launch {
                try {
                    val result = aiRepository.completeStreaming(
                        endpoint = endpoint,
                        userPrompt = extractedPrompt,
                        systemPrompt = "Ты помогаешь ученику решить задания ЦДЗ. Дай чёткие, структурированные ответы по номерам заданий, чтобы их можно было сразу отметить на странице. Пиши обычным читаемым текстом без Markdown-разметки (не используй #, **, __, ``` и символы $).",
                    ) { delta ->
                        aiResponseText += delta
                    }
                    if (result.isFailure) {
                        aiErrorText = result.exceptionOrNull()?.message ?: "Ошибка запроса к ИИ"
                    } else {
                        aiResponseText = result.getOrThrow()
                    }
                } catch (c: kotlinx.coroutines.CancellationException) {
                    throw c
                } catch (e: Exception) {
                    aiErrorText = e.message ?: "Ошибка запроса к ИИ"
                } finally {
                    aiStreaming = false
                }
            }
        }

        DisposableEffect(targetUrl, webViewInstanceKey) {
            onDispose {
                ru.mesh.expressive.util.WebViewDnsProxy.disable()
                val wv = webViewRef
                webViewRef = null
                runCatching {
                    wv?.stopLoading()
                    (wv?.parent as? android.view.ViewGroup)?.removeView(wv)
                    wv?.destroy()
                }
            }
        }

        Dialog(
            onDismissRequest = { viewModel.closeTestExecution() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
            androidx.activity.compose.BackHandler {
                viewModel.closeTestExecution()
            }
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 1f),
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = activeTitle ?: "Выполнение задания",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            ExpressiveIconButton(tooltipText = "Закрыть", onClick = { viewModel.closeTestExecution() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                            }
                        },
                        actions = {
                            ExpressiveIconButton(
                                tooltipText = if (isCdzDarkTheme) "Светлая тема ЦДЗ" else "Тёмная тема ЦДЗ",
                                onClick = { isCdzDarkTheme = !isCdzDarkTheme }
                            ) {
                                Icon(
                                    imageVector = if (isCdzDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isCdzDarkTheme) "Светлая тема ЦДЗ" else "Тёмная тема ЦДЗ"
                                )
                            }
                            if (aiEndpoint != null) {
                                ExpressiveIconButton(tooltipText = "Решить с ИИ", onClick = {
                                    if ((aiResponseText.isNotBlank() || aiErrorText != null) && !aiStreaming) {
                                        aiSheetVisible = true
                                        return@ExpressiveIconButton
                                    }
                                    val wv = webViewRef ?: return@ExpressiveIconButton
                                    val nonce = UUID.randomUUID().toString()
                                    pendingAiSolveRef.set(true)
                                    pendingNonceRef.set(nonce)
                                    val js = buildCdzExtractionJs(nonce)
                                    wv.evaluateJavascript(js) { _ -> }
                                }) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = "Решить с ИИ")
                                }
                            }
                            ExpressiveIconButton(tooltipText = "Копировать задания для ИИ", onClick = {
                                val wv = webViewRef ?: return@ExpressiveIconButton
                                val nonce = UUID.randomUUID().toString()
                                pendingAiSolveRef.set(false)
                                pendingNonceRef.set(nonce)
                                val js = buildCdzExtractionJs(nonce)
                                wv.evaluateJavascript(js) { _ -> }
                            }) {
                                AiCopyTasksIcon()
                            }
                            ExpressiveIconButton(tooltipText = "Обновить", onClick = {
                                if (!viewModel.refreshTestExecution()) {
                                    webViewRef?.reload()
                                }
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить")
                            }
                            ExpressiveIconButton(tooltipText = "В браузере", onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Log.w("TestWebView", "Failed to open test URL in browser", e)
                                }
                            }) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "В браузере")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .background(if (isCdzDarkTheme) Color(0xFF121318) else Color.White)
                ) {
                    LaunchedEffect(isCdzDarkTheme, webViewRef) {
                        val wv = webViewRef ?: return@LaunchedEffect
                        wv.setBackgroundColor(
                            if (isCdzDarkTheme) android.graphics.Color.parseColor("#121318")
                            else android.graphics.Color.WHITE
                        )
                        applyWebViewDarkMode(wv, isCdzDarkTheme)
                    }
                    key(targetUrl, webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewRef = this
                                setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                                setBackgroundColor(
                                    if (isCdzDarkThemeState.value) android.graphics.Color.parseColor("#121318")
                                    else android.graphics.Color.WHITE
                                )
                                applyWebViewDarkMode(this, isCdzDarkThemeState.value)
                                layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    userAgentString = if (targetUrl.contains("gosuslugi.ru") || viewModel.sessionManager.getActiveRegion().isGosuslugiProvider) {
                                        "mp_gosuslugi_android_school/5.3.0.486"
                                    } else {
                                        settings.userAgentString
                                            .replace("; wv", "")
                                            .replace("wv)", ")")
                                    }
                                }

                                // Setup cookies strictly matching official LessonMaterial WebView
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)

                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onTasksExtracted(nonce: String?, payloadJson: String?) {
                                            val expected = pendingNonceRef.get()
                                            if (nonce.isNullOrBlank() || nonce != expected) return
                                            pendingNonceRef.compareAndSet(expected, null)
                                            val isAiSolve = pendingAiSolveRef.getAndSet(false)
                                            coroutineScope.launch {
                                                handleCdzExtractedPayload(
                                                    context = ctx,
                                                    rawPayloadJson = payloadJson,
                                                    fallbackTitle = activeTitle.orEmpty(),
                                                    fallbackUrl = targetUrl,
                                                    aiSolveMode = isAiSolve,
                                                    onAiSolveReady = { promptText ->
                                                        startWebViewAiSolve(promptText)
                                                    },
                                                    onShowDestinationSheet = { exportData ->
                                                        pendingCdzExport = exportData
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    "MeshCdzBridge"
                                )

                                val token = viewModel.sessionManager.authToken?.replace("Bearer ", "")?.trim() ?: ""
                                val contingentGuid = profile.contingentGuid.trim()

                                val activeRegion = viewModel.sessionManager.getActiveRegion()
                                val cookieOps = mutableListOf<Pair<String, String>>()
                                val epguSession = viewModel.sessionManager.epguSessionId?.trim().orEmpty()
                                val epguToken = viewModel.sessionManager.epguAccessToken?.trim().orEmpty()
                                val epguUser = viewModel.sessionManager.epguUserId?.trim().orEmpty()
                                if (epguSession.isNotBlank() || epguToken.isNotBlank() || epguUser.isNotBlank()) {
                                    val epguBaseUrl = "https://www.gosuslugi.ru"
                                    if (epguSession.isNotBlank()) {
                                        cookieOps.add(epguBaseUrl to "sp_session=$epguSession; Domain=.gosuslugi.ru; Path=/; Secure")
                                    }
                                    if (epguToken.isNotBlank()) {
                                        cookieOps.add(epguBaseUrl to "acc_t=$epguToken; Domain=.gosuslugi.ru; Path=/; Secure")
                                    }
                                    if (epguUser.isNotBlank()) {
                                        cookieOps.add(epguBaseUrl to "u=$epguUser; Domain=.gosuslugi.ru; Path=/; Secure")
                                    }
                                }
                                if (token.isNotBlank()) {
                                    val rolePair = if (activeRegion.isCollege) "2:32" else "2:1"
                                    val targetOrigin = Uri.parse(targetUrl).let { u ->
                                        if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}" else null
                                    }
                                    val cookieTargets = listOfNotNull(
                                        targetOrigin,
                                        activeRegion.authBaseUrl.takeIf { it.isNotBlank() },
                                        activeRegion.apiSchoolUrl,
                                        activeRegion.apiBaseUrl,
                                        "https://school.mos.ru",
                                        "https://uchebnik.mos.ru"
                                    ).distinct()
                                    val cookieList = buildList {
                                        add("aupd_token=$token")
                                        add("aupd_current_role=$rolePair")
                                        if (contingentGuid.isNotBlank()) {
                                            add("student_person_id=$contingentGuid")
                                        }
                                    }
                                    cookieTargets.forEach { targetUrlStr ->
                                        val targetHost = Uri.parse(targetUrlStr).host.orEmpty().lowercase()
                                        val cookieDomain = listOf(
                                            "mos.ru",
                                            "mosreg.ru",
                                            "tatar.ru",
                                            "admoblkaluga.ru",
                                            "05edu.ru",
                                            "72to.ru",
                                            "yanao.ru",
                                            "edu35.ru",
                                            "mso51.ru",
                                            "tvobr.ru",
                                            "edurb.ru"
                                        ).firstOrNull { root ->
                                            targetHost == root || targetHost.endsWith(".$root")
                                        }?.let { ".$it" }
                                        val domainAttr = if (cookieDomain != null) "Domain=$cookieDomain; " else ""
                                        // Очищаем auth_token и token (и с Domain, и host-only), чтобы test_player.js не уводил на /catalogue?waitingForLogin
                                        cookieOps.add(targetUrlStr to "auth_token=; Path=/; Max-Age=0")
                                        cookieOps.add(targetUrlStr to "token=; Path=/; Max-Age=0")
                                        if (domainAttr.isNotEmpty()) {
                                            cookieOps.add(targetUrlStr to "auth_token=; ${domainAttr}Path=/; Max-Age=0")
                                            cookieOps.add(targetUrlStr to "token=; ${domainAttr}Path=/; Max-Age=0")
                                        }
                                        cookieList.forEach { cookie ->
                                            cookieOps.add(targetUrlStr to "$cookie; ${domainAttr}Path=/; Secure")
                                        }
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        val reqUri = request?.url ?: return false
                                        val scheme = reqUri.scheme.orEmpty().lowercase()
                                        if (scheme != "http" && scheme != "https") {
                                            return try {
                                                val intent = Intent(Intent.ACTION_VIEW, reqUri).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                ctx.startActivity(intent)
                                                true
                                            } catch (e: Exception) {
                                                Log.w("TestWebView", "Failed to handle external URL scheme: $scheme", e)
                                                true
                                            }
                                        }
                                        return false
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        isPageLoading = true
                                        loadErrorText = null
                                        view?.evaluateJavascript(buildCdzNetworkHookJs(), null)
                                        view?.let { applyWebViewDarkMode(it, isCdzDarkThemeState.value) }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isPageLoading = false
                                        view?.evaluateJavascript(buildCdzNetworkHookJs(), null)
                                        view?.let { applyWebViewDarkMode(it, isCdzDarkThemeState.value) }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?
                                    ) {
                                        val status = errorResponse?.statusCode ?: 0
                                        if (status >= 400) {
                                            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                                "CDZ_WEBVIEW",
                                                "HTTP $status on ${request?.url?.host.orEmpty()}${request?.url?.encodedPath.orEmpty()}"
                                            )
                                            if (request?.isForMainFrame == true) {
                                                isPageLoading = false
                                                loadErrorText = "Сервер МЭШ вернул HTTP $status для ${request.url.host ?: "страницы"}"
                                            }
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isPageLoading = false
                                            val desc = error?.description?.toString().orEmpty()
                                            val code = error?.errorCode ?: -1
                                            val host = request.url?.host.orEmpty()
                                            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                                "CDZ_WEBVIEW",
                                                "onReceivedError code=$code desc=$desc host=$host"
                                            )
                                            val isNameLookupErr = code == ERROR_HOST_LOOKUP ||
                                                desc.contains("ERR_NAME_NOT_RESOLVED", ignoreCase = true)
                                            if (isNameLookupErr && !autoDnsProxyRetried) {
                                                autoDnsProxyRetried = true
                                                if (viewModel.sessionManager.bypassVpnForNetwork) {
                                                    ru.mesh.expressive.MeshApplication.bindPhysicalNetwork(ctx.applicationContext)
                                                }
                                                if (ru.mesh.expressive.util.WebViewDnsProxy.enableIfSupported(ctx)) {
                                                    loadErrorText = null
                                                    isPageLoading = true
                                                    view?.post { view.reload() }
                                                    return
                                                }
                                            }
                                            loadErrorText = when {
                                                isNameLookupErr ->
                                                    "Не удалось разрешить адрес $host ($desc). Если включён VPN или «Частный DNS» (DoT), добавьте приложение в исключения VPN или временно отключите Частный DNS в настройках Android."
                                                desc.contains("ERR_ACCESS_DENIED", ignoreCase = true) ||
                                                    desc.contains("ERR_TIMED_OUT", ignoreCase = true) ||
                                                    desc.contains("ERR_CONNECTION", ignoreCase = true) ->
                                                    "Нет доступа к ${host.ifBlank { "серверу МЭШ" }} ($desc). Если включён VPN или блокировщик сети, добавьте приложение в исключения и повторите попытку."
                                                desc.isNotBlank() ->
                                                    "Не удалось открыть страницу: $desc"
                                                else ->
                                                    "Не удалось открыть страницу (код $code)"
                                            }
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                            "CDZ_WEBVIEW",
                                            "onRenderProcessGone didCrash=${detail?.didCrash()}"
                                        )
                                        isPageLoading = false
                                        loadErrorText = "Страница ЦДЗ закрыта системой из-за нехватки памяти. Нажмите «Повторить», чтобы открыть её снова."
                                        if (webViewRef === view) {
                                            webViewRef = null
                                        }
                                        runCatching {
                                            (view?.parent as? android.view.ViewGroup)?.removeView(view)
                                            view?.destroy()
                                        }
                                        return true
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                        if (newProgress >= 100) isPageLoading = false
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: android.os.Message?
                                    ): Boolean {
                                        val mainView = view ?: return false
                                        val hitExtra = mainView.hitTestResult.extra
                                        if (!hitExtra.isNullOrBlank() &&
                                            (hitExtra.startsWith("http://") || hitExtra.startsWith("https://"))
                                        ) {
                                            mainView.loadUrl(hitExtra)
                                            return false
                                        }
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        val tempWebView = WebView(mainView.context)
                                        var handled = false
                                        val forwardToMain: (String?) -> Unit = { newUrl ->
                                            if (!handled && !newUrl.isNullOrBlank() && newUrl != "about:blank") {
                                                handled = true
                                                mainView.post { mainView.loadUrl(newUrl) }
                                                tempWebView.post { tempWebView.destroy() }
                                            }
                                        }
                                        tempWebView.webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                wv: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val reqUrl = request?.url?.toString()
                                                forwardToMain(reqUrl)
                                                return true
                                            }

                                            override fun onPageStarted(
                                                wv: WebView?,
                                                url: String?,
                                                favicon: Bitmap?
                                            ) {
                                                forwardToMain(url)
                                            }
                                        }
                                        transport.webView = tempWebView
                                        resultMsg.sendToTarget()
                                        return true
                                    }
                                }

                                if (cookieOps.isEmpty()) {
                                    loadUrl(targetUrl)
                                } else {
                                    var remaining = cookieOps.size
                                    var started = false
                                    val triggerLoad = {
                                        if (!started) {
                                            started = true
                                            post {
                                                runCatching {
                                                    cookieManager.flush()
                                                    loadUrl(targetUrl)
                                                }
                                            }
                                        }
                                    }
                                    cookieOps.forEach { (u, c) ->
                                        cookieManager.setCookie(u, c) {
                                            remaining -= 1
                                            if (remaining <= 0) {
                                                triggerLoad()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                    }

                    if (loadErrorText != null) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Страница не загрузилась",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = loadErrorText!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(onClick = {
                                        loadErrorText = null
                                        if (webViewRef != null) {
                                            webViewRef?.reload()
                                        } else {
                                            webViewInstanceKey++
                                        }
                                    }) {
                                        Text("Повторить")
                                    }
                                    OutlinedButton(onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Log.w("TestWebView", "Failed to open fallback test URL in browser", e)
                                        }
                                    }) {
                                        Text("В браузере")
                                    }
                                }
                            }
                        }
                    }

                    if (isPageLoading && progress < 100) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            pendingCdzExport?.let { exportData ->
                CdzAiAssistantSheet(
                    visible = true,
                    taskCount = exportData.taskCount,
                    imageCount = exportData.preparedImages.size,
                    preparedImagesCount = exportData.preparedImages.size,
                    preparingImages = false,
                    promptMode = webViewPromptMode,
                    onPromptModeChange = { webViewPromptMode = it },
                    exportFeedback = webViewExportFeedback,
                    onExport = { mode, destination ->
                        val promptText = if (mode == CdzPromptMode.SCRIPT) {
                            buildWebViewScriptPrompt(exportData.formattedText)
                        } else {
                            exportData.formattedText
                        }
                        val modeLabel = if (mode == CdzPromptMode.SCRIPT) "Промпт со скриптом" else "Обычный промпт"
                        coroutineScope.launch {
                            val status = when {
                                exportData.preparedImages.isEmpty() || destination == CdzImageDestination.TEXT_ONLY -> {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("ЦДЗ задания", promptText))
                                    if (exportData.taskCount > 0) {
                                        "$modeLabel скопирован (${exportData.taskCount} зад.)"
                                    } else {
                                        "$modeLabel скопирован"
                                    }
                                }
                                destination == CdzImageDestination.GALLERY_AND_TEXT -> {
                                    val savedCount = withContext(Dispatchers.IO) {
                                        saveCdzImagesToGallery(context, exportData.preparedImages)
                                    }
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("ЦДЗ задания", promptText))
                                    if (savedCount > 0) {
                                        "$modeLabel в буфере, в галерее фото: $savedCount"
                                    } else {
                                        "$modeLabel скопирован (не удалось сохранить фото в галерею)"
                                    }
                                }
                                destination == CdzImageDestination.CLIPBOARD_HISTORY -> {
                                    copyCdzImagesAndTextToClipboard(
                                        context = context,
                                        exportData = exportData.copy(formattedText = promptText),
                                    )
                                    "$modeLabel и фото (${exportData.preparedImages.size} шт.) в истории буфера"
                                }
                                else -> "$modeLabel скопирован"
                            }
                            webViewExportFeedback = status
                            Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                        }
                    },
                    scriptText = webViewScriptText,
                    onScriptTextChange = {
                        webViewScriptText = it
                        if (webViewReport != null) webViewReport = null
                    },
                    onPasteScript = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val pasted = clipboard.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            .orEmpty()
                        if (pasted.isBlank()) {
                            Toast.makeText(context, "В буфере обмена нет текста", Toast.LENGTH_SHORT).show()
                        } else {
                            webViewScriptText = pasted
                            webViewReport = null
                        }
                    },
                    onClearScript = {
                        webViewScriptText = ""
                        webViewReport = null
                    },
                    applyingScript = webViewApplyingScript,
                    onApplyScript = {
                        webViewReport = CdzAiBatchSaveReport(
                            savedCount = 0,
                            totalAttempted = 0,
                            warnings = emptyList(),
                            fatalError = "Автозаполнение JSON работает в нативном экране ЦДЗ; во встроенном браузере используйте ответы из обычного промпта",
                        )
                    },
                    onApplyScriptDelayed = {
                        webViewReport = CdzAiBatchSaveReport(
                            savedCount = 0,
                            totalAttempted = 0,
                            warnings = emptyList(),
                            fatalError = "Отложенная отправка JSON работает в нативном экране ЦДЗ; во встроенном браузере используйте ответы из обычного промпта",
                        )
                    },
                    report = webViewReport,
                    onDismiss = {
                        pendingCdzExport = null
                        webViewExportFeedback = null
                    },
                )
            }

            if (aiSheetVisible) {
                WebViewAiSolveBottomSheet(
                    modelName = aiEndpoint?.model.orEmpty(),
                    streaming = aiStreaming,
                    responseText = aiResponseText,
                    errorText = aiErrorText,
                    onCopyResponse = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Ответ ИИ", aiResponseText))
                        Toast.makeText(context, "Ответ ИИ скопирован", Toast.LENGTH_SHORT).show()
                    },
                    onRetry = {
                        val wv = webViewRef ?: return@WebViewAiSolveBottomSheet
                        val nonce = UUID.randomUUID().toString()
                        pendingAiSolveRef.set(true)
                        pendingNonceRef.set(nonce)
                        wv.evaluateJavascript(buildCdzExtractionJs(nonce)) { _ -> }
                    },
                    onDismiss = {
                        aiJob?.cancel()
                        aiStreaming = false
                        aiSheetVisible = false
                    }
                )
            }
        }
    }
}

@Composable
fun AiCopyTasksIcon(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.SmartToy,
            contentDescription = "Копировать задания в JSON для ИИ",
            modifier = Modifier
                .size(21.dp)
                .align(Alignment.TopStart)
        )
        Box(
            modifier = Modifier
                .size(13.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(9.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AiCopyTasksIconPreview() {
    MaterialTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            AiCopyTasksIcon()
        }
    }
}

internal data class PreparedCdzImage(
    val uri: Uri,
    val fileName: String
)

internal data class PendingCdzExportData(
    val formattedText: String,
    val taskCount: Int,
    val preparedImages: List<PreparedCdzImage>,
    val failedCount: Int
)

private val cdzImageOkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
}

private suspend fun handleCdzExtractedPayload(
    context: Context,
    rawPayloadJson: String?,
    fallbackTitle: String,
    fallbackUrl: String,
    aiSolveMode: Boolean = false,
    onAiSolveReady: ((String) -> Unit)? = null,
    onShowDestinationSheet: (PendingCdzExportData) -> Unit
) {
    if (rawPayloadJson.isNullOrBlank() || rawPayloadJson == "null") {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Не удалось извлечь задания со страницы", Toast.LENGTH_SHORT).show()
        }
        return
    }

    val root = try {
        JSONObject(rawPayloadJson)
    } catch (e: Exception) {
        Log.w("TestWebView", "Failed to parse extracted CDZ payload JSON", e)
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Ошибка разбора данных со страницы", Toast.LENGTH_SHORT).show()
        }
        return
    }

    val tasksArr = root.optJSONArray("tasks")
    val rawText = root.optString("rawText", "")
    if ((tasksArr == null || tasksArr.length() == 0) && rawText.isBlank()) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "На текущей странице задания не найдены", Toast.LENGTH_SHORT).show()
        }
        return
    }

    val imageDescriptors = root.optJSONArray("images") ?: JSONArray()
    val pageUrl = root.optString("url").ifBlank { fallbackUrl }
    val imagePrepResult = withContext(Dispatchers.IO) {
        prepareCdzImagesForClipboard(context, imageDescriptors, pageUrl)
    }
    val preparedImages = imagePrepResult.prepared

    val title = root.optString("title").ifBlank { fallbackTitle }
    val tasksGsonArray = tasksArr?.let {
        runCatching { com.google.gson.JsonParser.parseString(it.toString()).asJsonArray }.getOrNull()
    }
    val formattedText = formatStructuredCdzText(
        title = title,
        tasks = tasksGsonArray,
        rawText = rawText,
        copiedImagesCount = preparedImages.size,
        failedImageLinks = imagePrepResult.failedLinks
    )
    val taskCount = tasksArr?.length() ?: 0
    val failedCount = imagePrepResult.failedLinks.size

    if (aiSolveMode && onAiSolveReady != null) {
        withContext(Dispatchers.Main) {
            onAiSolveReady(formattedText)
        }
        return
    }

    withContext(Dispatchers.Main) {
        onShowDestinationSheet(
            PendingCdzExportData(
                formattedText = formattedText,
                taskCount = taskCount,
                preparedImages = preparedImages,
                failedCount = failedCount
            )
        )
    }
}

internal suspend fun copyCdzImagesAndTextToClipboard(
    context: Context,
    exportData: PendingCdzExportData
) {
    withContext(Dispatchers.Main) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        for (idx in exportData.preparedImages.indices) {
            val img = exportData.preparedImages[idx]
            try {
                clipboard.setPrimaryClip(
                    ClipData.newUri(context.contentResolver, "ЦДЗ изображение ${idx + 1}", img.uri)
                )
                delay(350L)
            } catch (e: Exception) {
                Log.w("TestWebView", "Failed to copy CDZ image to clipboard", e)
            }
        }
        if (exportData.preparedImages.isNotEmpty()) {
            delay(350L)
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("ЦДЗ задания", exportData.formattedText))

        val toastMsg = if (exportData.taskCount > 0) {
            "Скопировано заданий: ${exportData.taskCount}, фото: ${exportData.preparedImages.size}. Текст в буфере, фото — в истории буфера"
        } else {
            "Текст и фото (${exportData.preparedImages.size}) скопированы. Фото — в истории буфера"
        }
        Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
    }
}

internal fun saveCdzImagesToGallery(
    context: Context,
    images: List<PreparedCdzImage>
): Int {
    var saved = 0
    val resolver = context.contentResolver
    for (img in images) {
        try {
            val mime = when (img.fileName.substringAfterLast('.', "").lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                else -> "image/png"
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, img.fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MeshExpressive")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val outUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: continue
            resolver.openOutputStream(outUri)?.use { out ->
                resolver.openInputStream(img.uri)?.use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(outUri, doneValues, null, null)
            }
            saved++
        } catch (e: Exception) {
            Log.w("TestWebView", "Failed to save CDZ image to gallery", e)
        }
    }
    return saved
}

private fun buildWebViewScriptPrompt(formattedText: String): String {
    return buildString {
        appendLine("Реши задания из ЦДЗ и верни JSON со СВОИМИ РЕШЁННЫМИ ОТВЕТАМИ:")
        appendLine("```json")
        appendLine("{")
        appendLine("  \"answers\": [")
        appendLine("    { \"task\": <номер_задания>, \"answer\": <вычисленный_ответ> }")
        appendLine("  ]")
        appendLine("}")
        appendLine("```")
        appendLine()
        append(formattedText)
    }
}

@Composable
private fun WebViewAiSolveBottomSheet(
    modelName: String,
    streaming: Boolean,
    responseText: String,
    errorText: String?,
    onCopyResponse: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = ExpressiveBottomSheetShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ИИ-помощник",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (modelName.isNotBlank()) {
                            Text(
                                text = modelName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (streaming) {
                        M3CircularWavyLoader(
                            size = 20.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (errorText != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 300.dp)
                ) {
                    val scroll = rememberScrollState()
                    val formattedResponse = remember(responseText, streaming) {
                        if (responseText.isBlank()) {
                            AnnotatedString(if (streaming) "ИИ анализирует задания..." else "Ответ пока пуст")
                        } else {
                            formatAiResponseText(responseText)
                        }
                    }
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = formattedResponse,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .verticalScroll(scroll)
                                .padding(14.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Закрыть")
                    }
                    OutlinedButton(
                        onClick = onRetry,
                        enabled = !streaming,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Повторить")
                    }
                    Button(
                        onClick = onCopyResponse,
                        enabled = responseText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Копировать")
                    }
                }
            }
        }
    }
}

internal data class PreparedCdzImagesResult(
    val prepared: List<PreparedCdzImage>,
    val failedLinks: List<Pair<String, String>>
)

internal fun prepareCdzImagesForClipboard(
    context: Context,
    imagesArray: JSONArray,
    refererUrl: String
): PreparedCdzImagesResult {
    if (imagesArray.length() == 0) return PreparedCdzImagesResult(emptyList(), emptyList())
    val dir = File(context.cacheDir, "cdz_clipboard").apply {
        mkdirs()
        // Чистим устаревшие временные изображения (> 1 часа)
        val cutoff = System.currentTimeMillis() - 3600_000L
        listFiles()?.forEach { f -> if (f.lastModified() < cutoff) runCatching { f.delete() } }
    }

    val result = mutableListOf<PreparedCdzImage>()
    val failedLinks = mutableListOf<Pair<String, String>>()
    val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull()
    val limit = minOf(imagesArray.length(), 8)
    val stamp = System.currentTimeMillis()
    val browserUa = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    for (i in 0 until limit) {
        val item = imagesArray.optJSONObject(i) ?: continue
        val dataUrl = item.optString("dataUrl", "")
        val url = item.optString("url", "")
        val tag = item.optString("tag", "Изображение ${i + 1}").ifBlank { "Изображение ${i + 1}" }

        var bytes: ByteArray? = null
        var ext = "png"

        if (dataUrl.startsWith("data:", ignoreCase = true) && dataUrl.contains(";base64,")) {
            val mimePart = dataUrl.substringAfter("data:").substringBefore(";base64,").lowercase()
            val b64 = dataUrl.substringAfter(";base64,").trim()
            ext = mimeToExt(mimePart)
            bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
        }

        if (bytes == null && (url.startsWith("http://") || url.startsWith("https://"))) {
            try {
                val cookies = listOfNotNull(
                    cookieManager?.getCookie(url)?.takeIf { it.isNotBlank() },
                    cookieManager?.getCookie(refererUrl)?.takeIf { it.isNotBlank() },
                    cookieManager?.getCookie("https://uchebnik.mos.ru")?.takeIf { it.isNotBlank() },
                    cookieManager?.getCookie("https://school.mos.ru")?.takeIf { it.isNotBlank() }
                ).firstOrNull()
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Referer", refererUrl)
                    .header("User-Agent", browserUa)
                    .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                if (!cookies.isNullOrBlank()) {
                    reqBuilder.header("Cookie", cookies)
                }
                cdzImageOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    if (resp.isSuccessful && !contentType.contains("text/html")) {
                        ext = mimeToExt(contentType, fallbackUrl = url)
                        bytes = resp.body?.bytes()
                    }
                }
            } catch (e: Exception) {
                Log.w("TestWebView", "Failed to download CDZ image: $url", e)
            }
        }

        val finalBytes = bytes
        var saved = false
        if (finalBytes != null && finalBytes.isNotEmpty()) {
            val file = File(dir, "cdz_img_${stamp}_${i + 1}.$ext")
            try {
                file.writeBytes(finalBytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                result.add(PreparedCdzImage(uri = uri, fileName = file.name))
                saved = true
            } catch (e: Exception) {
                Log.w("TestWebView", "Failed to cache CDZ image file", e)
            }
        }
        if (!saved && (url.startsWith("http://") || url.startsWith("https://"))) {
            failedLinks.add(tag to url)
        }
    }
    return PreparedCdzImagesResult(prepared = result, failedLinks = failedLinks)
}

private fun mimeToExt(mime: String, fallbackUrl: String = ""): String {
    return when {
        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
        mime.contains("webp") -> "webp"
        mime.contains("gif") -> "gif"
        mime.contains("png") -> "png"
        fallbackUrl.contains(".jpg", ignoreCase = true) || fallbackUrl.contains(".jpeg", ignoreCase = true) -> "jpg"
        fallbackUrl.contains(".webp", ignoreCase = true) -> "webp"
        fallbackUrl.contains(".gif", ignoreCase = true) -> "gif"
        else -> "png"
    }
}

private fun formatOptionLabel(index: Int): String {
    return if (index < 26) {
        ('a' + index).toString()
    } else {
        (index + 1).toString()
    }
}

private fun humanizeAnswerType(rawType: String): String {
    return when (rawType) {
        "answer/single" -> "Выбор одного варианта"
        "answer/multiple" -> "Выбор нескольких вариантов"
        "answer/number" -> "Числовой ответ"
        "answer/number/interval" -> "Числовой интервал"
        "answer/string" -> "Краткий текстовый ответ"
        "answer/string/multiple" -> "Несколько текстовых ответов"
        "answer/free" -> "Свободный развёрнутый ответ"
        "answer/order" -> "Установление порядка"
        "answer/order/multiple" -> "Упорядочивание по группам"
        "answer/groups" -> "Распределение по группам"
        "answer/match" -> "Сопоставление (пары)"
        "answer/match/timeline" -> "Хронология / сопоставление дат"
        "answer/match/rebus" -> "Ребус / сопоставление"
        "answer/table" -> "Заполнение таблицы"
        "answer/grid" -> "Сетка / таблица"
        "answer/inline/choice/single" -> "Выбор в тексте (выпадающие списки)"
        "answer/gap/match/text" -> "Заполнение пропусков из списка"
        "answer/gap/text/input" -> "Ввод ответа в пропуски текста"
        "answer/color/match" -> "Цветовое выделение текста"
        "answer/gap/match/text/image" -> "Сопоставление текста и изображения"
        "answer/text/line_highlighting/match" -> "Выделение фрагментов текста"
        "answer/gap/match/background/image" -> "Метки на изображении"
        "answer/gap/match/background/image/selection" -> "Выбор областей на изображении"
        else -> rawType.ifBlank { "Задание" }
    }
}

private fun com.google.gson.JsonObject.str(key: String): String {
    val el = get(key) ?: return ""
    return if (el.isJsonNull) "" else runCatching { el.asString }.getOrDefault("")
}

private fun com.google.gson.JsonObject.arr(key: String): com.google.gson.JsonArray? {
    val el = get(key) ?: return null
    return if (el.isJsonArray) el.asJsonArray else null
}

private fun com.google.gson.JsonObject.obj(key: String): com.google.gson.JsonObject? {
    val el = get(key) ?: return null
    return if (el.isJsonObject) el.asJsonObject else null
}

internal fun formatStructuredCdzText(
    title: String,
    tasks: com.google.gson.JsonArray?,
    rawText: String,
    copiedImagesCount: Int,
    failedImageLinks: List<Pair<String, String>> = emptyList()
): String {
    val sb = StringBuilder()
    if (title.isNotBlank()) {
        sb.appendLine("Задания ЦДЗ: $title")
    } else {
        sb.appendLine("Задания ЦДЗ")
    }
    if (copiedImagesCount > 0) {
        sb.appendLine("Изображения в буфере обмена: $copiedImagesCount шт.")
    }

    if (tasks != null && tasks.size() > 0) {
        for (i in 0 until tasks.size()) {
            val t = tasks[i]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val num = t.str("number").takeIf { it.isNotBlank() } ?: (i + 1).toString()
            val groupTitle = t.str("groupTitle").trim()
            val rawType = t.str("answerType").trim()
            val typeLabel = humanizeAnswerType(rawType)

            sb.appendLine()
            sb.append("--- Задание $num [$typeLabel] ---")
            if (groupTitle.isNotBlank()) {
                sb.append(" (Блок: $groupTitle)")
            }
            sb.appendLine()

            val text = t.str("text").trim()
            if (text.isNotBlank()) {
                sb.appendLine("Условие:")
                sb.appendLine(text)
            }

            val imgTags = t.arr("imageTags")
            if (imgTags != null && imgTags.size() > 0) {
                val labels = imgTags.mapNotNull { el ->
                    if (el.isJsonNull) null else runCatching { el.asString }.getOrNull()?.takeIf { it.isNotBlank() }
                }
                if (labels.isNotEmpty()) {
                    sb.appendLine("Изображения: ${labels.joinToString(", ")}")
                }
            }

            // 1. Обычные варианты (single, multiple, order, gap/match, ...)
            val options = t.arr("options")
            if (options != null && options.size() > 0) {
                sb.appendLine("Варианты ответа:")
                for (oIdx in 0 until options.size()) {
                    val optStr = formatOptionElement(options[oIdx])
                    if (optStr.isNotBlank()) {
                        sb.appendLine("${formatOptionLabel(oIdx)}) $optStr")
                    }
                }
            }

            // 2. Сопоставление (match, timeline, rebus)
            val matching = t.obj("matching")
            if (matching != null) {
                val leftArr = matching.arr("left")
                val rightArr = matching.arr("right")
                val leftLabel = matching.str("leftLabel").ifBlank { "Левая часть" }
                val rightLabel = matching.str("rightLabel").ifBlank { "Правая часть" }
                if (leftArr != null && leftArr.size() > 0) {
                    sb.appendLine("$leftLabel:")
                    for (lIdx in 0 until leftArr.size()) {
                        val s = formatOptionElement(leftArr[lIdx])
                        if (s.isNotBlank()) sb.appendLine("${lIdx + 1}) $s")
                    }
                }
                if (rightArr != null && rightArr.size() > 0) {
                    sb.appendLine("$rightLabel:")
                    for (rIdx in 0 until rightArr.size()) {
                        val s = formatOptionElement(rightArr[rIdx])
                        if (s.isNotBlank()) sb.appendLine("${formatOptionLabel(rIdx)}) $s")
                    }
                }
            }

            // 3. Распределение по группам (answer/groups)
            val groupsObj = t.obj("groupsData")
            if (groupsObj != null) {
                val cats = groupsObj.arr("categories")
                val items = groupsObj.arr("items")
                if (cats != null && cats.size() > 0) {
                    sb.appendLine("Группы / категории:")
                    for (cIdx in 0 until cats.size()) {
                        sb.appendLine("${cIdx + 1}) ${formatOptionElement(cats[cIdx])}")
                    }
                }
                if (items != null && items.size() > 0) {
                    sb.appendLine("Элементы для распределения:")
                    for (eIdx in 0 until items.size()) {
                        sb.appendLine("${formatOptionLabel(eIdx)}) ${formatOptionElement(items[eIdx])}")
                    }
                }
            }

            // 4. Несколько последовательностей (order/multiple)
            val orderGroups = t.arr("orderGroups")
            if (orderGroups != null && orderGroups.size() > 0) {
                sb.appendLine("Группы для упорядочивания:")
                for (gIdx in 0 until orderGroups.size()) {
                    val grp = orderGroups[gIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val grpTitle = grp.str("title").ifBlank { "Группа ${gIdx + 1}" }
                    sb.appendLine("  $grpTitle:")
                    val gOpts = grp.arr("options")
                    if (gOpts != null) {
                        for (oIdx in 0 until gOpts.size()) {
                            sb.appendLine("  ${formatOptionLabel(oIdx)}) ${formatOptionElement(gOpts[oIdx])}")
                        }
                    }
                }
            }

            // 5. Пропуски и выпадающие списки (inline_choice, gap_match, gap_keyboard)
            val gaps = t.arr("gaps")
            if (gaps != null && gaps.size() > 0) {
                sb.appendLine("Позиции / пропуски:")
                for (gIdx in 0 until gaps.size()) {
                    val gap = gaps[gIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val posNum = runCatching { gap.get("positionIndex")?.asInt }.getOrNull() ?: (gIdx + 1)
                    val gOpts = gap.arr("options")
                    if (gOpts != null && gOpts.size() > 0) {
                        val rendered = (0 until gOpts.size()).mapNotNull { oIdx ->
                            val v = formatOptionElement(gOpts[oIdx])
                            if (v.isNotBlank()) "${formatOptionLabel(oIdx)}) $v" else null
                        }
                        sb.appendLine("  Пропуск $posNum: ${rendered.joinToString(" | ")}")
                    } else {
                        sb.appendLine("  Пропуск $posNum: [текстовый ввод]")
                    }
                }
            }

            // 6. Таблица / сетка (table, grid)
            val tableData = t.obj("tableData")
            if (tableData != null) {
                val rows = tableData.arr("rows")
                if (rows != null && rows.size() > 0) {
                    sb.appendLine("Таблица ответа:")
                    for (rIdx in 0 until rows.size()) {
                        val row = rows[rIdx]?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                        val cellsStr = (0 until row.size()).joinToString(" | ") { cIdx ->
                            val cEl = row[cIdx]
                            val valStr = if (cEl != null && !cEl.isJsonNull) runCatching { cEl.asString }.getOrDefault("") else ""
                            valStr.trim().ifBlank { "-" }
                        }
                        sb.appendLine("  | $cellsStr |")
                    }
                }
                val cellSelects = tableData.arr("cellOptions")
                if (cellSelects != null && cellSelects.size() > 0) {
                    sb.appendLine("Варианты для ячеек:")
                    for (sIdx in 0 until cellSelects.size()) {
                        val cs = cellSelects[sIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val coord = cs.str("cell").ifBlank { "#${sIdx + 1}" }
                        val optsArr = cs.arr("options") ?: continue
                        val rendered = (0 until optsArr.size()).mapNotNull { oIdx ->
                            val v = formatOptionElement(optsArr[oIdx])
                            if (v.isNotBlank()) "${formatOptionLabel(oIdx)}) $v" else null
                        }
                        if (rendered.isNotEmpty()) {
                            sb.appendLine("  Ячейка $coord: ${rendered.joinToString(" | ")}")
                        }
                    }
                }
            }

            // 7. Зоны на изображении
            val imageGaps = t.arr("imageGaps")
            if (imageGaps != null && imageGaps.size() > 0) {
                sb.appendLine("Зоны на изображении:")
                for (zIdx in 0 until imageGaps.size()) {
                    val zone = imageGaps[zIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val label = zone.str("label").ifBlank { "Зона ${zIdx + 1}" }
                    sb.appendLine("  $label")
                }
            }

            val inputRule = t.str("inputRule").trim()
            if (inputRule.isNotBlank() && inputRule != "no_limits") {
                sb.appendLine("Формат ввода: $inputRule")
            }
        }
    } else if (rawText.isNotBlank()) {
        sb.appendLine()
        sb.appendLine(rawText.trim())
    }

    if (failedImageLinks.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("Ссылки на изображения (не удалось прикрепить в буфер):")
        failedImageLinks.forEach { (tag, url) ->
            sb.appendLine("- $tag: $url")
        }
    }

    sb.appendLine()
    sb.appendLine("Реши все задания выше${if (copiedImagesCount > 0) " (прикреплённое изображение есть в буфере обмена — обязательно учитывай его; вставь фото из истории буфера клавиатуры)" else ""}.")
    sb.appendLine("Укажи номер каждого задания и только готовый ответ (без букв вариантов и без пояснений):")
    sb.appendLine("- для выбора одного/нескольких вариантов: 1) точный текст правильного ответа (не букву)")
    sb.appendLine("- для сопоставления/пропусков/таблицы/порядка/ввода: 2) точный готовый ответ по номерам.")
    return sb.toString().trim()
}

private fun formatOptionElement(opt: com.google.gson.JsonElement?): String {
    if (opt == null || opt.isJsonNull) return ""
    return if (opt.isJsonObject) {
        val obj = opt.asJsonObject
        val text = obj.str("text").trim()
        val imgTag = obj.str("imageTag").trim()
        when {
            text.isNotBlank() && imgTag.isNotBlank() -> "$text [$imgTag]"
            text.isNotBlank() -> text
            imgTag.isNotBlank() -> "[$imgTag]"
            else -> ""
        }
    } else {
        runCatching { opt.asString }.getOrDefault("").trim()
    }
}

@Suppress("DEPRECATION")
private fun applyWebViewDarkMode(webView: WebView, enabled: Boolean) {
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            webView.settings.isAlgorithmicDarkeningAllowed = enabled
            webView.evaluateJavascript(buildCdzDarkThemeJs(false), null)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
            webView.settings.forceDark = if (enabled) {
                WebSettings.FORCE_DARK_ON
            } else {
                WebSettings.FORCE_DARK_OFF
            }
            webView.evaluateJavascript(buildCdzDarkThemeJs(false), null)
        }
        else -> {
            webView.evaluateJavascript(buildCdzDarkThemeJs(enabled), null)
        }
    }
}

private fun formatAiResponseText(raw: String): AnnotatedString {
    val cleaned = raw
        .replace(CODE_FENCE_REGEX, "")
        .replace("```", "")
        .replace(BLOCK_LATEX_REGEX) { it.groupValues[1].trim() }
        .replace(INLINE_LATEX_REGEX) { it.groupValues[1].trim() }
        .trim()

    val lines = cleaned.lines()
    return buildAnnotatedString {
        lines.forEachIndexed { lineIdx, rawLine ->
            val trimmedStart = rawLine.trimStart()
            val headingMatch = MD_HEADING_REGEX.find(trimmedStart)
            if (headingMatch != null) {
                val headingText = headingMatch.groupValues[2].trim()
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInlineMarkdown(headingText)
                pop()
            } else {
                val normalizedLine = when {
                    trimmedStart.startsWith("- ") || trimmedStart.startsWith("* ") -> {
                        val indent = rawLine.length - trimmedStart.length
                        " ".repeat(indent) + "• " + trimmedStart.drop(2)
                    }
                    else -> rawLine
                }
                appendInlineMarkdown(normalizedLine)
            }
            if (lineIdx < lines.lastIndex) {
                append('\n')
            }
        }
    }
}

private val CODE_FENCE_REGEX = Regex("```[a-zA-Z0-9_-]*\\r?\\n?")
private val BLOCK_LATEX_REGEX = Regex("\\$\\$([^$]+)\\$\\$")
private val INLINE_LATEX_REGEX = Regex("(?<!\\\\)\\$([^$\\n]+)\\$")
private val MD_HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val INLINE_MD_TOKEN_REGEX = Regex("(\\*\\*[^*\\n]+\\*\\*|__[^_\\n]+__|`[^`\\n]+`|\\*[^*\\n]+\\*)")

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String) {
    var cursor = 0
    for (match in INLINE_MD_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(token.substring(2, token.length - 2))
                pop()
            }
            token.startsWith("__") && token.endsWith("__") && token.length > 4 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(token.substring(2, token.length - 2))
                pop()
            }
            token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
                append(token.substring(1, token.length - 1))
                pop()
            }
            token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(token.substring(1, token.length - 1))
                pop()
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun buildCdzDarkThemeJs(enabled: Boolean): String {
    if (!enabled) {
        return """
            (function() {
                var el = document.getElementById('mesh-expressive-dark-theme');
                if (el && el.parentNode) el.parentNode.removeChild(el);
                if (document.documentElement) {
                    document.documentElement.style.colorScheme = '';
                }
            })();
        """.trimIndent()
    }
    return """
        (function() {
            var styleId = 'mesh-expressive-dark-theme';
            var css = [
                'html {',
                '  filter: invert(0.92) hue-rotate(180deg) !important;',
                '  background-color: #eceef2 !important;',
                '  color-scheme: dark !important;',
                '}',
                'img:not([src*=".svg"]):not(.katex img):not(.math img),',
                'picture, video, canvas, iframe,',
                '[style*="background-image"]:not(.katex *):not(.mjx-container *) {',
                '  filter: invert(1) hue-rotate(180deg) !important;',
                '}'
            ].join('\n');
            var el = document.getElementById(styleId);
            if (!el) {
                el = document.createElement('style');
                el.id = styleId;
                el.type = 'text/css';
                (document.head || document.documentElement).appendChild(el);
            }
            if (el.textContent !== css) {
                el.textContent = css;
            }
        })();
    """.trimIndent()
}

private fun buildCdzNetworkHookJs(): String {
    return """
        (function() {
            if (window.__meshFetchHooked) return;
            window.__meshFetchHooked = true;

            function hasChallengeTasks(obj) {
                if (!obj || typeof obj !== 'object') return false;
                if (Array.isArray(obj.challenge_test_groups) && obj.challenge_test_groups.length > 0) return true;
                if (Array.isArray(obj.test_groups) && obj.test_groups.length > 0) return true;
                if (Array.isArray(obj.groups) && obj.groups.length > 0) return true;
                if (Array.isArray(obj.challenge_tasks) && obj.challenge_tasks.length > 0) return true;
                if (Array.isArray(obj.tasks) && obj.tasks.length > 0) return true;
                return false;
            }

            function tryCaptureChallengePayload(url, rawText) {
                try {
                    if (!rawText || typeof rawText !== 'string') return;
                    var trimmed = rawText.trim();
                    if (trimmed.charAt(0) !== '{' && trimmed.charAt(0) !== '[') return;
                    var u = String(url || '');
                    var isChallengeApi = u.indexOf('/webtests/exam/rest/secure/challenge/') !== -1 ||
                        u.indexOf('/exam/rest/secure/challenge/') !== -1 ||
                        u.indexOf('/challenge/') !== -1;
                    if (!isChallengeApi &&
                        trimmed.indexOf('challenge_test_groups') === -1 &&
                        trimmed.indexOf('challenge_tasks') === -1 &&
                        trimmed.indexOf('test_groups') === -1) return;
                    var parsed = JSON.parse(trimmed);
                    var candidate = (parsed && parsed.data && hasChallengeTasks(parsed.data))
                        ? parsed.data
                        : ((parsed && parsed.payload && hasChallengeTasks(parsed.payload))
                            ? parsed.payload
                            : parsed);
                    if (hasChallengeTasks(candidate)) {
                        window.__meshCapturedChallengeJson = candidate;
                        window.__meshCapturedChallengeUrl = u;
                    }
                } catch (e) {}
            }

            if (typeof window.fetch === 'function') {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                    var reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                    return origFetch.apply(this, arguments).then(function(response) {
                        try {
                            var respUrl = (response && response.url) ? response.url : reqUrl;
                            var ct = (response && response.headers && response.headers.get) ? (response.headers.get('content-type') || '') : '';
                            if ((respUrl && respUrl.indexOf('/challenge/') !== -1 || ct.indexOf('json') !== -1) && response && response.clone) {
                                response.clone().text().then(function(txt) {
                                    tryCaptureChallengePayload(respUrl, txt);
                                }).catch(function() {});
                            }
                        } catch (e) {}
                        return response;
                    });
                };
            }

            if (window.XMLHttpRequest && XMLHttpRequest.prototype) {
                var origOpen = XMLHttpRequest.prototype.open;
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.open = function(method, url) {
                    this.__meshReqUrl = url ? String(url) : '';
                    return origOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function() {
                    var xhr = this;
                    if (!xhr.__meshLoadHooked) {
                        xhr.__meshLoadHooked = true;
                        xhr.addEventListener('load', function() {
                            try {
                                var respUrl = xhr.responseURL || xhr.__meshReqUrl || '';
                                var ct = (xhr.getResponseHeader && xhr.getResponseHeader('content-type')) || '';
                                if (respUrl && (respUrl.indexOf('/challenge/') !== -1 || ct.indexOf('json') !== -1)) {
                                    if (xhr.responseType === '' || xhr.responseType === 'text') {
                                        tryCaptureChallengePayload(respUrl, xhr.responseText);
                                    } else if (xhr.responseType === 'json' && xhr.response) {
                                        tryCaptureChallengePayload(respUrl, JSON.stringify(xhr.response));
                                    }
                                }
                            } catch (e) {}
                        });
                    }
                    return origSend.apply(this, arguments);
                };
            }
        })();
    """.trimIndent()
}

private fun buildCdzExtractionJs(nonce: String): String {
    val safeNonce = JSONObject.quote(nonce)
    return """
        (function() {
            var NONCE = $safeNonce;
            var DOLLAR = String.fromCharCode(36);
            var ORIGIN = window.location.origin || 'https://uchebnik.mos.ru';

            function resolveUrl(u) {
                if (!u) return '';
                var s = String(u).trim();
                if (!s) return '';
                if (s.indexOf('data:') === 0 || s.indexOf('http://') === 0 || s.indexOf('https://') === 0) return s;
                if (s.indexOf('//') === 0) return window.location.protocol + s;
                if (s.charAt(0) === '/') return ORIGIN + s;
                return ORIGIN + '/' + s;
            }

            function normalizeRichNodes(root) {
                if (!root) return;
                var katexAnns = root.querySelectorAll('annotation[encoding="application/x-tex"]');
                for (var k = 0; k < katexAnns.length; k++) {
                    var katexRoot = katexAnns[k].closest('.katex')
                        || katexAnns[k].closest('mjx-container')
                        || katexAnns[k].closest('math')
                        || katexAnns[k].parentElement;
                    var texVal = (katexAnns[k].textContent || '').trim();
                    if (katexRoot && texVal && katexRoot.parentNode) {
                        katexRoot.replaceWith(document.createTextNode(' ' + DOLLAR + texVal + DOLLAR + ' '));
                    }
                }

                var mathAriaNodes = root.querySelectorAll('.katex[aria-label], mjx-container[aria-label], [role="math"][aria-label]');
                for (var m = 0; m < mathAriaNodes.length; m++) {
                    var mNode = mathAriaNodes[m];
                    if (!mNode.parentNode) continue;
                    var mLabel = (mNode.getAttribute('aria-label') || '').trim();
                    if (mLabel) {
                        mNode.replaceWith(document.createTextNode(' ' + mLabel + ' '));
                    }
                }

                var scripts = root.querySelectorAll('sup, sub');
                for (var s = scripts.length - 1; s >= 0; s--) {
                    var node = scripts[s];
                    if (!node || !node.parentNode) continue;
                    var tag = node.tagName.toLowerCase();
                    var prefix = (tag === 'sup') ? '^' : '_';
                    var content = (node.textContent || '').replace(/\s+/g, ' ').trim();
                    if (!content) {
                        node.replaceWith(document.createTextNode(''));
                        continue;
                    }
                    var formatted = /^(?:\d+|[a-zA-Zа-яА-ЯёЁ])$/.test(content)
                        ? (prefix + content)
                        : (prefix + '(' + content + ')');
                    node.replaceWith(document.createTextNode(formatted));
                }
            }

            function stripHtml(raw) {
                if (raw === null || raw === undefined) return '';
                var str = String(raw);
                if (!str) return '';
                var div = document.createElement('div');
                div.innerHTML = str;

                normalizeRichNodes(div);

                var imgs = div.querySelectorAll('img');
                for (var i = 0; i < imgs.length; i++) {
                    var alt = imgs[i].getAttribute('data-tex') || imgs[i].getAttribute('data-latex') || imgs[i].getAttribute('alt') || '';
                    if (alt) {
                        imgs[i].replaceWith(document.createTextNode(' ' + alt + ' '));
                    }
                }
                return (div.innerText || div.textContent || '').replace(/\s+/g, ' ').trim();
            }

            var imageRegistry = [];
            var imageMap = {};
            function isIgnoredImageUrl(u) {
                if (!u) return true;
                var low = String(u).toLowerCase();
                if (low.indexOf('data:image/svg') === 0) return true;
                if (/\.svg(\?|#|$)/.test(low)) return true;
                if (/(avatar|favicon|logo|sprite|\/icons\/|userpic|profile[-_]?pic)/.test(low)) return true;
                return false;
            }
            function registerImage(rawUrl, taskNum) {
                var abs = resolveUrl(rawUrl);
                if (!abs || isIgnoredImageUrl(abs)) return '';
                if (!imageMap[abs]) {
                    var idx = imageRegistry.length + 1;
                    imageMap[abs] = { url: abs, index: idx, tag: 'Изображение ' + idx, tasks: [] };
                    imageRegistry.push(imageMap[abs]);
                }
                if (taskNum !== undefined && taskNum !== null && imageMap[abs].tasks.indexOf(taskNum) === -1) {
                    imageMap[abs].tasks.push(taskNum);
                }
                return imageMap[abs].tag;
            }

            function collectHtmlImages(rawHtml, taskNum, targetTags) {
                if (!rawHtml || String(rawHtml).indexOf('<img') === -1) return;
                var div = document.createElement('div');
                div.innerHTML = String(rawHtml);
                var imgs = div.querySelectorAll('img');
                for (var i = 0; i < imgs.length; i++) {
                    var src = imgs[i].getAttribute('src');
                    if (src && !imgs[i].getAttribute('data-tex') && !imgs[i].getAttribute('data-latex')) {
                        var tag = registerImage(src, taskNum);
                        if (tag && targetTags.indexOf(tag) === -1) targetTags.push(tag);
                    }
                }
            }

            function extractContentBlocks(blocks, taskNum, targetTags) {
                if (!Array.isArray(blocks)) return '';
                var out = [];
                for (var i = 0; i < blocks.length; i++) {
                    var b = blocks[i];
                    if (!b) continue;
                    var bType = b.type || '';
                    if (bType === 'content/math' || (!bType && (b.tex || b.latex || b.formula))) {
                        var tex = stripHtml(b.content || b.tex || b.latex || b.formula || '');
                        if (tex) out.push(DOLLAR + tex + DOLLAR);
                    } else if (bType === 'content/atomic' || b.atomic_type) {
                        var aType = (b.atomic_type || 'file').toLowerCase();
                        var mediaUrl = b.relative_url || b.url || b.file_url || b.preview_url || '';
                        var desc = stripHtml(b.description || b.title || b.name || '');
                        if (aType === 'image' && mediaUrl) {
                            var tag = registerImage(mediaUrl, taskNum);
                            if (tag && targetTags.indexOf(tag) === -1) targetTags.push(tag);
                            out.push('[' + tag + (desc ? ': ' + desc : '') + ']');
                        } else if (desc) {
                            out.push('[' + aType + ': ' + desc + ']');
                        }
                    } else if (bType === 'content/table' && b.table) {
                        out.push(formatTableObject(b.table, null, taskNum, targetTags).markdown);
                    } else if (bType === 'content/link') {
                        var lText = stripHtml(b.text || b.title || '');
                        var lUrl = b.url || '';
                        if (lText || lUrl) out.push((lText ? lText + ' ' : '') + lUrl);
                    } else {
                        var rawHtml = b.text || b.html || b.content || b.value || '';
                        collectHtmlImages(rawHtml, taskNum, targetTags);
                        var txt = stripHtml(rawHtml);
                        if (txt) out.push(txt);
                    }
                }
                return out.join(' ').trim();
            }

            function extractOptionRich(opt, taskNum, targetTags) {
                if (opt === null || opt === undefined) return { text: '', imageTag: '' };
                if (typeof opt === 'string' || typeof opt === 'number') {
                    return { text: stripHtml(opt), imageTag: '' };
                }
                var parts = [];
                var imgTag = '';

                var rawText = opt.text || opt.label || opt.title || opt.value || opt.name || opt.answer || opt.description || opt.html || opt.caption || '';
                if (rawText) {
                    collectHtmlImages(rawText, taskNum, targetTags);
                    var cleaned = stripHtml(rawText);
                    if (cleaned) parts.push(cleaned);
                }
                if (Array.isArray(opt.question_elements) && opt.question_elements.length > 0) {
                    var qElTxt = extractContentBlocks(opt.question_elements, taskNum, targetTags);
                    if (qElTxt && parts.indexOf(qElTxt) === -1) parts.push(qElTxt);
                }
                var optTex = opt.tex || opt.latex || opt.formula || opt.math || '';
                if (optTex) {
                    var cleanedTex = stripHtml(optTex);
                    if (cleanedTex && parts.indexOf(cleanedTex) === -1) parts.push(DOLLAR + cleanedTex + DOLLAR);
                }
                if (Array.isArray(opt.content) && opt.content.length > 0) {
                    var cTxt = extractContentBlocks(opt.content, taskNum, targetTags);
                    if (cTxt && parts.indexOf(cTxt) === -1) parts.push(cTxt);
                } else if (typeof opt.content === 'string') {
                    collectHtmlImages(opt.content, taskNum, targetTags);
                    var sc = stripHtml(opt.content);
                    if (sc && parts.indexOf(sc) === -1) parts.push(sc);
                }
                if (opt.date_interval) {
                    var di = opt.date_interval;
                    var fromStr = formatDateItem(di.start || di.from || di);
                    var toStr = di.end || di.to ? formatDateItem(di.end || di.to) : '';
                    var dStr = toStr ? (fromStr + ' - ' + toStr) : fromStr;
                    if (dStr) parts.push(dStr);
                }
                if (opt.atomic && opt.atomic.relative_url) {
                    imgTag = registerImage(opt.atomic.relative_url, taskNum);
                    if (imgTag && targetTags.indexOf(imgTag) === -1) targetTags.push(imgTag);
                }
                var directUrl = opt.relative_url || opt.preview_url || opt.file_url || opt.image_url || '';
                if (!imgTag && directUrl) {
                    imgTag = registerImage(directUrl, taskNum);
                    if (imgTag && targetTags.indexOf(imgTag) === -1) targetTags.push(imgTag);
                }
                if (Array.isArray(opt.files)) {
                    for (var f = 0; f < opt.files.length; f++) {
                        var fileObj = opt.files[f];
                        if (fileObj && (fileObj.relative_url || fileObj.preview_url || fileObj.file_url)) {
                            var fTag = registerImage(fileObj.relative_url || fileObj.preview_url || fileObj.file_url, taskNum);
                            if (fTag && targetTags.indexOf(fTag) === -1) targetTags.push(fTag);
                            if (!imgTag) imgTag = fTag;
                        }
                    }
                }
                return { text: parts.join(' ').trim(), imageTag: imgTag };
            }

            function formatDateItem(d) {
                if (!d || typeof d !== 'object') return '';
                var chunks = [];
                if (d.day !== null && d.day !== undefined && d.day !== '') chunks.push(String(d.day).padStart(2, '0'));
                if (d.month !== null && d.month !== undefined && d.month !== '') chunks.push(String(d.month).padStart(2, '0'));
                if (d.year !== null && d.year !== undefined && d.year !== '') chunks.push(String(d.year) + (d.before_our_era ? ' до н.э.' : ''));
                return chunks.join('.');
            }

            function formatTableObject(table, cellTypes, taskNum, targetTags) {
                if (!table || typeof table !== 'object') return { rows: [], cellOptions: [], markdown: '' };
                var rowCount = table.rows || 0;
                var colCount = table.columns || 0;
                var cells = table.cells || {};
                var rowsOut = [];
                var cellOptionsOut = [];
                var mdLines = [];

                var rowKeys = Object.keys(cells).map(Number).sort(function(a, b) { return a - b; });
                if (rowCount === 0 && rowKeys.length > 0) rowCount = rowKeys[rowKeys.length - 1] + 1;

                for (var r = 0; r < rowCount; r++) {
                    var rowCells = cells[r] || cells[String(r)] || {};
                    var colKeys = Object.keys(rowCells).map(Number).sort(function(a, b) { return a - b; });
                    var maxC = colCount || (colKeys.length > 0 ? colKeys[colKeys.length - 1] + 1 : 0);
                    var rowArr = [];
                    for (var c = 0; c < maxC; c++) {
                        var cell = rowCells[c] || rowCells[String(c)];
                        var cType = cellTypes && cellTypes[r] ? cellTypes[r][c] : '';
                        var cellText = '';
                        if (cell) {
                            if (Array.isArray(cell.content) && cell.content.length > 0) {
                                cellText = extractContentBlocks(cell.content, taskNum, targetTags);
                            }
                            var tVal = stripHtml(cell.text || cell.value || '');
                            if (tVal) cellText = cellText ? (cellText + ' ' + tVal) : tVal;
                            if (Array.isArray(cell.options) && cell.options.length > 0) {
                                var parsedOpts = cell.options.map(function(o) { return extractOptionRich(o, taskNum, targetTags); });
                                cellOptionsOut.push({ cell: '[' + (r + 1) + ':' + (c + 1) + ']', options: parsedOpts });
                                if (!cellText) cellText = '[Выбор в [' + (r + 1) + ':' + (c + 1) + ']]';
                            }
                        }
                        if (!cellText && cType === 'manual_input') {
                            cellText = '[Ввод ' + (r + 1) + ':' + (c + 1) + ']';
                        }
                        rowArr.push(cellText || '');
                    }
                    rowsOut.push(rowArr);
                    mdLines.push('| ' + rowArr.map(function(v) { return v || '-'; }).join(' | ') + ' |');
                }
                return { rows: rowsOut, cellOptions: cellOptionsOut, markdown: mdLines.join('\n') };
            }

            function injectGapMarkers(rawText, answer, gapCounter) {
                var replaced = rawText;
                if (replaced.indexOf('%%') !== -1) {
                    while (replaced.indexOf('%%') !== -1) {
                        gapCounter.count++;
                        replaced = replaced.replace('%%', '[Пропуск ' + gapCounter.count + ']');
                    }
                }
                return replaced;
            }

            function extractQuestionText(task, num, targetTags) {
                var parts = [];
                var gapCounter = { count: 0 };
                var ans = task.answer || {};
                if (Array.isArray(task.question_elements)) {
                    for (var i = 0; i < task.question_elements.length; i++) {
                        var el = task.question_elements[i];
                        if (!el) continue;
                        var elType = el.type || '';
                        if (elType === 'content/math') {
                            var mTex = stripHtml(el.content || el.tex || el.latex || el.formula || '');
                            if (mTex) parts.push(DOLLAR + mTex + DOLLAR);
                        } else if (elType === 'content/atomic' || el.atomic_type) {
                            var aType = (el.atomic_type || 'file').toLowerCase();
                            var mediaUrl = el.relative_url || el.url || el.file_url || el.preview_url || '';
                            var desc = stripHtml(el.description || el.title || el.name || '');
                            if (aType === 'image' && mediaUrl) {
                                var tag = registerImage(mediaUrl, num);
                                if (tag && targetTags.indexOf(tag) === -1) targetTags.push(tag);
                                parts.push('[' + tag + (desc ? ': ' + desc : '') + ']');
                            } else if (desc) {
                                parts.push('[' + aType + ': ' + desc + ']');
                            }
                        } else if (elType === 'content/table' && el.table) {
                            var md = formatTableObject(el.table, null, num, targetTags).markdown;
                            if (md) parts.push(md);
                        } else if (elType === 'content/link') {
                            var lt = stripHtml(el.text || el.title || '');
                            var lu = el.url || '';
                            if (lt || lu) parts.push((lt ? lt + ' ' : '') + lu);
                        } else {
                            var raw = el.text || el.html || el.value || '';
                            if (Array.isArray(el.content) && el.content.length > 0) {
                                var nested = extractContentBlocks(el.content, num, targetTags);
                                if (nested) parts.push(injectGapMarkers(nested, ans, gapCounter));
                            } else if (typeof el.content === 'string' && !raw) {
                                raw = el.content;
                            }
                            if (raw) {
                                collectHtmlImages(raw, num, targetTags);
                                var cleaned = stripHtml(raw);
                                if (cleaned) parts.push(injectGapMarkers(cleaned, ans, gapCounter));
                            }
                            var formula = el.tex || el.latex || el.formula || el.alt || '';
                            if (formula) {
                                var cf = stripHtml(formula);
                                if (cf && parts.indexOf(cf) === -1) parts.push(DOLLAR + cf + DOLLAR);
                            }
                        }
                    }
                }
                if (parts.length === 0) {
                    var fbRaw = task.text || task.question || task.description || '';
                    collectHtmlImages(fbRaw, num, targetTags);
                    var fb = stripHtml(fbRaw);
                    if (fb) parts.push(injectGapMarkers(fb, ans, gapCounter));
                }
                return parts.join('\n').trim();
            }

            function buildStructuredTask(t, idx, groupTitle) {
                var num = (t.taskNum !== undefined && t.taskNum !== null && String(t.taskNum).length > 0)
                    ? String(t.taskNum)
                    : ((t.task_order !== undefined && t.task_order !== null && Number(t.task_order) > 0)
                        ? String(t.task_order)
                        : String(idx + 1));
                var ans = t.answer || {};
                var aType = ans.type || t.answerType || '';
                var targetTags = [];

                var qText = extractQuestionText(t, num, targetTags);
                var item = {
                    number: num,
                    groupTitle: groupTitle || '',
                    answerType: aType,
                    text: qText
                };

                if (ans.text_input_rules) {
                    item.inputRule = String(ans.text_input_rules);
                }

                if (ans.background_image) {
                    var bgUrl = typeof ans.background_image === 'string'
                        ? ans.background_image
                        : (ans.background_image.relative_url || ans.background_image.url || ans.background_image.preview_url || '');
                    if (bgUrl) {
                        var bgTag = registerImage(bgUrl, num);
                        if (bgTag && targetTags.indexOf(bgTag) === -1) targetTags.push(bgTag);
                    }
                }

                var rawOpts = Array.isArray(ans.options) ? ans.options : [];
                if (aType === 'answer/match' || aType === 'answer/match/timeline' || aType === 'answer/match/rebus') {
                    var left = [];
                    var right = [];
                    for (var m = 0; m < rawOpts.length; m++) {
                        var o = rawOpts[m];
                        if (!o) continue;
                        var rich = extractOptionRich(o, num, targetTags);
                        if (o.type === 'option_type/match/source' || o.type === 'option_type/match/timeline/date') {
                            left.push(rich);
                        } else {
                            right.push(rich);
                        }
                    }
                    item.matching = {
                        leftLabel: ans.source_label || (aType === 'answer/match/timeline' ? 'Даты' : 'Левая часть'),
                        rightLabel: ans.target_label || (aType === 'answer/match/timeline' ? 'События' : 'Правая часть'),
                        left: left,
                        right: right
                    };
                } else if (aType === 'answer/groups') {
                    var cats = [];
                    var gItems = [];
                    for (var g = 0; g < rawOpts.length; g++) {
                        var go = rawOpts[g];
                        if (!go) continue;
                        var gRich = extractOptionRich(go, num, targetTags);
                        if (go.type === 'option_type/group') cats.push(gRich);
                        else gItems.push(gRich);
                    }
                    item.groupsData = { categories: cats, items: gItems };
                } else if (aType === 'answer/order/multiple' && Array.isArray(ans.group_options)) {
                    item.orderGroups = ans.group_options.map(function(grp, gi) {
                        var gTitle = stripHtml(grp.title || grp.text || grp.name || ('Группа ' + (gi + 1)));
                        var gOpts = Array.isArray(grp.options)
                            ? grp.options.map(function(o) { return extractOptionRich(o, num, targetTags); })
                            : [];
                        return { title: gTitle, options: gOpts };
                    });
                } else if (aType === 'answer/table') {
                    var tableOpt = rawOpts.find(function(o) { return o && o.table; }) || rawOpts[0];
                    if (tableOpt && tableOpt.table) {
                        item.tableData = formatTableObject(tableOpt.table, ans.cell_types, num, targetTags);
                    }
                } else if (aType === 'answer/grid' && Array.isArray(ans.cells)) {
                    var gridRowsMap = {};
                    var gridCellOpts = [];
                    for (var cIdx = 0; cIdx < ans.cells.length; cIdx++) {
                        var cell = ans.cells[cIdx];
                        if (!cell) continue;
                        var r = cell.row !== undefined ? cell.row : 0;
                        var c = cell.column !== undefined ? cell.column : 0;
                        if (!gridRowsMap[r]) gridRowsMap[r] = {};
                        var cTxt = stripHtml(cell.text || cell.value || '');
                        if (Array.isArray(cell.options) && cell.options.length > 0) {
                            gridCellOpts.push({
                                cell: '[' + (r + 1) + ':' + (c + 1) + ']',
                                options: cell.options.map(function(o) { return extractOptionRich(o, num, targetTags); })
                            });
                            if (!cTxt) cTxt = '[Выбор ' + (r + 1) + ':' + (c + 1) + ']';
                        } else if (!cTxt && cell.input_type === 'manual_input') {
                            cTxt = '[Ввод ' + (r + 1) + ':' + (c + 1) + ']';
                        }
                        gridRowsMap[r][c] = cTxt;
                    }
                    var gRowKeys = Object.keys(gridRowsMap).map(Number).sort(function(a, b) { return a - b; });
                    var gridRows = gRowKeys.map(function(rk) {
                        var ck = Object.keys(gridRowsMap[rk]).map(Number).sort(function(a, b) { return a - b; });
                        return ck.map(function(ci) { return gridRowsMap[rk][ci]; });
                    });
                    item.tableData = { rows: gridRows, cellOptions: gridCellOpts };
                } else {
                    if (rawOpts.length > 0) {
                        item.options = rawOpts.map(function(o) { return extractOptionRich(o, num, targetTags); });
                    }
                    if (Array.isArray(ans.text_position) && ans.text_position.length > 0) {
                        var sortedGaps = ans.text_position.slice().sort(function(a, b) { return (a.position || 0) - (b.position || 0); });
                        item.gaps = sortedGaps.map(function(tp, gi) {
                            var tpOpts = Array.isArray(tp.options)
                                ? tp.options.map(function(o) { return extractOptionRich(o, num, targetTags); })
                                : [];
                            return { positionIndex: gi + 1, options: tpOpts };
                        });
                    }
                    if (Array.isArray(ans.image_gaps_positions) && ans.image_gaps_positions.length > 0) {
                        item.imageGaps = ans.image_gaps_positions.map(function(zp, zi) {
                            var coords = zp.coordinates ? ('x=' + Math.round(zp.coordinates.x_coordinate || 0) + '%, y=' + Math.round(zp.coordinates.y_coordinate || 0) + '%') : '';
                            return { label: 'Зона ' + (zi + 1) + (coords ? ' (' + coords + ')' : '') };
                        });
                    }
                }

                if (targetTags.length > 0) {
                    item.imageTags = targetTags;
                }
                return item;
            }

            function collectCandidateDocsAndWindows() {
                var wins = [window];
                try {
                    var iframes = document.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        try {
                            if (iframes[i].contentWindow && iframes[i].contentDocument) {
                                wins.push(iframes[i].contentWindow);
                            }
                        } catch (e) {}
                    }
                } catch (e) {}
                return wins;
            }

            function findReduxStoreInWin(win) {
                var doc = win.document;
                if (!doc) return null;
                var root = doc.getElementById('app') || doc.getElementById('root') || doc.body;
                if (!root) return null;
                var keys = Object.keys(root);
                var startFiber = null;
                for (var i = 0; i < keys.length; i++) {
                    if (keys[i].indexOf('__reactContainer${'$'}') === 0 || keys[i].indexOf('__reactFiber${'$'}') === 0 || keys[i].indexOf('__reactInternalInstance${'$'}') === 0) {
                        startFiber = root[keys[i]];
                        break;
                    }
                }
                if (!startFiber) return null;
                if (startFiber.current && !startFiber.child) startFiber = startFiber.current;
                var queue = [startFiber];
                var visited = 0;
                while (queue.length > 0 && visited < 6000) {
                    var node = queue.shift();
                    visited++;
                    if (!node) continue;
                    var mp = node.memoizedProps;
                    if (mp) {
                        if (mp.store && typeof mp.store.getState === 'function') return mp.store;
                        if (mp.value && mp.value.store && typeof mp.value.store.getState === 'function') return mp.value.store;
                    }
                    var sn = node.stateNode;
                    if (sn && sn.store && typeof sn.store.getState === 'function') return sn.store;
                    if (node.child) queue.push(node.child);
                    if (node.sibling) queue.push(node.sibling);
                }
                return null;
            }

            function findAttemptInState(state) {
                if (!state || typeof state !== 'object') return null;
                if (state.PLAYER && state.PLAYER.challengeCurrentAttempt) return state.PLAYER.challengeCurrentAttempt;
                if (state.challengeCurrentAttempt) return state.challengeCurrentAttempt;
                if (state.challenge_test_groups || state.challenge_tasks) return state;
                var keys = Object.keys(state);
                for (var i = 0; i < keys.length; i++) {
                    var slice = state[keys[i]];
                    if (!slice || typeof slice !== 'object') continue;
                    if (slice.challengeCurrentAttempt) return slice.challengeCurrentAttempt;
                    if (slice.currentAttempt) return slice.currentAttempt;
                    if (slice.attempt && (slice.attempt.challenge_test_groups || slice.attempt.groups || slice.attempt.tasks)) return slice.attempt;
                    if (slice.challenge_test_groups || slice.challenge_tasks) return slice;
                }
                return null;
            }

            function extractTasksFromCapturedObject(obj) {
                if (!obj || typeof obj !== 'object') return [];
                var out = [];
                var groups = obj.challenge_test_groups || obj.test_groups || obj.groups;
                if (Array.isArray(groups) && groups.length > 0) {
                    var seq = 0;
                    for (var gIdx = 0; gIdx < groups.length; gIdx++) {
                        var g = groups[gIdx];
                        if (!g) continue;
                        var gTitle = g.title || g.name || '';
                        if (!gTitle && g.test_group_num !== undefined && g.test_group_num !== null) {
                            gTitle = 'Блок ' + g.test_group_num;
                        }
                        gTitle = gTitle ? stripHtml(gTitle) : '';
                        var gTasks = g.challenge_tasks || g.tasks || [];
                        if (Array.isArray(gTasks)) {
                            for (var tIdx = 0; tIdx < gTasks.length; tIdx++) {
                                var t = gTasks[tIdx];
                                if (!t) continue;
                                out.push(buildStructuredTask(t, seq, gTitle));
                                seq++;
                            }
                        }
                    }
                } else {
                    var flatTasks = obj.challenge_tasks || obj.tasks;
                    if (Array.isArray(flatTasks) && flatTasks.length > 0) {
                        for (var ti = 0; ti < flatTasks.length; ti++) {
                            if (flatTasks[ti]) out.push(buildStructuredTask(flatTasks[ti], ti, ''));
                        }
                    }
                }
                return out;
            }

            var candidateWindows = collectCandidateDocsAndWindows();
            var tasks = [];
            var source = 'none';
            for (var wi = 0; wi < candidateWindows.length && tasks.length === 0; wi++) {
                try {
                    var captured = candidateWindows[wi].__meshCapturedChallengeJson;
                    if (typeof captured === 'string') {
                        captured = JSON.parse(captured);
                    }
                    if (captured) {
                        tasks = extractTasksFromCapturedObject(captured);
                        if (tasks.length > 0) source = 'api_intercept';
                    }
                } catch (e) {}
            }

            if (tasks.length === 0) {
                for (var rwi = 0; rwi < candidateWindows.length && tasks.length === 0; rwi++) {
                    var store = findReduxStoreInWin(candidateWindows[rwi]);
                    if (store) {
                        try {
                            var state = store.getState();
                            var attempt = findAttemptInState(state);
                            if (attempt) {
                                tasks = extractTasksFromCapturedObject(attempt);
                                if (tasks.length > 0) source = 'redux';
                            }
                        } catch (e) {}
                    }
                }
            }

            if (tasks.length === 0) {
                function isUiChromeImage(im) {
                    if (!im) return true;
                    if (im.closest && im.closest('header, nav, aside, footer, [role="banner"], [role="navigation"], [class*="avatar"], [class*="Avatar"], [class*="profile"], [class*="Profile"], [class*="header"], [class*="Header"], [class*="menu"], [class*="Menu"], [class*="toolbar"], [class*="Toolbar"], [class*="icon"], [class*="Icon"], [class*="logo"], [class*="Logo"]')) {
                        return true;
                    }
                    var alt = (im.alt || '').toLowerCase();
                    if (/(аватар|avatar|профил|logo|логотип|иконк)/.test(alt)) return true;
                    return false;
                }
                var docs = [document];
                try {
                    for (var cw = 0; cw < candidateWindows.length; cw++) {
                        if (candidateWindows[cw] && candidateWindows[cw].document && docs.indexOf(candidateWindows[cw].document) === -1) {
                            docs.push(candidateWindows[cw].document);
                        }
                    }
                } catch (e) {}
                var selectors = [
                    '[data-testid*="question"]',
                    '[data-testid*="task"]',
                    '[class*="question"]',
                    '[class*="Question"]',
                    '[class*="task-item"]',
                    '[class*="TaskItem"]'
                ];
                var nodes = [];
                for (var dIdx = 0; dIdx < docs.length && nodes.length === 0; dIdx++) {
                    for (var si = 0; si < selectors.length; si++) {
                        var found = docs[dIdx].querySelectorAll(selectors[si]);
                        if (found && found.length > 0) {
                            nodes = Array.from(found);
                            break;
                        }
                    }
                }
                if (nodes.length > 0) {
                    source = 'dom';
                    nodes.forEach(function(el, idx) {
                        var clone = el.cloneNode(true);
                        normalizeRichNodes(clone);
                        var imgs = el.querySelectorAll('img');
                        var tags = [];
                        for (var ii = 0; ii < imgs.length; ii++) {
                            var im = imgs[ii];
                            if (!isUiChromeImage(im) && (im.naturalWidth >= 64 && im.naturalHeight >= 48)) {
                                var tg = registerImage(im.currentSrc || im.src, idx + 1);
                                if (tg && tags.indexOf(tg) === -1) tags.push(tg);
                            }
                        }
                        var text = (clone.innerText || clone.textContent || '').replace(/\s+/g, ' ').trim();
                        if (text.length > 0 || tags.length > 0) {
                            var domTask = { number: String(idx + 1), text: text };
                            if (tags.length > 0) domTask.imageTags = tags;
                            tasks.push(domTask);
                        }
                    });
                } else {
                    for (var dIdx2 = 0; dIdx2 < docs.length; dIdx2++) {
                        var allDomImgs = docs[dIdx2].querySelectorAll('img');
                        for (var di = 0; di < allDomImgs.length; di++) {
                            var dim = allDomImgs[di];
                            if (!isUiChromeImage(dim) && (dim.naturalWidth >= 100 && dim.naturalHeight >= 80) && dim.src) {
                                registerImage(dim.currentSrc || dim.src, 1);
                            }
                        }
                    }
                }
            }

            function fetchImageAsDataUrl(url) {
                var ctrl = (typeof AbortController !== 'undefined') ? new AbortController() : null;
                var timer = ctrl ? setTimeout(function() { try { ctrl.abort(); } catch (e) {} }, 5000) : null;
                var opts = ctrl ? { credentials: 'include', signal: ctrl.signal } : { credentials: 'include' };
                return fetch(url, opts).then(function(resp) {
                    if (timer) clearTimeout(timer);
                    if (!resp.ok) throw new Error('HTTP ' + resp.status);
                    return resp.blob();
                }).then(function(blob) {
                    return new Promise(function(resolve) {
                        var reader = new FileReader();
                        reader.onloadend = function() { resolve(typeof reader.result === 'string' ? reader.result : ''); };
                        reader.onerror = function() { resolve(''); };
                        reader.readAsDataURL(blob);
                    });
                }).catch(function() {
                    return new Promise(function(resolve) {
                        try {
                            var img = new Image();
                            img.crossOrigin = 'anonymous';
                            img.onload = function() {
                                try {
                                    var canvas = document.createElement('canvas');
                                    canvas.width = img.naturalWidth || img.width;
                                    canvas.height = img.naturalHeight || img.height;
                                    canvas.getContext('2d').drawImage(img, 0, 0);
                                    resolve(canvas.toDataURL('image/png'));
                                } catch (err) { resolve(''); }
                            };
                            img.onerror = function() { resolve(''); };
                            img.src = url;
                        } catch (e) { resolve(''); }
                    });
                });
            }

            var limitedImages = imageRegistry.slice(0, 8);
            Promise.all(limitedImages.map(function(entry) {
                if (entry.url.indexOf('data:') === 0) {
                    return Promise.resolve({ url: entry.url, dataUrl: entry.url, tag: entry.tag, tasks: entry.tasks });
                }
                return fetchImageAsDataUrl(entry.url).then(function(dataUrl) {
                    return { url: entry.url, dataUrl: dataUrl || '', tag: entry.tag, tasks: entry.tasks };
                });
            })).then(function(resolvedImages) {
                var payload = JSON.stringify({
                    title: document.title || '',
                    url: window.location.href || '',
                    source: source,
                    tasks: tasks,
                    images: resolvedImages,
                    rawText: tasks.length === 0 ? ((document.body && document.body.innerText) ? document.body.innerText.trim() : '') : ''
                });
                if (window.MeshCdzBridge && typeof window.MeshCdzBridge.onTasksExtracted === 'function') {
                    window.MeshCdzBridge.onTasksExtracted(NONCE, payload);
                }
            }).catch(function() {
                var payload = JSON.stringify({
                    title: document.title || '',
                    url: window.location.href || '',
                    source: source,
                    tasks: tasks,
                    images: limitedImages.map(function(e) { return { url: e.url, dataUrl: '', tag: e.tag, tasks: e.tasks }; }),
                    rawText: tasks.length === 0 ? ((document.body && document.body.innerText) ? document.body.innerText.trim() : '') : ''
                });
                if (window.MeshCdzBridge && typeof window.MeshCdzBridge.onTasksExtracted === 'function') {
                    window.MeshCdzBridge.onTasksExtracted(NONCE, payload);
                }
            });
        })();
    """.trimIndent()
}
