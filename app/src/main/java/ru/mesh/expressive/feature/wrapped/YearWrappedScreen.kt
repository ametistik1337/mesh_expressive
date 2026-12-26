package ru.mesh.expressive.feature.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.theme.PillShape

/**
 * Полноэкранные «Итоги года» на Material Design 3 Expressive (Monet)
 * с UX-механикой Spotify Wrapped 2026:
 * - 20 слайдов календарного года
 * - Вертикальное листание как в TikTok (`VerticalPager`)
 * - Без автоперелистывания и без преждевременного свайпа: пока не завершится
 *   анимация раскрытия текущего слайда (~1.05с), скролл мягко заблокирован,
 *   а затем разблокируется с появлением кнопки «Далее ↓».
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YearWrappedScreen(
    uiState: YearWrappedUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    smokeVariant: WrappedSmokeVariant = WrappedSmokeVariant.VORTEX_MIST
) {
    BackHandler(onBack = onClose)
    val screenHaptics = rememberWrappedHaptics()

    // Полностью отключаем влияние обоев и полупрозрачности карточек из настроек приложения
    val opaqueScheme = rememberOpaqueWrappedColorScheme()
    MaterialTheme(
        colorScheme = opaqueScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(opaqueScheme.surface)
        ) {
            when (uiState) {
                is YearWrappedUiState.Idle,
                is YearWrappedUiState.Loading -> {
                    val progress = (uiState as? YearWrappedUiState.Loading)?.progress ?: 0.1f
                    val stage = (uiState as? YearWrappedUiState.Loading)?.stageLabel ?: "Подготавливаем итоги года..."
                    WrappedLoadingView(
                        progress = progress,
                        stageLabel = stage,
                        smokeVariant = smokeVariant,
                        onClose = {
                            screenHaptics.onClose()
                            onClose()
                        }
                    )
                }

                is YearWrappedUiState.Error -> {
                    WrappedErrorView(
                        message = uiState.message,
                        smokeVariant = smokeVariant,
                        onRetry = {
                            screenHaptics.onConfirmAction()
                            onRetry()
                        },
                        onClose = {
                            screenHaptics.onClose()
                            onClose()
                        }
                    )
                }

                is YearWrappedUiState.Ready -> {
                    WrappedPagerExperience(
                        data = uiState.data,
                        smokeVariant = smokeVariant,
                        onClose = onClose
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedPagerExperience(
    data: YearWrappedData,
    onClose: () -> Unit,
    initialPage: Int = 0,
    skipRevealLockForPreview: Boolean = false,
    smokeVariant: WrappedSmokeVariant = WrappedSmokeVariant.VORTEX_MIST
) {
    val opaqueScheme = rememberOpaqueWrappedColorScheme()
    MaterialTheme(
        colorScheme = opaqueScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes
    ) {
        val pagerState = rememberPagerState(
            initialPage = initialPage.coerceIn(0, WRAPPED_TOTAL_SLIDES - 1),
            pageCount = { WRAPPED_TOTAL_SLIDES }
        )
        val scope = rememberCoroutineScope()
        val haptics = rememberWrappedHaptics()
        val cs = MaterialTheme.colorScheme

        val unlockedSlides = remember {
            mutableStateMapOf<Int, Boolean>().apply {
                if (skipRevealLockForPreview) {
                    for (i in 0 until WRAPPED_TOTAL_SLIDES) put(i, true)
                }
            }
        }

        val currentPage = pagerState.currentPage
        val isCurrentUnlocked = unlockedSlides[currentPage] == true

        LaunchedEffect(currentPage, skipRevealLockForPreview) {
            if (skipRevealLockForPreview || unlockedSlides[currentPage] == true) return@LaunchedEffect
            delay(1050L)
            unlockedSlides[currentPage] = true
            haptics.onSlideUnlock()
        }

        // Барабанная дробь / трещотка во время перетягивания слайдов
        LaunchedEffect(pagerState) {
            var lastTickPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
            var lastTickMs = 0L
            snapshotFlow {
                (pagerState.currentPage + pagerState.currentPageOffsetFraction) to pagerState.isScrollInProgress
            }.collect { (pos, scrolling) ->
                if (!scrolling) {
                    lastTickPos = pos
                    return@collect
                }
                val nowMs = android.os.SystemClock.uptimeMillis()
                if (kotlin.math.abs(pos - lastTickPos) >= 0.09f && nowMs - lastTickMs >= 28L) {
                    lastTickPos = pos
                    lastTickMs = nowMs
                    haptics.onDragTick()
                }
            }
        }

        // Один более ощутимый отклик, когда слайд докрутился и зафиксировался
        var lastSettledPage by remember { mutableIntStateOf(initialPage) }
        LaunchedEffect(pagerState.settledPage) {
            if (pagerState.settledPage != lastSettledPage) {
                lastSettledPage = pagerState.settledPage
                haptics.onSlideSettledStrong()
            }
        }

        val activePalette = resolveWrappedM3Palette(wrappedSlideRole(currentPage))

        Box(modifier = Modifier.fillMaxSize()) {
            // Единый живой GLSL-дым Monet на весь экран: читает scroll строго в Draw-фазе (0 рекомпозиций)
            WrappedM3Backdrop(
                palette = activePalette,
                scrollProgressProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                variant = smokeVariant
            )

            VerticalPager(
                state = pagerState,
                userScrollEnabled = isCurrentUnlocked,
                beyondBoundsPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val palette = resolveWrappedM3Palette(wrappedSlideRole(page))
                WrappedSlideContent(
                    index = page,
                    data = data,
                    palette = palette,
                    isActive = pagerState.currentPage == page || skipRevealLockForPreview,
                    onRestart = {
                        haptics.onConfirmAction()
                        scope.launch { pagerState.animateScrollToPage(0) }
                    },
                    onClose = {
                        haptics.onConfirmAction()
                        onClose()
                    }
                )
            }

        // Верхняя панель M3 Expressive: Tonal Close, пилюля главы, прогресс-кольцо
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = cs.surfaceContainerHigh,
                contentColor = cs.onSurface,
                modifier = Modifier
                    .size(44.dp)
                    .expressiveBounceClick(onClick = {
                        haptics.onClose()
                        onClose()
                    })
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = PillShape,
                color = cs.surfaceContainerHigh
            ) {
                Text(
                    text = "${wrappedSlideChapter(currentPage)} • ${currentPage + 1}/$WRAPPED_TOTAL_SLIDES",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    letterSpacing = 0.8.sp
                )
            }

            val overallProgress by animateFloatAsState(
                targetValue = (currentPage + 1).toFloat() / WRAPPED_TOTAL_SLIDES.toFloat(),
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                label = "overall_ring"
            )
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { overallProgress },
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp,
                    color = cs.primary,
                    trackColor = cs.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "${currentPage + 1}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
            }
        }

        // Нижняя панель: M3 Tonal «Далее ↓» + подсказка свайпа
        if (currentPage < WRAPPED_TOTAL_SLIDES - 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isCurrentUnlocked) cs.primaryContainer else cs.surfaceContainerHigh,
                        contentColor = if (isCurrentUnlocked) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .then(
                                if (isCurrentUnlocked) {
                                    Modifier.expressiveBounceClick {
                                        haptics.onNextTap()
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                page = (currentPage + 1).coerceAtMost(WRAPPED_TOTAL_SLIDES - 1),
                                                animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f)
                                            )
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isCurrentUnlocked,
                                enter = fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.9f, stiffness = 700f)),
                                exit = fadeOut(tween(140))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Следующий слайд",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (!isCurrentUnlocked) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = cs.primary
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isCurrentUnlocked) "Далее" else "Смотри",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCurrentUnlocked) cs.onSurface else cs.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = isCurrentUnlocked,
                    enter = fadeIn(tween(240)),
                    exit = fadeOut(tween(140))
                ) {
                    Text(
                        text = "Свайп вверх",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun WrappedLoadingView(
    progress: Float,
    stageLabel: String,
    smokeVariant: WrappedSmokeVariant,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val palette = resolveWrappedM3Palette(WrappedTonalRole.PRIMARY_HERO)
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.06f, 1f),
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 360f),
        label = "wrapped_loading_prog"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        WrappedM3Backdrop(palette = palette, scrollProgressProvider = { animProgress * 2f }, variant = smokeVariant)
        Surface(
            shape = CircleShape,
            color = cs.surfaceContainerHigh,
            contentColor = cs.onSurface,
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .size(44.dp)
                .expressiveBounceClick(onClick = onClose)
                .align(Alignment.TopStart)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Собираем твой год",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            M3WavyLinearProgress(
                progress = animProgress,
                indicatorColor = cs.primary,
                trackColor = cs.surfaceContainerHighest
            )
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WrappedErrorView(
    message: String,
    smokeVariant: WrappedSmokeVariant,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val palette = resolveWrappedM3Palette(WrappedTonalRole.TERTIARY_STORY)
    Box(modifier = Modifier.fillMaxSize()) {
        WrappedM3Backdrop(palette = palette, scrollProgressProvider = { 0.5f }, variant = smokeVariant)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Не удалось собрать итоги",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = PillShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.expressiveBounceClick(onClick = onClose)
                ) {
                    Text(
                        text = "Закрыть",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface
                    )
                }
                Surface(
                    shape = PillShape,
                    color = cs.primary,
                    modifier = Modifier.expressiveBounceClick(onClick = onRetry)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = cs.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Повторить",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimary
                        )
                    }
                }
            }
        }
    }
}
