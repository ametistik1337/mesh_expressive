package ru.mesh.expressive.ui.screens

import ru.mesh.expressive.ui.components.ExpressiveIconButton

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import ru.mesh.expressive.ui.components.Button
import ru.mesh.expressive.ui.components.OutlinedButton
import ru.mesh.expressive.ui.components.TextButton
import ru.mesh.expressive.ui.components.IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import ru.mesh.expressive.ui.components.M3CircularWavyLoader
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

enum class AuthScreenState {
    WELCOME_LANDING, WEBVIEW_LOGIN, OAUTH_WAITING, MANUAL_TOKEN, QR_LOGIN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    viewModel: MeshMainViewModel,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    var screenState by rememberSaveable { mutableStateOf(AuthScreenState.WELCOME_LANDING) }
    var manualToken by remember { mutableStateOf("") }
    var showHowItWorksDialog by remember { mutableStateOf(false) }

    val isOAuthLoading by viewModel.isOAuthLoading.collectAsState()
    val oAuthError by viewModel.oAuthError.collectAsState()
    val authWebViewUrl by viewModel.authWebViewUrl.collectAsState()
    val selectedRegion by viewModel.selectedRegion.collectAsState()
    val pendingAuthQrLogin by viewModel.pendingAuthQrLogin.collectAsState()
    var lastUseEsia by rememberSaveable { mutableStateOf(true) }
    var showRegionPicker by remember { mutableStateOf(false) }
    var isRegionSpotlight by rememberSaveable { mutableStateOf(!viewModel.sessionManager.isLoggedIn) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pendingAuthQrLogin, selectedRegion.supportsQrLogin) {
        if (pendingAuthQrLogin) {
            if (selectedRegion.supportsQrLogin) {
                screenState = AuthScreenState.QR_LOGIN
            }
            viewModel.consumePendingAuthQrLogin()
        }
    }

    Scaffold(
        topBar = {
            if (screenState != AuthScreenState.WELCOME_LANDING || viewModel.sessionManager.isLoggedIn) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (screenState) {
                                AuthScreenState.WEBVIEW_LOGIN,
                                AuthScreenState.OAUTH_WAITING -> if (selectedRegion.usesMosRuOAuth) "Вход через mos.ru" else "Вход: ${selectedRegion.shortName}"
                                AuthScreenState.MANUAL_TOKEN -> "Импорт токена"
                                AuthScreenState.QR_LOGIN -> "Вход по QR-ссылке"
                                else -> "Вход в МЭШ"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        ExpressiveIconButton(tooltipText = "Назад", onClick = {
                            if (screenState != AuthScreenState.WELCOME_LANDING) {
                                viewModel.resetOAuthState()
                                screenState = AuthScreenState.WELCOME_LANDING
                            } else {
                                onAuthSuccess()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    actions = {
                        if (screenState == AuthScreenState.WEBVIEW_LOGIN) {
                            ExpressiveIconButton(tooltipText = "Открыть в браузере", onClick = {
                                screenState = AuthScreenState.OAUTH_WAITING
                                viewModel.startOAuthLogin(context, useEsia = lastUseEsia)
                            }) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Открыть в браузере")
                            }
                        }
                        ExpressiveIconButton(tooltipText = "Инструкция", onClick = { showHowItWorksDialog = true }) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Инструкция")
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            AnimatedContent(
                targetState = screenState,
                transitionSpec = {
                    (fadeIn(animationSpec = spring(dampingRatio = 1f, stiffness = 1600f)) +
                        slideInHorizontally(animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)) { it / 12 }) togetherWith
                        fadeOut(animationSpec = spring(dampingRatio = 1f, stiffness = 1600f))
                },
                label = "AuthScreenStateAnimation"
            ) { targetState ->
                when (targetState) {
                    AuthScreenState.WELCOME_LANDING -> {
                        WelcomeLandingView(
                            selectedRegion = selectedRegion,
                            isRegionSpotlight = isRegionSpotlight,
                            onDismissRegionSpotlight = { isRegionSpotlight = false },
                            onSelectRegionClick = { showRegionPicker = true },
                            onLoginPrimaryClick = {
                                isRegionSpotlight = false
                                lastUseEsia = true
                                if (selectedRegion.isGosuslugiProvider) {
                                    screenState = AuthScreenState.WEBVIEW_LOGIN
                                    viewModel.prepareAuthWebViewUrl(useEsia = true)
                                } else {
                                    screenState = AuthScreenState.OAUTH_WAITING
                                    viewModel.startOAuthLogin(context, useEsia = true)
                                }
                            },
                            onLoginKauthClick = {
                                isRegionSpotlight = false
                                lastUseEsia = false
                                screenState = AuthScreenState.OAUTH_WAITING
                                viewModel.startOAuthLogin(context, useEsia = false)
                            },
                            onQrLoginClick = {
                                isRegionSpotlight = false
                                screenState = AuthScreenState.QR_LOGIN
                            },
                            onContinueDemoClick = {
                                isRegionSpotlight = false
                                onAuthSuccess()
                            }
                        )
                    }

                    AuthScreenState.WEBVIEW_LOGIN -> {
                        InAppAuthWebView(
                            url = authWebViewUrl,
                            isLoading = isOAuthLoading,
                            error = oAuthError,
                            onDeepLinkCaptured = { uri ->
                                screenState = AuthScreenState.OAUTH_WAITING
                                viewModel.handleAuthDeepLink(uri, onSuccess = onAuthSuccess)
                            },
                            onRetry = { viewModel.prepareAuthWebViewUrl(useEsia = lastUseEsia) },
                            onOpenExternalBrowser = {
                                screenState = AuthScreenState.OAUTH_WAITING
                                viewModel.startOAuthLogin(context, useEsia = lastUseEsia)
                            }
                        )
                    }

                    AuthScreenState.OAUTH_WAITING -> {
                        OAuthWaitingView(
                            isLoading = isOAuthLoading,
                            error = oAuthError,
                            showInAppWebViewOption = true,
                            onRetry = { viewModel.startOAuthLogin(context, useEsia = lastUseEsia) },
                            onOpenInAppWebView = {
                                viewModel.resetOAuthState()
                                screenState = AuthScreenState.WEBVIEW_LOGIN
                                viewModel.prepareAuthWebViewUrl(useEsia = lastUseEsia)
                            },
                            onCancel = {
                                viewModel.resetOAuthState()
                                screenState = AuthScreenState.WELCOME_LANDING
                            }
                        )
                    }

                    AuthScreenState.MANUAL_TOKEN -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Manual Input Section
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cardBackdropBlur(ExpressiveCardShape),
                                shape = ExpressiveCardShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Ручной ввод токена",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Вставьте JWT токен (Bearer eyJ...) или auth_token вручную.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = manualToken,
                                        onValueChange = { manualToken = it },
                                        label = { Text("Токен МЭШ (Bearer / JWT)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        minLines = 2,
                                        maxLines = 4
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Button(
                                        onClick = {
                                            if (manualToken.isNotBlank()) {
                                                coroutineScope.launch {
                                                    viewModel.saveAuthToken(manualToken.trim())
                                                    onAuthSuccess()
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = PillShape,
                                        enabled = manualToken.isNotBlank()
                                    ) {
                                        Text("Авторизоваться")
                                    }
                                }
                            }
                        }
                    }

                    AuthScreenState.QR_LOGIN -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            QrLoginPanel(
                                savedCookies = viewModel.sessionManager.authCookies,
                                onToken = { token, jar ->
                                    viewModel.completeQrLogin(token, jar)
                                    onAuthSuccess()
                                },
                                onError = { }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHowItWorksDialog) {
        AlertDialog(
            onDismissRequest = { showHowItWorksDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Как работает вход?",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HowItWorksInfoItem(
                        number = "1",
                        title = "Официальный OAuth 2.0 PKCE",
                        description = "Вход происходит через системный браузер (Chrome Custom Tabs). Ваши пароли вводятся только на защищенной странице mos.ru."
                    )
                    HowItWorksInfoItem(
                        number = "2",
                        title = "Поддержка автозаполнения и биометрии",
                        description = "В браузере работают все ваши сохраненные пароли Google Chrome, ключи доступа (Passkeys) и двухфакторная аутентификация."
                    )
                    HowItWorksInfoItem(
                        number = "3",
                        title = "Мгновенный автоматический возврат",
                        description = "После подтверждения входа браузер автоматически передает код приложению и возвращает вас в дневник."
                    )
                    HowItWorksInfoItem(
                        number = "4",
                        title = "0 трекеров и открытость",
                        description = "Ключ сессии сохраняется строго локально на вашем устройстве. Никаких серверов-посредников, рекламы или слежки."
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHowItWorksDialog = false },
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Понятно")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
        )
    }

    if (showRegionPicker) {
        RegionPickerModalSheet(
            selectedRegion = selectedRegion,
            initialCustomUrl = viewModel.sessionManager.customRegionUrl ?: "",
            onSelectPreset = { rgn ->
                viewModel.selectRegion(rgn)
                showRegionPicker = false
                isRegionSpotlight = false
            },
            onSelectCustom = { customUrl ->
                viewModel.selectRegion(ru.mesh.expressive.data.remote.RegionRegistry.REGION_CUSTOM, customUrl)
                showRegionPicker = false
                isRegionSpotlight = false
            },
            onDismiss = { showRegionPicker = false }
        )
    }
}

@Composable
private fun OAuthWaitingView(
    @Suppress("UNUSED_PARAMETER") isLoading: Boolean,
    error: String?,
    showInAppWebViewOption: Boolean = false,
    onRetry: () -> Unit,
    onOpenInAppWebView: () -> Unit = {},
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .cardBackdropBlur(ExpressiveCardShape),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (error == null) {
                    M3CircularWavyLoader(size = 56.dp, color = MaterialTheme.colorScheme.primary)

                    Text(
                        text = "Ожидание авторизации",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "В открывшемся окне браузера выполните вход на mos.ru. После завершения вы автоматически вернетесь в приложение.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )

                    Text(
                        text = "Ошибка авторизации",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text("Отмена", maxLines = 1, softWrap = false)
                    }

                    Button(
                        onClick = onRetry,
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (error != null) "Повторить" else "Открыть снова",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (showInAppWebViewOption) {
                    TextButton(
                        onClick = onOpenInAppWebView,
                        shape = PillShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (error != null) "Войти во встроенном окне" else "Не открывается? Войти во встроенном окне",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HowItWorksInfoItem(
    number: String,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WelcomeLandingView(
    selectedRegion: ru.mesh.expressive.data.remote.RegionConfig,
    isRegionSpotlight: Boolean = false,
    initialShowContinueHint: Boolean = false,
    onDismissRegionSpotlight: () -> Unit = {},
    onSelectRegionClick: () -> Unit,
    onLoginPrimaryClick: () -> Unit,
    onLoginKauthClick: () -> Unit,
    onQrLoginClick: () -> Unit,
    onContinueDemoClick: () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var hasEntered by remember { mutableStateOf(initialShowContinueHint) }
    var showContinueHint by remember { mutableStateOf(initialShowContinueHint) }

    LaunchedEffect(Unit) {
        hasEntered = true
    }

    LaunchedEffect(isRegionSpotlight) {
        if (isRegionSpotlight) {
            if (!initialShowContinueHint) {
                showContinueHint = false
                kotlinx.coroutines.delay(500L)
            }
            showContinueHint = true
        } else {
            showContinueHint = false
        }
    }

    val enterScale by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "regionEnterScale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(260),
        label = "regionEnterAlpha"
    )
    val spotlightProgress by animateFloatAsState(
        targetValue = if (isRegionSpotlight) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
        label = "regionSpotlightProgress"
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        var pillHeightPx by remember { mutableFloatStateOf(with(density) { 68.dp.toPx() }) }
        val topPaddingPx = with(density) { 20.dp.toPx() }
        val centerTopPx = ((containerHeightPx - pillHeightPx) / 2f).coerceAtLeast(topPaddingPx)
        val pillTranslationY = lerp(0f, centerTopPx - topPaddingPx, spotlightProgress)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top spacer reserving room for the animated region selector pill
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { pillHeightPx.toDp() })
            )

            // Center: compact hero emblem + title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(M3Cookie7Shape(7))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Дневник МЭШ",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Эстетичный и быстрый клиент без рекламы, трекеров и телеметрии",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Bottom: primary action buttons without scroll
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onLoginPrimaryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedRegion.usesMosRuOAuth) "Войти через mos.ru" else "Войти через Госуслуги (ЕСИА)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!selectedRegion.usesMosRuOAuth && !selectedRegion.isGosuslugiProvider) {
                    OutlinedButton(
                        onClick = onLoginKauthClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = PillShape
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Логин региона (${selectedRegion.shortName})",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (selectedRegion.supportsQrLogin) {
                    TextButton(
                        onClick = onQrLoginClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.QrCode2,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Войти по QR-ссылке",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }

                TextButton(
                    onClick = onContinueDemoClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape
                ) {
                    Text(
                        text = "Попробовать в демо-режиме",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dimmed backdrop during initial centered region selection; tap anywhere outside region pill returns it to top
        if (spotlightProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF07090F).copy(alpha = 0.86f * spotlightProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismissRegionSpotlight()
                        }
                    )
            )
        }

        // Expressive tonal region selector (starts centered with soft glow, returns smoothly to top)
        val regionInteraction = remember { MutableInteractionSource() }
        val isRegionPressed by regionInteraction.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isRegionPressed) 0.975f else 1f,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 1400f),
            label = "regionSelectorScale"
        )
        val glowColor = MaterialTheme.colorScheme.primary
        val totalScale = enterScale * pressScale * lerp(1f, 1.03f, spotlightProgress)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .align(Alignment.TopCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > 0) pillHeightPx = size.height.toFloat()
                    }
                    .graphicsLayer {
                        translationY = pillTranslationY
                        scaleX = totalScale
                        scaleY = totalScale
                        alpha = enterAlpha
                    }
                    .drawBehind {
                        if (spotlightProgress > 0.01f) {
                            val haloPadX = 18.dp.toPx()
                            val haloPadY = 14.dp.toPx()
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = 0.36f * spotlightProgress),
                                        glowColor.copy(alpha = 0.14f * spotlightProgress),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = (size.width * 0.65f).coerceAtLeast(1f)
                                ),
                                topLeft = Offset(-haloPadX, -haloPadY),
                                size = Size(size.width + haloPadX * 2f, size.height + haloPadY * 2f),
                                cornerRadius = CornerRadius(size.height, size.height)
                            )
                        }
                    }
                    .clip(PillShape)
                    .clickable(
                        interactionSource = regionInteraction,
                        indication = LocalIndication.current,
                        onClick = onSelectRegionClick
                    ),
                shape = PillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = (10f * spotlightProgress).dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selectedRegion.isCollege) Icons.Rounded.School else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRegionSpotlight) "Выберите свой регион" else "Регион или колледж",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                        Text(
                            text = selectedRegion.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                        Text(
                            text = selectedRegion.apiHost,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.UnfoldMore,
                        contentDescription = "Выбрать регион",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(22.dp)
                    )
                }
            }

            // Small gray caption appearing 0.5s after region spotlight: returns pill to top
            AnimatedVisibility(
                visible = isRegionSpotlight && showContinueHint,
                enter = fadeIn(tween(280)) + slideInVertically(spring(dampingRatio = 0.9f, stiffness = 450f)) { it / 4 },
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = pillTranslationY + pillHeightPx + with(density) { 18.dp.toPx() }
                    }
            ) {
                Text(
                    text = "Мой регион — ${selectedRegion.shortName}, продолжить",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB4BAC6),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(PillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissRegionSpotlight()
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegionPickerModalSheet(
    selectedRegion: ru.mesh.expressive.data.remote.RegionConfig,
    initialCustomUrl: String,
    onSelectPreset: (Int) -> Unit,
    onSelectCustom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        windowInsets = WindowInsets(0, 0, 0, 0),
        shape = ExpressiveBottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    ) {
        RegionPickerContent(
            selectedRegion = selectedRegion,
            initialCustomUrl = initialCustomUrl,
            onSelectPreset = onSelectPreset,
            onSelectCustom = onSelectCustom
        )
    }
}

@Composable
private fun RegionPickerContent(
    selectedRegion: ru.mesh.expressive.data.remote.RegionConfig,
    initialCustomUrl: String,
    onSelectPreset: (Int) -> Unit,
    onSelectCustom: (String) -> Unit,
    initialSearchQuery: String = ""
) {
    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    var showCustomInput by remember {
        mutableStateOf(selectedRegion.rgn == ru.mesh.expressive.data.remote.RegionRegistry.REGION_CUSTOM)
    }
    var customUrlText by remember { mutableStateOf(initialCustomUrl) }

    val filteredRegions = remember(searchQuery) {
        ru.mesh.expressive.data.remote.RegionRegistry.searchRegions(searchQuery)
    }
    val detectedCustomUrl = remember(searchQuery) {
        ru.mesh.expressive.data.remote.RegionRegistry.detectDomainFromQuery(searchQuery)
    }
    val detectedHost = remember(detectedCustomUrl) {
        detectedCustomUrl?.toHttpUrlOrNull()?.host
    }
    val hasExactPresetHostMatch = remember(detectedHost, filteredRegions) {
        detectedHost != null && filteredRegions.any {
            it.apiHost.equals(detectedHost, ignoreCase = true) ||
                it.portalHost.equals(detectedHost, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Выберите регион",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Москва (МЭШ, Колледж МЭШ) или региональная система ФГИС «Моя школа»",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Регион, код или домен", maxLines = 1) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                    }
                }
            },
            singleLine = true,
            shape = PillShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (detectedCustomUrl != null && detectedHost != null && !hasExactPresetHostMatch) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ExpressiveCardShape)
                    .clickable { onSelectCustom(detectedCustomUrl) },
                shape = ExpressiveCardShape,
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Определён домен: $detectedHost",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Подключить $detectedCustomUrl",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(filteredRegions, key = { _, it -> it.rgn }) { idx, region ->
                val isSelected = selectedRegion.rgn == region.rgn && !showCustomInput
                val hostLabel = if (region.portalHost != region.apiHost) {
                    "${region.apiHost} • ${region.portalHost}"
                } else {
                    region.apiHost
                }
                val segShape = expressiveSheetSegmentShape(idx, filteredRegions.size)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(segShape)
                        .clickable { onSelectPreset(region.rgn) },
                    shape = segShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 36.dp, minHeight = 32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (region.isCollege) "СПО" else region.rgn.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = region.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = hostLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (filteredRegions.isEmpty() && detectedCustomUrl == null) {
                item(key = "empty_search") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ExpressiveCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Регион не найден",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Введите домен сервера ФГИС (например myschool.yanao.ru) в поиск выше или укажите его вручную ниже.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "custom_domain_toggle") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ExpressiveCardShape)
                        .clickable { showCustomInput = !showCustomInput },
                    shape = ExpressiveCardShape,
                    color = if (showCustomInput) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Другой регион (свой домен)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showCustomInput) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Указать адрес регионального сервера ФГИС вручную",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (showCustomInput) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showCustomInput) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (showCustomInput) {
                item(key = "custom_domain_input") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customUrlText,
                            onValueChange = { customUrlText = it },
                            label = { Text("Адрес сервера (например myschool.yanao.ru)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = { onSelectCustom(customUrlText) },
                            enabled = ru.mesh.expressive.data.remote.RegionRegistry.normalizeBaseUrl(customUrlText) != null,
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Применить сервер")
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppAuthWebView(
    url: String?,
    isLoading: Boolean,
    error: String?,
    onDeepLinkCaptured: (Uri) -> Unit,
    onRetry: () -> Unit,
    onOpenExternalBrowser: () -> Unit
) {
    val context = LocalContext.current
    var pageProgress by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var webViewError by remember { mutableStateOf<String?>(null) }
    var lastLoadedUrl by remember { mutableStateOf<String?>(null) }
    val webViewStateBundle = rememberSaveable { android.os.Bundle() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.saveState(webViewStateBundle)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val displayError = error ?: webViewError
        when {
            displayError != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        webViewError = null
                        lastLoadedUrl = null
                        onRetry()
                    }, shape = PillShape) {
                        Text("Повторить")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onOpenExternalBrowser) {
                        Text("Открыть в браузере")
                    }
                }
            }

            url.isNullOrBlank() || isLoading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    M3CircularWavyLoader(size = 56.dp, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Подготовка страницы входа...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            clearCache(true)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                javaScriptCanOpenWindowsAutomatically = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                userAgentString = userAgentString.replace("; wv", "")
                            }
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                private var deepLinkCaptured = false

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val reqUri = request?.url ?: return false
                                    if (reqUri.scheme == "dnevnik-mes" ||
                                        reqUri.scheme == "dnevnik-myschool" ||
                                        reqUri.scheme == "diary-po" ||
                                        reqUri.scheme == "gosuslugi-school"
                                    ) {
                                        if (!deepLinkCaptured) {
                                            deepLinkCaptured = true
                                            onDeepLinkCaptured(reqUri)
                                        }
                                        return true
                                    }
                                    if (reqUri.scheme != "http" && reqUri.scheme != "https") {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, reqUri).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                        }
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isPageLoading = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isPageLoading = false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isPageLoading = false
                                        webViewError = "Ошибка загрузки (${error?.errorCode}): ${error?.description}"
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.cancel()
                                    val failedUrl = error?.url.orEmpty()
                                    val currentMainUrl = view?.url.orEmpty()
                                    val isMainFrameSslError = failedUrl.isNotBlank() &&
                                        (failedUrl == currentMainUrl ||
                                            failedUrl.contains("login.mos.ru") ||
                                            failedUrl.contains("gosuslugi.ru") ||
                                            ru.mesh.expressive.data.remote.RegionRegistry.isKnownSchoolHost(
                                                Uri.parse(failedUrl).host.orEmpty()
                                            ))
                                    if (isMainFrameSslError) {
                                        isPageLoading = false
                                        webViewError = "Ошибка SSL сертификата (${error?.primaryError}): $failedUrl"
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                    if (newProgress >= 100) isPageLoading = false
                                }
                            }

                            webViewRef = this
                            lastLoadedUrl = url
                            if (!webViewStateBundle.isEmpty) {
                                restoreState(webViewStateBundle)
                            } else {
                                loadUrl(url)
                            }
                        }
                    },
                    update = { webView ->
                        if (url.isNotBlank() && lastLoadedUrl != url) {
                            lastLoadedUrl = url
                            webView.loadUrl(url)
                        }
                    }
                )

                if (isPageLoading && pageProgress < 100) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Welcome Spotlight Dark")
@Composable
private fun AuthWelcomeSpotlightDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            WelcomeLandingView(
                selectedRegion = ru.mesh.expressive.data.remote.RegionRegistry.MOSCOW,
                isRegionSpotlight = true,
                initialShowContinueHint = true,
                onSelectRegionClick = {},
                onLoginPrimaryClick = {},
                onLoginKauthClick = {},
                onQrLoginClick = {},
                onContinueDemoClick = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Welcome Moscow Light")
@Composable
private fun AuthWelcomeMoscowLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            WelcomeLandingView(
                selectedRegion = ru.mesh.expressive.data.remote.RegionRegistry.MOSCOW,
                isRegionSpotlight = false,
                onSelectRegionClick = {},
                onLoginPrimaryClick = {},
                onLoginKauthClick = {},
                onQrLoginClick = {},
                onContinueDemoClick = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun AuthWelcomeMoscowPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            WelcomeLandingView(
                selectedRegion = ru.mesh.expressive.data.remote.RegionRegistry.MOSCOW,
                isRegionSpotlight = false,
                onSelectRegionClick = {},
                onLoginPrimaryClick = {},
                onLoginKauthClick = {},
                onQrLoginClick = {},
                onContinueDemoClick = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun AuthWelcomeRegionPreview() {
    MeshExpressiveTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            WelcomeLandingView(
                selectedRegion = ru.mesh.expressive.data.remote.RegionRegistry.PRESET_REGIONS[1],
                onSelectRegionClick = {},
                onLoginPrimaryClick = {},
                onLoginKauthClick = {},
                onQrLoginClick = {},
                onContinueDemoClick = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun RegionPickerSheetPreview() {
    MeshExpressiveTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            RegionPickerContent(
                selectedRegion = ru.mesh.expressive.data.remote.RegionRegistry.MOSCOW,
                initialCustomUrl = "",
                onSelectPreset = {},
                onSelectCustom = {}
            )
        }
    }
}
