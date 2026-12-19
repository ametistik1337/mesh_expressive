package ru.mesh.expressive.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import ru.mesh.expressive.util.ProfileNameFormatter

private const val PinLength = 4
private val PinKeySize = 70.dp

/**
 * Хост блокировки приложения: держит экран пароля поверх дневника и плавно
 * «вдвигает» дневник из-за правого края после успешного входа.
 */
@Composable
fun AppLockHost(
    viewModel: MeshMainViewModel,
    content: @Composable () -> Unit
) {
    val hasPin by viewModel.hasAppLock.collectAsState()
    val pinPromptDone by viewModel.pinPromptDone.collectAsState()
    val pinSetupRequested by viewModel.pinSetupRequested.collectAsState()
    val pinChangeRequested by viewModel.pinChangeRequested.collectAsState()
    val currentTab by viewModel.currentTab.collectAsState()
    val showOnboarding by viewModel.showOnboardingGuide.collectAsState()
    val wallpaperPath by viewModel.wallpaperPath.collectAsState()
    val wallpaperBlur by viewModel.wallpaperBlur.collectAsState()
    val liquidGlassEnabled by viewModel.liquidGlassEnabled.collectAsState()
    val frostedGlassEnabled by viewModel.frostedGlassEnabled.collectAsState()
    val hasWallpaper = !wallpaperPath.isNullOrBlank()
    // frostedGlassEnabled поднимает и liquidGlassEnabled (стиль != OFF),
    // поэтому Liquid — только когда стекло не «матовое».
    val isFrosted = frostedGlassEnabled && hasWallpaper
    val isLiquid = liquidGlassEnabled && !frostedGlassEnabled && hasWallpaper
    val inDiary = currentTab != MainTab.AUTH
    val scope = rememberCoroutineScope()

    var rootWidthPx by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(hasPin && inDiary) }
    var showLockOverlay by remember { mutableStateOf(hasPin && inDiary) }
    var isUnlocking by remember { mutableStateOf(false) }
    var lockSessionId by remember { mutableIntStateOf(0) }
    val unlockProgress = remember { Animatable(if (hasPin && inDiary) 0f else 1f) }

    // При наличии пароля вход в дневник (в т.ч. из AUTH) всегда блокируется.
    var prevInDiary by remember { mutableStateOf(inDiary) }
    LaunchedEffect(inDiary, hasPin) {
        if (!hasPin || !inDiary) {
            isUnlocking = false
            locked = false
            showLockOverlay = false
            unlockProgress.snapTo(1f)
        } else if (inDiary && !prevInDiary && hasPin) {
            isUnlocking = false
            locked = true
            showLockOverlay = true
            lockSessionId++
            unlockProgress.snapTo(0f)
        }
        prevInDiary = inDiary
    }

    // Возврат из фона снова включает блокировку.
    val lifecycleOwner = LocalLifecycleOwner.current
    var wentBackground by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wentBackground = true
                Lifecycle.Event.ON_START -> {
                    if (wentBackground) {
                        wentBackground = false
                        if (viewModel.sessionManager.appLockEnabled &&
                            viewModel.currentTab.value != MainTab.AUTH
                        ) {
                            isUnlocking = false
                            locked = true
                            showLockOverlay = true
                            lockSessionId++
                            scope.launch { unlockProgress.snapTo(0f) }
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun unlockWithAnimation() {
        if (isUnlocking || !showLockOverlay) return
        scope.launch {
            unlockProgress.snapTo(0f)
            isUnlocking = true
            unlockProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1f)
                )
            )
            isUnlocking = false
            locked = false
            showLockOverlay = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootWidthPx = it.width }
    ) {
        // Дневник: пока заблокировано — скрыт и сдвинут за правый край,
        // после ввода пароля вдвигается поверх уходящего экрана блокировки.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (showLockOverlay && isUnlocking) 1f else 0f)
                .graphicsLayer {
                    val p = unlockProgress.value
                    translationX = if (locked && !isUnlocking) {
                        rootWidthPx.toFloat()
                    } else {
                        (1f - p) * rootWidthPx
                    }
                    alpha = if (locked && !isUnlocking) 0f else 1f
                }
        ) {
            content()
        }

        if (showLockOverlay) {
            AppUnlockOverlay(
                viewModel = viewModel,
                sessionId = lockSessionId,
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                hasWallpaper = hasWallpaper,
                wallpaperBlur = wallpaperBlur,
                inputEnabled = !isUnlocking,
                onUnlocked = { unlockWithAnimation() },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (isUnlocking) 0f else 2f)
                    .graphicsLayer {
                        val p = if (isUnlocking) unlockProgress.value else 0f
                        translationX = -p * rootWidthPx * 0.30f
                        alpha = if (isUnlocking) (1f - p).coerceIn(0f, 1f) else 1f
                        val s = 1f - 0.06f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }

        AnimatedVisibility(
            visible = (pinSetupRequested || pinChangeRequested) && !locked,
            enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { it / 10 },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f)
        ) {
            PinSetupOverlay(
                viewModel = viewModel,
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                hasWallpaper = hasWallpaper,
                wallpaperBlur = wallpaperBlur,
                isChange = pinChangeRequested,
                modifier = Modifier.fillMaxSize()
            )
        }

        val showPinPrompt = inDiary && !locked && !showOnboarding &&
            !hasPin && !pinPromptDone && !pinSetupRequested && !pinChangeRequested
        if (showPinPrompt) {
            PinPromptDialog(
                onSetPassword = {
                    viewModel.dismissPinPrompt()
                    viewModel.requestPinSetup()
                },
                onDecline = { viewModel.dismissPinPrompt() }
            )
        }
    }
}

@Composable
private fun PinPromptDialog(
    onSetPassword: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Поставить пароль на вход?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Чтобы дневник был под защитой, придумайте пароль из 4 цифр — или входите по отпечатку. Настроить пароль можно позже в разделе «Общее».",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(onClick = onSetPassword, shape = PillShape) {
                Text("Поставить пароль")
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline, shape = PillShape) {
                Text("Нет, спасибо")
            }
        },
        // containerColor из темы может быть полупрозрачным (стекло/обои) —
        // для диалога берём тот же тон, но полностью непрозрачным.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun AppUnlockOverlay(
    viewModel: MeshMainViewModel,
    sessionId: Int,
    isLiquid: Boolean,
    isFrosted: Boolean,
    hasWallpaper: Boolean,
    wallpaperBlur: Float,
    inputEnabled: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by viewModel.studentProfile.collectAsState()
    val firstName = remember(profile.firstName) { ProfileNameFormatter.cleanPart(profile.firstName) }
    val greeting = if (firstName.isNotBlank()) "Привет, $firstName!" else "Привет!"

    var pin by remember(sessionId) { mutableStateOf("") }
    var error by remember(sessionId) { mutableStateOf<String?>(null) }
    var shakeTrigger by remember(sessionId) { mutableIntStateOf(0) }
    var isVerifying by remember(sessionId) { mutableStateOf(false) }
    var autoPrompted by remember(sessionId) { mutableStateOf(false) }
    var biometricCancel by remember { mutableStateOf<CancellationSignal?>(null) }
    val activity = remember(context) { context.findActivity() }
    val biometricAvailable = remember(activity) { activity != null && BiometricAuth.isAvailable(activity) }
    val controlsEnabled = inputEnabled && !isVerifying

    fun verifyPin(candidate: String) {
        if (isVerifying) return
        isVerifying = true
        scope.launch {
            delay(90)
            if (viewModel.verifyAppLockPin(candidate)) {
                error = null
                onUnlocked()
            } else {
                error = "Неверный пароль"
                shakeTrigger++
                pin = ""
                isVerifying = false
            }
        }
    }

    fun onDigit(digit: Char) {
        if (!controlsEnabled || pin.length >= PinLength) return
        error = null
        val next = pin + digit
        pin = next
        if (next.length == PinLength) verifyPin(next)
    }

    fun launchBiometric() {
        val act = activity ?: return
        if (!controlsEnabled || !biometricAvailable) return
        biometricCancel?.cancel()
        error = null
        val signal = CancellationSignal()
        biometricCancel = signal
        BiometricAuth.authenticate(
            activity = act,
            cancellationSignal = signal,
            onSuccess = {
                if (inputEnabled && !isVerifying) {
                    pin = ""
                    error = null
                    isVerifying = true
                    onUnlocked()
                }
            },
            onError = { message ->
                if (inputEnabled && !isVerifying) error = message
            },
            onCancel = {}
        )
    }

    LaunchedEffect(sessionId) {
        if (inputEnabled && biometricAvailable && !autoPrompted) {
            autoPrompted = true
            delay(280)
            launchBiometric()
        }
    }

    DisposableEffect(Unit) {
        onDispose { biometricCancel?.cancel() }
    }

    BackHandler(enabled = true) {}

    LockThemedBackground(
        isLiquid = isLiquid,
        isFrosted = isFrosted,
        hasWallpaper = hasWallpaper,
        wallpaperBlur = wallpaperBlur,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Дневник МЭШ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .lockKeySurface(isLiquid = isLiquid, isFrosted = isFrosted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Введите пароль",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(18.dp))
                PinDots(
                    length = PinLength,
                    filled = pin.length,
                    isError = error != null,
                    shakeTrigger = shakeTrigger
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error ?: " ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.heightIn(min = 20.dp)
                )
            }
            PinPad(
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                enabled = controlsEnabled,
                backspaceEnabled = controlsEnabled && pin.isNotEmpty(),
                showBiometric = biometricAvailable,
                onDigit = ::onDigit,
                onBackspace = { if (controlsEnabled) pin = pin.dropLast(1) },
                onBiometric = { launchBiometric() }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PinSetupOverlay(
    viewModel: MeshMainViewModel,
    isLiquid: Boolean,
    isFrosted: Boolean,
    hasWallpaper: Boolean,
    wallpaperBlur: Float,
    isChange: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var firstPin by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    val controlsEnabled = !isBusy

    fun submit(candidate: String) {
        if (isBusy) return
        isBusy = true
        scope.launch {
            delay(100)
            if (step == 0) {
                firstPin = candidate
                pin = ""
                error = null
                step = 1
                isBusy = false
            } else if (candidate == firstPin) {
                viewModel.setAppLockPin(candidate)
            } else {
                error = "Пароли не совпадают. Попробуйте ещё раз"
                shakeTrigger++
                pin = ""
                firstPin = ""
                step = 0
                isBusy = false
            }
        }
    }

    fun onDigit(digit: Char) {
        if (!controlsEnabled || pin.length >= PinLength) return
        error = null
        val next = pin + digit
        pin = next
        if (next.length == PinLength) submit(next)
    }

    BackHandler(enabled = true) { if (!isBusy) viewModel.cancelPinSetup() }

    LockThemedBackground(
        isLiquid = isLiquid,
        isFrosted = isFrosted,
        hasWallpaper = hasWallpaper,
        wallpaperBlur = wallpaperBlur,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (!isBusy) viewModel.cancelPinSetup() }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Отмена",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .lockKeySurface(isLiquid = isLiquid, isFrosted = isFrosted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        step != 0 -> "Повторите пароль"
                        isChange -> "Новый пароль"
                        else -> "Придумайте пароль"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (step == 0) {
                        if (isChange) "Придумайте новый пароль из 4 цифр"
                        else "Пароль из 4 цифр для входа в дневник"
                    } else {
                        "Введите те же 4 цифры ещё раз"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                PinDots(
                    length = PinLength,
                    filled = pin.length,
                    isError = error != null,
                    shakeTrigger = shakeTrigger
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error ?: " ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.heightIn(min = 20.dp)
                )
            }
            PinPad(
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                enabled = controlsEnabled,
                backspaceEnabled = controlsEnabled && pin.isNotEmpty(),
                showBiometric = false,
                onDigit = ::onDigit,
                onBackspace = { if (controlsEnabled) pin = pin.dropLast(1) }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LockThemedBackground(
    isLiquid: Boolean,
    isFrosted: Boolean,
    hasWallpaper: Boolean,
    wallpaperBlur: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val wpState = LocalBlurredWallpaper.current
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(38.dp)
    val liquidReady = isLiquid && wpState.androidBitmap != null

    Box(modifier.fillMaxSize()) {
        // Полноэкранная подложка под темой обоев.
        when {
            !hasWallpaper -> Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
            isLiquid -> Box(
                Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color.Black.copy(alpha = 0.10f) else Color.Transparent)
            )
            isFrosted || wallpaperBlur > 0.5f -> BlurredWallpaperBackdrop(
                fallback = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
            )
            else -> Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f))
            )
        }

        // Перехватываем касания вне клавиш, чтобы они не доходили до дневника.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { if (!it.isConsumed) it.consume() }
                        }
                    }
                }
        )

        val panelTint = when {
            isLiquid && !liquidReady -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
            isLiquid -> if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.12f)
            isFrosted -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.34f)
            hasWallpaper && wallpaperBlur > 0.5f -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.48f)
            hasWallpaper -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f)
            else -> Color.Transparent
        }
        val panelGlass = if (isLiquid) Modifier.cardBackdropBlur(shape) else Modifier

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 14.dp)
                .then(panelGlass)
                .clip(shape)
                .background(panelTint)
                .border(
                    width = 1.dp,
                    color = when {
                        isLiquid -> Color.White.copy(alpha = if (isDark) 0.18f else 0.50f)
                        isFrosted -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                    },
                    shape = shape
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                content = content
            )
        }
    }
}

@Composable
private fun BlurredWallpaperBackdrop(fallback: Color) {
    val state = LocalBlurredWallpaper.current
    val bmp = state.bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (state.dimColor.alpha > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(state.dimColor)
            )
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(fallback)
        )
    }
}

@Composable
private fun PinDots(
    length: Int,
    filled: Int,
    isError: Boolean,
    shakeTrigger: Int,
    modifier: Modifier = Modifier
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    0f at 0
                    -1f at 60
                    1f at 130
                    -0.7f at 200
                    0.7f at 270
                    -0.3f at 330
                    0f at 420
                }
            )
        }
    }
    val fillColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val emptyBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    Row(
        modifier = modifier.graphicsLayer { translationX = shake.value * 14.dp.toPx() },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(length) { index ->
            val isFilled = index < filled
            val fill by animateColorAsState(
                targetValue = if (isFilled) fillColor else Color.Transparent,
                animationSpec = tween(160),
                label = "pinDotFill"
            )
            val dotScale by animateFloatAsState(
                targetValue = if (isFilled) 1f else 0.86f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
                label = "pinDotScale"
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(fill)
                    .border(
                        width = 2.dp,
                        color = if (isFilled) fillColor else emptyBorder,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun PinPad(
    isLiquid: Boolean,
    isFrosted: Boolean,
    enabled: Boolean,
    backspaceEnabled: Boolean,
    showBiometric: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit = {}
) {
    val hapticEnabled = LocalHapticFeedbackEnabled.current
    val haptic = LocalHapticFeedback.current
    val tapHaptic: () -> Unit = {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listOf(
            listOf('1', '2', '3'),
            listOf('4', '5', '6'),
            listOf('7', '8', '9')
        ).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { digit ->
                    PinKey(
                        isLiquid = isLiquid,
                        isFrosted = isFrosted,
                        enabled = enabled,
                        onClick = {
                            if (enabled) {
                                tapHaptic()
                                onDigit(digit)
                            }
                        }
                    ) {
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBiometric) {
                PinKey(
                    isLiquid = isLiquid,
                    isFrosted = isFrosted,
                    enabled = enabled,
                    onClick = {
                        if (enabled) {
                            tapHaptic()
                            onBiometric()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Войти по отпечатку",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(PinKeySize))
            }
            PinKey(
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                enabled = enabled,
                onClick = {
                    if (enabled) {
                        tapHaptic()
                        onDigit('0')
                    }
                }
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            PinKey(
                isLiquid = isLiquid,
                isFrosted = isFrosted,
                enabled = backspaceEnabled,
                onClick = {
                    if (backspaceEnabled) {
                        tapHaptic()
                        onBackspace()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Удалить цифру",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun PinKey(
    isLiquid: Boolean,
    isFrosted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val keyScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 700f),
        label = "pinKeyScale"
    )
    Box(
        modifier = Modifier
            .size(PinKeySize)
            .graphicsLayer {
                scaleX = keyScale
                scaleY = keyScale
                alpha = if (enabled) 1f else 0.45f
            }
            .lockKeySurface(isLiquid = isLiquid, isFrosted = isFrosted)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun Modifier.lockKeySurface(
    isLiquid: Boolean,
    isFrosted: Boolean
): Modifier {
    val isDark = LocalIsDarkTheme.current
    val wpState = LocalBlurredWallpaper.current
    val liquidReady = isLiquid && wpState.androidBitmap != null
    val shape = CircleShape
    val background = when {
        liquidReady -> if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.16f)
        isLiquid -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.70f)
        isFrosted -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.52f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val borderColor = when {
        isLiquid -> Color.White.copy(alpha = if (isDark) 0.18f else 0.50f)
        isFrosted -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
    }
    var modifier = this
    if (liquidReady) modifier = modifier.cardBackdropBlur(shape)
    return modifier
        .clip(shape)
        .background(background)
        .border(1.dp, borderColor, shape)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private object BiometricAuth {
    fun isAvailable(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(BiometricManager::class.java)
            manager != null && manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val fm = context.getSystemService(FingerprintManager::class.java)
            fm != null && fm.isHardwareDetected && fm.hasEnrolledFingerprints()
        } else {
            false
        }
    }.getOrDefault(false)

    fun authenticate(
        activity: Activity,
        cancellationSignal: CancellationSignal,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancel: () -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        runCatching {
            val executor = ContextCompat.getMainExecutor(activity)
            var negativePressed = false
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    when {
                        negativePressed ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT -> onCancel()
                        else -> onError(
                            errString?.toString()?.takeIf { it.isNotBlank() }
                                ?: "Не удалось войти по отпечатку"
                        )
                    }
                }

                override fun onAuthenticationFailed() {
                    // Палец не распознан — системный диалог остаётся открытым.
                }
            }
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle("Вход в дневник")
                .setSubtitle("Приложите палец к датчику")
                .setNegativeButton("Ввести пароль", executor) { _, _ ->
                    negativePressed = true
                    onCancel()
                }
                .build()
            prompt.authenticate(cancellationSignal, executor, callback)
        }
    }
}
