package ru.mesh.expressive

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlin.math.roundToInt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.repository.MeshRepository
import ru.mesh.expressive.ui.components.TokenRefreshOverlay
import ru.mesh.expressive.ui.components.ReAuthDialog

import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.screens.*
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

class MainActivity : ComponentActivity() {
    private var viewModelRef: MeshMainViewModel? = null

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: android.content.Intent?) {
        if (intent == null) return
        val vm = viewModelRef ?: return
        val openTabName = intent.getStringExtra("open_tab")
        if (!openTabName.isNullOrBlank()) {
            intent.removeExtra("open_tab")
            val lessonDate = intent.getStringExtra("open_lesson_date")
            val lessonSubject = intent.getStringExtra("open_lesson_subject")
            intent.removeExtra("open_lesson_date")
            intent.removeExtra("open_lesson_subject")
            if (openTabName == "SCHEDULE" && (!lessonDate.isNullOrBlank() || !lessonSubject.isNullOrBlank())) {
                vm.navigateToScheduleLesson(lessonDate, lessonSubject)
            } else {
                val targetTab = runCatching { MainTab.valueOf(openTabName) }.getOrNull()
                if (targetTab != null) {
                    vm.selectTab(targetTab)
                }
            }
        }
        val uri = intent.data ?: return
        if (uri.scheme == "dnevnik-mes" || uri.scheme == "dnevnik-myschool" || uri.scheme == "diary-po" || uri.scheme == "gosuslugi-school") {
            intent.data = null
            vm.handleAuthDeepLink(uri)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sessionManager = SessionManager(applicationContext)
        val repository = MeshRepository(sessionManager)

        val imageLoader = coil.ImageLoader.Builder(this)
            .components {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    add(coil.decode.ImageDecoderDecoder.Factory())
                } else {
                    add(coil.decode.GifDecoder.Factory())
                }
            }
            .memoryCache {
                coil.memory.MemoryCache.Builder(this)
                    .maxSizePercent(0.35)
                    .build()
            }
            .diskCache {
                coil.disk.DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
        coil.Coil.setImageLoader(imageLoader)

        setContent {
            var isMonetEnabled by remember { mutableStateOf(sessionManager.isMonetEnabled) }
            val mainViewModel: MeshMainViewModel = viewModel(
                factory = MeshMainViewModel.Factory(repository, sessionManager)
            )
            viewModelRef = mainViewModel
            LaunchedEffect(Unit) {
                handleDeepLink(intent)
            }
            val weekScheduleForAlarms by mainViewModel.weekSchedule.collectAsState()
            LaunchedEffect(weekScheduleForAlarms) {
                mainViewModel.refreshNoteReminders(this@MainActivity)
            }

            val themeMode by mainViewModel.themeMode.collectAsState()
            val isAmoledDark by mainViewModel.isAmoledDark.collectAsState()
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemDark
            }

            val enableSpringPhysics by mainViewModel.enableSpringPhysics.collectAsState()
            val hapticFeedbackEnabled by mainViewModel.hapticFeedbackEnabled.collectAsState()
            val accentPresetId by mainViewModel.accentPresetId.collectAsState()
            val customAccentArgb by mainViewModel.customAccentArgb.collectAsState()
            val wallpaperAccentArgb by mainViewModel.wallpaperAccentArgb.collectAsState()
            val wallpaperPath by mainViewModel.wallpaperPath.collectAsState()
            val wallpaperDim by mainViewModel.wallpaperDim.collectAsState()
            val wallpaperBlur by mainViewModel.wallpaperBlur.collectAsState()
            val isTranslucentCards by mainViewModel.isTranslucentCards.collectAsState()
            val cardOpacity by mainViewModel.cardOpacity.collectAsState()

            ru.mesh.expressive.ui.components.ThemeRevealHost {
                MeshExpressiveTheme(
                    darkTheme = useDarkTheme,
                    dynamicColor = isMonetEnabled,
                    amoledDark = isAmoledDark,
                    accentId = accentPresetId,
                    customAccentArgb = customAccentArgb,
                    wallpaperAccentArgb = wallpaperAccentArgb,
                    translucentCards = isTranslucentCards,
                    cardAlpha = cardOpacity,
                    hasWallpaper = !wallpaperPath.isNullOrBlank()
                ) {
                    CompositionLocalProvider(
                        ru.mesh.expressive.ui.components.LocalSpringPhysicsEnabled provides enableSpringPhysics,
                        ru.mesh.expressive.ui.components.LocalHapticFeedbackEnabled provides hapticFeedbackEnabled
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (!wallpaperPath.isNullOrBlank()) {
                                    ru.mesh.expressive.ui.components.WallpaperBackground(
                                        wallpaperPath = wallpaperPath,
                                        dimAlpha = wallpaperDim,
                                        blurRadius = wallpaperBlur,
                                        isDarkTheme = useDarkTheme
                                    )
                                }
                                MeshMainApp(
                                    viewModel = mainViewModel,
                                    isMonetEnabled = isMonetEnabled,
                                    onToggleMonet = {
                                        isMonetEnabled = it
                                        sessionManager.isMonetEnabled = it
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MeshMainApp(
    viewModel: MeshMainViewModel,
    isMonetEnabled: Boolean,
    onToggleMonet: (Boolean) -> Unit
) {
    val currentTab by viewModel.currentTab.collectAsState()
    val isGiftSendActive by viewModel.isGiftSendActive.collectAsState()
    val calculatorSubject by viewModel.calculatorSubject.collectAsState()
    val isCalculatorActive = calculatorSubject != null
    val hasModalScreen = isCalculatorActive || isGiftSendActive
    val showOnboardingGuide by viewModel.showOnboardingGuide.collectAsState()
    val isTokenRefreshing by viewModel.isTokenRefreshing.collectAsState()
    val isTokenRefreshOverlayDismissed by viewModel.isTokenRefreshOverlayDismissed.collectAsState()
    val showReAuthDialog by viewModel.showReAuthDialog.collectAsState()
    val isAutoUpdatesAndCounterEnabled by viewModel.isAutoUpdatesAndCounterEnabled.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val canNavigateBack by viewModel.canNavigateBack.collectAsState()
    val previousTab by viewModel.previousTab.collectAsState()
    val predictiveBackAnim = remember { Animatable(0f) }
    val commitBackAnim = remember { Animatable(0f) }
    val predictiveBackProgress = predictiveBackAnim.value
    val commitBackProgress = commitBackAnim.value
    var predictiveBackEdge by remember { mutableIntStateOf(0) }
    var predictiveBackDyPx by remember { mutableFloatStateOf(0f) }
    var isBackCompleting by remember { mutableStateOf(false) }
    var frozenPrevTab by remember { mutableStateOf<MainTab?>(null) }
    val density = LocalDensity.current

    val dockTabs by viewModel.dockTabs.collectAsState()
    val dockStyle by viewModel.dockStyle.collectAsState()
    val dockRightAction by viewModel.dockRightAction.collectAsState()
    val searchPlacement by viewModel.searchPlacement.collectAsState()
    val drawerVisibleTabs by viewModel.drawerVisibleTabs.collectAsState()
    val isCollegeRegion by viewModel.isCollegeRegion.collectAsState()
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val initialDockIndex = remember(dockTabs) {
        val savedTabStr = viewModel.sessionManager.startTab
        val savedTab = try { MainTab.valueOf(savedTabStr) } catch (_: Exception) { MainTab.DASHBOARD }
        val idx = dockTabs.indexOf(savedTab)
        if (idx >= 0) idx else 0
    }.coerceIn(0, (dockTabs.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = initialDockIndex,
        pageCount = { dockTabs.size }
    )

    androidx.activity.compose.BackHandler(enabled = isSearchOpen) {
        isSearchOpen = false
        searchQuery = ""
    }

    androidx.activity.compose.PredictiveBackHandler(
        enabled = drawerState.isOpen || isGiftSendActive || isCalculatorActive || canNavigateBack
    ) { progressFlow ->
        var startTouchY: Float? = null
        isBackCompleting = false
        commitBackAnim.snapTo(0f)
        try {
            progressFlow.collect { backEvent ->
                if (startTouchY == null) startTouchY = backEvent.touchY
                predictiveBackAnim.snapTo(backEvent.progress)
                predictiveBackEdge = backEvent.swipeEdge
                predictiveBackDyPx = backEvent.touchY - (startTouchY ?: backEvent.touchY)
            }
            if (drawerState.isOpen) {
                isBackCompleting = false
                predictiveBackAnim.snapTo(0f)
                commitBackAnim.snapTo(0f)
                predictiveBackDyPx = 0f
                coroutineScope.launch { drawerState.close() }
            } else {
                isBackCompleting = true
                frozenPrevTab = previousTab
                commitBackAnim.snapTo(0f)
                commitBackAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = ru.mesh.expressive.ui.components.PredictiveBackPhysics.SPRING_DAMPING,
                        stiffness = ru.mesh.expressive.ui.components.PredictiveBackPhysics.SPRING_STIFFNESS
                    )
                )
                val destTab = frozenPrevTab ?: previousTab
                when {
                    isCalculatorActive -> viewModel.closeMarkCalculator()
                    isGiftSendActive -> viewModel.closeGiftSend()
                    else -> {
                        val destIdx = destTab?.let { dockTabs.indexOf(it) } ?: -1
                        if (destIdx >= 0 && pagerState.currentPage != destIdx) {
                            pagerState.scrollToPage(destIdx)
                        }
                        viewModel.navigateBack()
                    }
                }
                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                isBackCompleting = false
                frozenPrevTab = null
                predictiveBackAnim.snapTo(0f)
                commitBackAnim.snapTo(0f)
                predictiveBackDyPx = 0f
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            isBackCompleting = false
            frozenPrevTab = null
            coroutineScope.launch {
                commitBackAnim.snapTo(0f)
                predictiveBackAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = ru.mesh.expressive.ui.components.PredictiveBackPhysics.SPRING_DAMPING,
                        stiffness = ru.mesh.expressive.ui.components.PredictiveBackPhysics.SPRING_STIFFNESS
                    )
                )
                predictiveBackDyPx = 0f
            }
            throw e
        }
    }
    val profile by viewModel.studentProfile.collectAsState()
    val activeGpa by viewModel.activeGpa.collectAsState()
    val view = LocalView.current
    val context = LocalContext.current

    var isDockClickAnimating by remember { mutableStateOf(false) }

    // Sync pager when currentTab changes (e.g. from drawer or external navigation)
    LaunchedEffect(currentTab, dockTabs) {
        val targetIndex = dockTabs.indexOf(currentTab)
        if (targetIndex >= 0 && pagerState.currentPage != targetIndex && !isDockClickAnimating) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    // Real-time zero-lag sync when user swipes between tabs
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (!isDockClickAnimating && !isBackCompleting && page in dockTabs.indices) {
                val targetTab = dockTabs[page]
                if (viewModel.currentTab.value in dockTabs && viewModel.currentTab.value != targetTab) {
                    viewModel.selectTab(targetTab)
                }
            }
        }
    }

    data class DrawerEntry(
        val tab: MainTab,
        val label: String,
        val icon: ImageVector
    )

    val schoolServices = remember {
        listOf(
            DrawerEntry(MainTab.MEALS, "Питание «Москвёнок»", Icons.Rounded.Restaurant),
            DrawerEntry(MainTab.ATTENDANCE, "Посещаемость и ЕМИАС", Icons.Rounded.CheckCircle),
            DrawerEntry(MainTab.CLASSMATES, "Мой класс", Icons.Rounded.Groups),
            DrawerEntry(MainTab.SOFT_SKILLS, "Учебные навыки", Icons.Rounded.Psychology)
        )
    }

    val collegeServices = remember {
        listOf(
            DrawerEntry(MainTab.STUDENT_CARD, "Студенческий билет", Icons.Rounded.Badge),
            DrawerEntry(MainTab.GRADEBOOK, "Зачетная книжка", Icons.Rounded.MenuBook)
        )
    }

    val achievementServices = remember {
        listOf(
            DrawerEntry(MainTab.PORTFOLIO, "Портфолио и Экзамены", Icons.Rounded.MilitaryTech),
            DrawerEntry(MainTab.GIFTS, "Подарки и Звёзды", Icons.Rounded.CardGiftcard),
            DrawerEntry(MainTab.RATING, "Рейтинг успеваемости", Icons.Rounded.EmojiEvents)
        )
    }

    val systemServices = remember(viewModel.isLoggedIn) {
        listOf(
            DrawerEntry(MainTab.SETTINGS, "Настройки", Icons.Rounded.Settings),
            DrawerEntry(MainTab.AUTH, if (viewModel.isLoggedIn) "Сменить аккаунт" else "Вход mos.ru", Icons.Rounded.AccountCircle)
        )
    }

    val isGosuslugiProvider = ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.isGosuslugiProvider

    val filteredCollegeServices = remember(collegeServices, drawerVisibleTabs, isCollegeRegion) {
        if (isCollegeRegion) collegeServices.filter { it.tab in drawerVisibleTabs } else emptyList()
    }
    val filteredSchoolServices = remember(schoolServices, drawerVisibleTabs, isGosuslugiProvider) {
        schoolServices.filter {
            it.tab in drawerVisibleTabs && !(it.tab == MainTab.SOFT_SKILLS && isGosuslugiProvider)
        }
    }
    val filteredAchievementServices = remember(achievementServices, drawerVisibleTabs) {
        achievementServices.filter { it.tab in drawerVisibleTabs }
    }
    val filteredSystemServices = remember(systemServices, drawerVisibleTabs) {
        systemServices.filter { it.tab == MainTab.AUTH || it.tab == MainTab.SETTINGS || it.tab in drawerVisibleTabs }
    }

    val allScrubEntries = remember(filteredCollegeServices, filteredSchoolServices, filteredAchievementServices, filteredSystemServices) {
        filteredCollegeServices + filteredSchoolServices + filteredAchievementServices + filteredSystemServices
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubY by remember { mutableFloatStateOf(0f) }
    var currentScrubbedTab by remember { mutableStateOf<MainTab?>(null) }
    val itemYMap = remember { mutableStateMapOf<MainTab, Float>() }

    fun findEntryAtY(y: Float): DrawerEntry? {
        if (itemYMap.isEmpty()) return null
        val closestTab = itemYMap.minByOrNull { Math.abs(it.value - y) }?.key ?: return null
        return allScrubEntries.find { it.tab == closestTab }
    }

    var menuTargetRect by remember { mutableStateOf<Rect?>(null) }
    var profileTargetRect by remember { mutableStateOf<Rect?>(null) }
    var dockTargetRect by remember { mutableStateOf<Rect?>(null) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val g = ru.mesh.expressive.ui.components.PredictiveBackPhysics.interpolateGesture(predictiveBackProgress)
        // Начало жеста: от края пальца (слева -> вправо +1f, справа -> влево -1f).
        // После отпускания (commit): уходит обратно за край, от которого свайпали (справа -> +widthPx, слева -> -widthPx).
        val gestureDir = if (predictiveBackEdge == 0) 1f else -1f
        val commitDir = -gestureDir

        val dp8 = with(density) { 8.dp.toPx() }
        val dp56 = with(density) { 56.dp.toPx() }

        val gestureSlideX = gestureDir * dp56 * g
        val finalClosingOffsetX = if (isBackCompleting) {
            ru.mesh.expressive.ui.components.PredictiveBackPhysics.lerp(gestureSlideX, commitDir * widthPx, commitBackProgress)
        } else {
            gestureSlideX
        }
        val slideFraction = (kotlin.math.abs(finalClosingOffsetX) / widthPx).coerceIn(0f, 1f)

        val finalClosingScale = if (isBackCompleting) {
            ru.mesh.expressive.ui.components.PredictiveBackPhysics.lerp(
                ru.mesh.expressive.ui.components.PredictiveBackPhysics.lerp(1f, 0.90f, g),
                0.85f,
                commitBackProgress
            )
        } else {
            ru.mesh.expressive.ui.components.PredictiveBackPhysics.lerp(1f, 0.90f, g)
        }
        val finalClosingOffsetY = ru.mesh.expressive.ui.components.PredictiveBackPhysics.computeYOffsetPx(
            containerHeightPx = heightPx,
            currentRectHeightPx = heightPx * finalClosingScale,
            dyPx = predictiveBackDyPx,
            dp8Px = dp8
        )
        val finalCornerDp = (32f * (g + commitBackProgress * (1f - g))).dp

        // Параллакс заднего экрана с противоположной от commitDir стороны (-commitDir * 0.35f -> 0f)
        val activeDir = if (isBackCompleting) commitDir else gestureDir
        val finalEnteringOffsetX = -activeDir * (widthPx - kotlin.math.abs(finalClosingOffsetX)) *
            ru.mesh.expressive.ui.components.PredictiveBackPhysics.BACK_PARALLAX_FACTOR

        val hasTransparentWallpaper = MaterialTheme.colorScheme.surface.alpha < 0.99f

        val activePrevTab = if (isBackCompleting) (frozenPrevTab ?: previousTab) else previousTab
        if (!hasModalScreen && (predictiveBackProgress > 0f || isBackCompleting) && !drawerState.isOpen && activePrevTab != null) {
            val prevTab = activePrevTab
            val prevAlpha = if (hasTransparentWallpaper) {
                (g * 0.35f + slideFraction * 0.9f).coerceIn(0f, 1f)
            } else {
                1f
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = finalEnteringOffsetX
                        alpha = prevAlpha
                    }
            ) {
                Scaffold(
                    topBar = {
                        if (prevTab != MainTab.AUTH) {
                            Surface(
                                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shadowElevation = 3.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CenterAlignedTopAppBar(
                                    title = {
                                        Text(
                                            text = tabTitle(prevTab),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    navigationIcon = {
                                        IconButton(onClick = {}) {
                                            Icon(Icons.Rounded.Menu, contentDescription = null)
                                        }
                                    },
                                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                        containerColor = Color.Transparent
                                    )
                                )
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface
                ) { prevPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (prevTab == MainTab.AUTH) 0.dp else prevPadding.calculateTopPadding())
                    ) {
                        TabScreenContent(
                            tab = prevTab,
                            viewModel = viewModel,
                            isMonetEnabled = isMonetEnabled,
                            onToggleMonet = onToggleMonet
                        )
                    }
                }
                val scrimAlpha = if (hasTransparentWallpaper) {
                    0f
                } else {
                    (0.28f * (1f - slideFraction)).coerceIn(0f, 0.28f)
                }
                if (scrimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = scrimAlpha))
                    )
                }
            }
        }

        val baseLayerModifier = if (hasModalScreen) {
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = finalEnteringOffsetX
                    if (hasTransparentWallpaper) {
                        alpha = (g * 0.35f + slideFraction * 0.9f).coerceIn(0f, 1f)
                    }
                }
        } else if ((predictiveBackProgress > 0f || isBackCompleting) && !drawerState.isOpen) {
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = finalClosingScale
                    scaleY = finalClosingScale
                    translationX = finalClosingOffsetX
                    translationY = finalClosingOffsetY
                    if (hasTransparentWallpaper) {
                        alpha = (1f - g * 0.25f - slideFraction * 0.85f).coerceIn(0f, 1f)
                    } else {
                        shadowElevation = with(density) { 16.dp.toPx() } * (1f - slideFraction * 0.5f)
                    }
                    shape = RoundedCornerShape(finalCornerDp)
                    clip = true
                }
        } else {
            Modifier.fillMaxSize()
        }

        Box(modifier = baseLayerModifier) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isScrubbing,
            scrimColor = if (isScrubbing) Color.Transparent else DrawerDefaults.scrimColor,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight(),
                    drawerContainerColor = if (isScrubbing) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(allScrubEntries) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        isScrubbing = true
                                        scrubY = offset.y
                                        val entry = findEntryAtY(offset.y)
                                        currentScrubbedTab = entry?.tab
                                        entry?.let {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            viewModel.selectTab(it.tab)
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        scrubY += dragAmount.y
                                        val entry = findEntryAtY(scrubY)
                                        if (entry != null && entry.tab != currentScrubbedTab) {
                                            currentScrubbedTab = entry.tab
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            viewModel.selectTab(entry.tab)
                                        }
                                    },
                                    onDragEnd = {
                                        isScrubbing = false
                                        currentScrubbedTab = null
                                        coroutineScope.launch { drawerState.close() }
                                    },
                                    onDragCancel = {
                                        isScrubbing = false
                                        currentScrubbedTab = null
                                        coroutineScope.launch { drawerState.close() }
                                    }
                                )
                            }
                    ) {
                        // Standard drawer content (fades to alpha 0 when scrubbing)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (isScrubbing) 0f else 1f }
                                .verticalScroll(rememberScrollState())
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))

                            // Profile Header Card
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clickable {
                                        viewModel.selectTab(MainTab.SETTINGS)
                                        coroutineScope.launch { drawerState.close() }
                                    },
                                shape = ExpressiveCardShape,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!profile.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = profile.avatarUrl,
                                                contentDescription = "Аватар",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            val initials = "${profile.firstName.firstOrNull() ?: 'М'}${profile.lastName.firstOrNull() ?: 'Э'}"
                                            Text(
                                                text = initials,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${profile.firstName} ${profile.lastName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (profile.className.isNotBlank()) "${profile.className} • МЭШ" else "МЭШ",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (activeGpa > 0.0) {
                                        Surface(
                                            shape = PillShape,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = String.format(java.util.Locale.US, "%.2f", activeGpa),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (filteredCollegeServices.isNotEmpty()) {
                                Text(
                                    text = "КОЛЛЕДЖ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                                )
                                filteredCollegeServices.forEach { entry ->
                                    DrawerMenuItem(
                                        icon = entry.icon,
                                        label = entry.label,
                                        isSelected = currentTab == entry.tab,
                                        modifier = Modifier.onGloballyPositioned { coords ->
                                            itemYMap[entry.tab] = coords.boundsInRoot().top + coords.size.height / 2f
                                        },
                                        onClick = {
                                            viewModel.selectTab(entry.tab)
                                            coroutineScope.launch { drawerState.close() }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (filteredSchoolServices.isNotEmpty()) {
                                // Category: Школьные сервисы
                                Text(
                                    text = "ШКОЛЬНЫЕ СЕРВИСЫ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                                )
                                filteredSchoolServices.forEach { entry ->
                                    DrawerMenuItem(
                                        icon = entry.icon,
                                        label = entry.label,
                                        isSelected = currentTab == entry.tab,
                                        modifier = Modifier.onGloballyPositioned { coords ->
                                            itemYMap[entry.tab] = coords.boundsInRoot().top + coords.size.height / 2f
                                        },
                                        onClick = {
                                            viewModel.selectTab(entry.tab)
                                            coroutineScope.launch { drawerState.close() }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (filteredAchievementServices.isNotEmpty()) {
                                // Category: Активность и награды
                                Text(
                                    text = "АКТИВНОСТЬ И НАГРАДЫ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                                )
                                filteredAchievementServices.forEach { entry ->
                                    DrawerMenuItem(
                                        icon = entry.icon,
                                        label = entry.label,
                                        isSelected = currentTab == entry.tab,
                                        modifier = Modifier.onGloballyPositioned { coords ->
                                            itemYMap[entry.tab] = coords.boundsInRoot().top + coords.size.height / 2f
                                        },
                                        onClick = {
                                            viewModel.selectTab(entry.tab)
                                            coroutineScope.launch { drawerState.close() }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            Spacer(modifier = Modifier.height(4.dp))

                            // Category: Система
                            Text(
                                text = "СИСТЕМА",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                            )
                            filteredSystemServices.forEach { entry ->
                                DrawerMenuItem(
                                    icon = entry.icon,
                                    label = entry.label,
                                    isSelected = currentTab == entry.tab,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        itemYMap[entry.tab] = coords.boundsInRoot().top + coords.size.height / 2f
                                    },
                                    onClick = {
                                        viewModel.selectTab(entry.tab)
                                        coroutineScope.launch { drawerState.close() }
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                        }

                        // Floating Scrub Peek HUD
                        if (isScrubbing && currentScrubbedTab != null) {
                            val activeEntry = allScrubEntries.find { it.tab == currentScrubbedTab }
                            if (activeEntry != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = 16.dp.roundToPx(),
                                                    y = (scrubY - 24.dp.toPx()).toInt().coerceIn(60, 2000)
                                                )
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = activeEntry.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = activeEntry.label,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) {
        val isSnowEnabled by viewModel.isSnowEnabled.collectAsState()
        val snowModeKey by viewModel.snowMode.collectAsState()
        val snowOverCards by viewModel.snowOverCards.collectAsState()
        val snowShapeKey by viewModel.snowShape.collectAsState()
        val snowCustomCount by viewModel.snowCustomCount.collectAsState()
        val snowCustomSpeed by viewModel.snowCustomSpeed.collectAsState()
        val snowCustomWind by viewModel.snowCustomWind.collectAsState()
        val snowCustomSize by viewModel.snowCustomSize.collectAsState()
        val snowMode = remember(snowModeKey) { ru.mesh.expressive.ui.components.SnowMode.fromKey(snowModeKey) }
        val snowShape = remember(snowShapeKey) { ru.mesh.expressive.ui.components.SnowShape.fromKey(snowShapeKey) }

        Scaffold(
            topBar = {
                if (currentTab != MainTab.AUTH) {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (isSnowEnabled && (snowMode == ru.mesh.expressive.ui.components.SnowMode.HEADER || !snowOverCards)) {
                                ru.mesh.expressive.ui.components.SnowfallOverlay(
                                    mode = snowMode,
                                    shape = snowShape,
                                    customCount = snowCustomCount,
                                    customSpeed = snowCustomSpeed,
                                    customWind = snowCustomWind,
                                    customSizeScale = snowCustomSize,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                            CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = when (currentTab) {
                                        MainTab.DASHBOARD -> "Дневник МЭШ"
                                        MainTab.SCHEDULE -> "Расписание"
                                        MainTab.HOMEWORK -> "Задания"
                                        MainTab.MARKS -> "Оценки"
                                        MainTab.EXAMS -> "Портфолио и Экзамены"
                                        MainTab.PORTFOLIO -> "Портфолио и Экзамены"
                                        MainTab.GIFTS -> "Подарки и Звезды"
                                        MainTab.CLASSMATES -> "Мой класс"
                                        MainTab.SOFT_SKILLS -> "Учебные навыки"
                                        MainTab.RATING -> "Рейтинг"
                                        MainTab.ATTENDANCE -> "Посещаемость"
                                        MainTab.MEALS -> "Москвёнок"
                                        MainTab.GRADEBOOK -> "Зачетная книжка"
                                        MainTab.STUDENT_CARD -> "Студенческий билет"
                                        MainTab.SETTINGS -> "Настройки"
                                        MainTab.AUTH -> "Авторизация"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { coroutineScope.launch { drawerState.open() } },
                                        modifier = Modifier.onGloballyPositioned { menuTargetRect = it.boundsInRoot() }
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Меню")
                                    }
                                    if (searchPlacement == "HEADER_LEFT") {
                                        IconButton(
                                            onClick = {
                                                searchQuery = ""
                                                isSearchOpen = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                                        }
                                    }
                                }
                            },
                            actions = {
                                val isOffline by viewModel.isOffline.collectAsState()
                                if (isOffline) {
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.CloudOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Офлайн",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }

                                if (searchPlacement == "HEADER_RIGHT") {
                                    IconButton(
                                        onClick = {
                                            searchQuery = ""
                                            isSearchOpen = true
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                                    }
                                }

                                IconButton(
                                    onClick = { viewModel.selectTab(MainTab.SETTINGS) },
                                    modifier = Modifier.onGloballyPositioned { profileTargetRect = it.boundsInRoot() }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!profile.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = profile.avatarUrl,
                                                contentDescription = "Аватар",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (profile.firstName.isNotBlank() && profile.lastName.isNotBlank()) {
                                            val initials = "${profile.firstName.first()}${profile.lastName.first()}"
                                            Text(
                                                text = initials,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = "Профиль",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = Color.Transparent
                            )
                        )
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) { paddingValues ->
            val topPad = if (currentTab == MainTab.AUTH) 0.dp else paddingValues.calculateTopPadding()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPad)
            ) {
                if (isSnowEnabled && !snowOverCards && snowMode != ru.mesh.expressive.ui.components.SnowMode.HEADER && currentTab != MainTab.AUTH) {
                    ru.mesh.expressive.ui.components.SnowfallOverlay(
                        mode = snowMode,
                        shape = snowShape,
                        customCount = snowCustomCount,
                        customSpeed = snowCustomSpeed,
                        customWind = snowCustomWind,
                        customSizeScale = snowCustomSize,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (currentTab in dockTabs) {
                    HorizontalPager(
                        state = pagerState,
                        beyondBoundsPageCount = 3,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (dockTabs.getOrNull(page)) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                viewModel = viewModel,
                                onNavigate = { viewModel.selectTab(it) }
                            )
                            MainTab.SCHEDULE -> ScheduleScreen(viewModel = viewModel)
                            MainTab.HOMEWORK -> HomeworkScreen(viewModel = viewModel)
                            MainTab.MARKS -> MarksScreen(viewModel = viewModel)
                            MainTab.EXAMS -> PortfolioScreen(viewModel = viewModel, initialTabIndex = 3)
                            MainTab.PORTFOLIO -> PortfolioScreen(viewModel = viewModel)
                            MainTab.GIFTS -> GiftsScreen(viewModel = viewModel)
                            MainTab.CLASSMATES -> ClassmatesScreen(viewModel = viewModel)
                            MainTab.SOFT_SKILLS -> SoftSkillsScreen(viewModel = viewModel)
                            MainTab.RATING -> RatingScreen(viewModel = viewModel)
                            MainTab.ATTENDANCE -> AttendanceScreen(viewModel = viewModel)
                            MainTab.MEALS -> MealsScreen(viewModel = viewModel)
                            MainTab.GRADEBOOK -> GradebookScreen(viewModel = viewModel)
                            MainTab.STUDENT_CARD -> StudentCardScreen(viewModel = viewModel)
                            MainTab.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                isMonetEnabled = isMonetEnabled,
                                onToggleMonet = onToggleMonet,
                                onNavigateToAuth = { viewModel.selectTab(MainTab.AUTH) }
                            )
                            else -> {}
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            if (isBackCompleting) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(animationSpec = androidx.compose.animation.core.spring(stiffness = 500f)) togetherWith
                                fadeOut(animationSpec = androidx.compose.animation.core.spring(stiffness = 500f))
                            }
                        },
                        label = "SecondaryScreen"
                    ) { tab ->
                        when (tab) {
                            MainTab.EXAMS -> PortfolioScreen(viewModel = viewModel, initialTabIndex = 3)
                            MainTab.PORTFOLIO -> PortfolioScreen(viewModel = viewModel)
                            MainTab.GIFTS -> GiftsScreen(viewModel = viewModel)
                            MainTab.CLASSMATES -> ClassmatesScreen(viewModel = viewModel)
                            MainTab.SOFT_SKILLS -> SoftSkillsScreen(viewModel = viewModel)
                            MainTab.RATING -> RatingScreen(viewModel = viewModel)
                            MainTab.ATTENDANCE -> AttendanceScreen(viewModel = viewModel)
                            MainTab.MEALS -> MealsScreen(viewModel = viewModel)
                            MainTab.GRADEBOOK -> GradebookScreen(viewModel = viewModel)
                            MainTab.STUDENT_CARD -> StudentCardScreen(viewModel = viewModel)
                            MainTab.AUTH -> AuthScreen(
                                viewModel = viewModel,
                                onAuthSuccess = { viewModel.selectTab(MainTab.DASHBOARD) }
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                isMonetEnabled = isMonetEnabled,
                                onToggleMonet = onToggleMonet,
                                onNavigateToAuth = { viewModel.selectTab(MainTab.AUTH) }
                            )
                            else -> {}
                        }
                    }
                }

                if (currentTab != MainTab.AUTH) {
                    val isHaptic = ru.mesh.expressive.ui.components.LocalHapticFeedbackEnabled.current
                    val haptic = LocalHapticFeedback.current
                    val onDockTabSelected: (MainTab) -> Unit = { tab ->
                        if (isHaptic) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.selectTab(tab)
                        val targetIndex = dockTabs.indexOf(tab)
                        if (targetIndex >= 0 && pagerState.currentPage != targetIndex) {
                            coroutineScope.launch {
                                pagerState.scrollToPage(targetIndex)
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedContent(
                        targetState = isSearchOpen,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        transitionSpec = {
                            if (targetState) {
                                (fadeIn(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                                    slideInVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) { it / 2 } +
                                    androidx.compose.animation.scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f))) togetherWith
                                    (fadeOut(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                                        slideOutVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) { it / 3 } +
                                        androidx.compose.animation.scaleOut(targetScale = 0.94f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)))
                            } else {
                                (fadeIn(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                                    slideInVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) { it / 3 } +
                                    androidx.compose.animation.scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f))) togetherWith
                                    (fadeOut(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                                        slideOutVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) { it / 2 } +
                                        androidx.compose.animation.scaleOut(targetScale = 0.92f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)))
                            }
                        },
                        label = "dock_search_morph"
                    ) { searchActive ->
                        if (searchActive) {
                            val searchResults = remember(searchQuery) {
                                viewModel.searchApp(searchQuery).map { r ->
                                    ru.mesh.expressive.ui.components.DockSearchResultMinimal(
                                        id = r.id,
                                        title = r.title,
                                        subtitle = r.subtitle,
                                        targetTab = r.targetTab,
                                        icon = ru.mesh.expressive.ui.components.mainTabMeta(r.targetTab).first,
                                        payload = r
                                    )
                                }
                            }
                            ru.mesh.expressive.ui.components.DockSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                results = searchResults,
                                onResultClick = { result ->
                                    isSearchOpen = false
                                    searchQuery = ""
                                    val fullResult = result.payload as? ru.mesh.expressive.ui.viewmodel.DockSearchResult
                                    if (fullResult != null) {
                                        viewModel.navigateFromSearch(fullResult)
                                        val idx = dockTabs.indexOf(fullResult.targetTab)
                                        if (idx >= 0 && pagerState.currentPage != idx) {
                                            coroutineScope.launch { pagerState.scrollToPage(idx) }
                                        }
                                    } else {
                                        onDockTabSelected(result.targetTab)
                                    }
                                },
                                onDismiss = {
                                    isSearchOpen = false
                                    searchQuery = ""
                                }
                            )
                        } else if (dockStyle == "CAPSULE") {
                            val effectiveRightAction = when (searchPlacement) {
                                "DOCK" -> "SEARCH"
                                else -> if (dockRightAction == "SEARCH") "NONE" else dockRightAction
                            }
                            ru.mesh.expressive.ui.components.ExpressiveCapsuleDock(
                                currentTab = currentTab,
                                tabs = dockTabs,
                                onTabSelected = onDockTabSelected,
                                rightAction = effectiveRightAction,
                                onRightActionClick = {
                                    when (effectiveRightAction) {
                                        "SETTINGS" -> viewModel.selectTab(MainTab.SETTINGS)
                                        "SEARCH" -> {
                                            searchQuery = ""
                                            isSearchOpen = true
                                        }
                                        "DRAWER" -> coroutineScope.launch { drawerState.open() }
                                    }
                                },
                                modifier = Modifier.onGloballyPositioned { dockTargetRect = it.boundsInRoot() }
                            )
                        } else {
                            ExpressiveFloatingDock(
                                currentTab = currentTab,
                                tabs = dockTabs,
                                onTabSelected = onDockTabSelected,
                                onSearchClick = if (searchPlacement == "DOCK") {
                                    {
                                        searchQuery = ""
                                        isSearchOpen = true
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.onGloballyPositioned { dockTargetRect = it.boundsInRoot() }
                            )
                        }
                    }
                }
            }
        }
        if (isSnowEnabled && snowOverCards && snowMode != ru.mesh.expressive.ui.components.SnowMode.HEADER && currentTab != MainTab.AUTH) {
            ru.mesh.expressive.ui.components.SnowfallOverlay(
                mode = snowMode,
                shape = snowShape,
                customCount = snowCustomCount,
                customSpeed = snowCustomSpeed,
                customWind = snowCustomWind,
                customSizeScale = snowCustomSize,
                alphaMultiplier = 0.45f,
                modifier = Modifier.fillMaxSize()
            )
        }
        }

        if (hasModalScreen && !hasTransparentWallpaper) {
            val modalScrimAlpha = (0.28f * (1f - slideFraction)).coerceIn(0f, 0.28f)
            if (modalScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = modalScrimAlpha))
                )
            }
        }
        }

        val modalPredictiveModifier = if ((predictiveBackProgress > 0f || isBackCompleting) && hasModalScreen) {
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = finalClosingScale
                    scaleY = finalClosingScale
                    translationX = finalClosingOffsetX
                    translationY = finalClosingOffsetY
                    if (hasTransparentWallpaper) {
                        alpha = (1f - g * 0.25f - slideFraction * 0.85f).coerceIn(0f, 1f)
                    } else {
                        shadowElevation = with(density) { 18.dp.toPx() } * (1f - slideFraction * 0.5f)
                    }
                    shape = RoundedCornerShape(finalCornerDp)
                    clip = true
                }
        } else {
            Modifier.fillMaxSize()
        }

        AnimatedVisibility(
            visible = isCalculatorActive && calculatorSubject != null,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) { it / 4 } + fadeIn(animationSpec = spring(stiffness = 460f)),
            exit = if (isBackCompleting) {
                ExitTransition.None
            } else {
                fadeOut(animationSpec = spring(stiffness = 500f)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = 500f)
                )
            }
        ) {
            calculatorSubject?.let { subj ->
                Box(modifier = modalPredictiveModifier) {
                    MarkCalculatorScreen(
                        subject = subj,
                        viewModel = viewModel,
                        onBack = { viewModel.closeMarkCalculator() }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !isCalculatorActive && isGiftSendActive,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) { it / 4 } + fadeIn(animationSpec = spring(stiffness = 460f)),
            exit = if (isBackCompleting) {
                ExitTransition.None
            } else {
                fadeOut(animationSpec = spring(stiffness = 500f)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = 500f)
                )
            }
        ) {
            Box(modifier = modalPredictiveModifier) {
                GiftSendScreen(viewModel = viewModel)
            }
        }

        ru.mesh.expressive.ui.components.LessonDetailBottomSheet(viewModel = viewModel)
        ru.mesh.expressive.ui.components.MarkDetailBottomSheet(viewModel = viewModel)
        ru.mesh.expressive.ui.components.HomeworkDetailBottomSheet(viewModel = viewModel)
        ru.mesh.expressive.ui.components.TestExecutionWebViewDialog(viewModel = viewModel)

        if (showOnboardingGuide && currentTab != MainTab.AUTH) {
            ru.mesh.expressive.ui.components.OnboardingGuideOverlay(
                menuRect = menuTargetRect,
                profileRect = profileTargetRect,
                dockRect = dockTargetRect,
                initialUpdatesEnabled = isAutoUpdatesAndCounterEnabled,
                onUpdatesEnabledChange = { viewModel.toggleAutoUpdatesAndCounter(it) },
                onDismiss = { viewModel.completeOnboardingGuide() }
            )
        }

        availableUpdate?.let { release ->
            ru.mesh.expressive.ui.components.UpdateAvailableDialog(
                releaseInfo = release,
                onDismiss = { viewModel.dismissUpdateDialog(skipThisVersion = true) },
                onFallbackOpenBrowser = { targetUrl ->
                    try {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(targetUrl))
                        context.startActivity(intent)
                    } catch (_: Exception) {}
                    viewModel.dismissUpdateDialog(skipThisVersion = false)
                }
            )
        }

        if (isTokenRefreshing && !isTokenRefreshOverlayDismissed) {
            TokenRefreshOverlay(
                onDismiss = { viewModel.dismissTokenRefreshOverlay() }
            )
        }

        if (showReAuthDialog) {
            ReAuthDialog(
                onDismiss = { viewModel.dismissReAuthDialog() },
                onReAuth = {
                    viewModel.dismissReAuthDialog()
                    viewModel.selectTab(MainTab.AUTH)
                }
            )
        }
    }
}

private fun tabTitle(tab: MainTab): String = when (tab) {
    MainTab.DASHBOARD -> "Дневник МЭШ"
    MainTab.SCHEDULE -> "Расписание"
    MainTab.HOMEWORK -> "Задания"
    MainTab.MARKS -> "Оценки"
    MainTab.EXAMS -> "Портфолио и Экзамены"
    MainTab.PORTFOLIO -> "Портфолио и Экзамены"
    MainTab.GIFTS -> "Звезды и подарки"
    MainTab.CLASSMATES -> "Мой класс"
    MainTab.SOFT_SKILLS -> "Учебные навыки"
    MainTab.RATING -> "Рейтинг класса"
    MainTab.ATTENDANCE -> "Посещаемость и справки"
    MainTab.MEALS -> "Москвёнок и буфет"
    MainTab.GRADEBOOK -> "Зачетная книжка"
    MainTab.STUDENT_CARD -> "Студенческий билет"
    MainTab.SETTINGS -> "Настройки"
    MainTab.AUTH -> "Авторизация"
}

@Composable
private fun TabScreenContent(
    tab: MainTab,
    viewModel: MeshMainViewModel,
    isMonetEnabled: Boolean,
    onToggleMonet: (Boolean) -> Unit
) {
    when (tab) {
        MainTab.DASHBOARD -> DashboardScreen(
            viewModel = viewModel,
            onNavigate = { viewModel.selectTab(it) }
        )
        MainTab.SCHEDULE -> ScheduleScreen(viewModel = viewModel)
        MainTab.HOMEWORK -> HomeworkScreen(viewModel = viewModel)
        MainTab.MARKS -> MarksScreen(viewModel = viewModel)
        MainTab.EXAMS -> PortfolioScreen(viewModel = viewModel, initialTabIndex = 3)
        MainTab.PORTFOLIO -> PortfolioScreen(viewModel = viewModel)
        MainTab.GIFTS -> GiftsScreen(viewModel = viewModel)
        MainTab.CLASSMATES -> ClassmatesScreen(viewModel = viewModel)
        MainTab.SOFT_SKILLS -> SoftSkillsScreen(viewModel = viewModel)
        MainTab.RATING -> RatingScreen(viewModel = viewModel)
        MainTab.ATTENDANCE -> AttendanceScreen(viewModel = viewModel)
        MainTab.MEALS -> MealsScreen(viewModel = viewModel)
        MainTab.GRADEBOOK -> GradebookScreen(viewModel = viewModel)
        MainTab.STUDENT_CARD -> StudentCardScreen(viewModel = viewModel)
        MainTab.AUTH -> AuthScreen(
            viewModel = viewModel,
            onAuthSuccess = { viewModel.selectTab(MainTab.DASHBOARD) }
        )
        MainTab.SETTINGS -> SettingsScreen(
            viewModel = viewModel,
            isMonetEnabled = isMonetEnabled,
            onToggleMonet = onToggleMonet,
            onNavigateToAuth = { viewModel.selectTab(MainTab.AUTH) }
        )
    }
}

@Composable
fun DrawerMenuItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        label = {
            Text(
                text = label,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        },
        selected = isSelected,
        onClick = onClick,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 2.dp),
        shape = PillShape,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
fun ExpressiveFloatingDock(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<MainTab> = listOf(MainTab.DASHBOARD, MainTab.SCHEDULE, MainTab.HOMEWORK, MainTab.MARKS),
    onSearchClick: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tabEntries = remember(tabs) {
        tabs.map { tab ->
            val (activeIcon, inactiveIcon, label) = ru.mesh.expressive.ui.components.mainTabMeta(tab)
            Triple(tab, activeIcon to inactiveIcon, label)
        }
    }
    val tabEntriesState by rememberUpdatedState(tabEntries)

    val currentTabState by rememberUpdatedState(currentTab)
    val onTabSelectedState by rememberUpdatedState(onTabSelected)
    var dockWidth by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val spatialSpring = remember { spring<Float>(dampingRatio = 0.85f, stiffness = 500f) }
    val dpSpring = remember { spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.85f, stiffness = 500f) }
    val colorSpring = remember { spring<Color>(dampingRatio = 1f, stiffness = 900f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { coords ->
                        dockWidth = coords.size.width.toFloat()
                    }
                    .pointerInput(tabEntries.size) {
                        val dragThresholdPx = density.run { 10.dp.toPx() }
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val touchStartX = down.position.x
                                var dragActive = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break

                                    val dx = change.position.x - touchStartX
                                    val uptime = change.uptimeMillis - down.uptimeMillis

                                    if (!dragActive && (uptime > 150L || kotlin.math.abs(dx) > dragThresholdPx)) {
                                        dragActive = true
                                        isDragging = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }

                                    if (dragActive) {
                                        change.consume()
                                        val entries = tabEntriesState
                                        if (dockWidth > 0f && entries.isNotEmpty()) {
                                            val slotWidth = dockWidth / entries.size.toFloat()
                                            val slotIndex = (change.position.x / slotWidth).toInt().coerceIn(0, entries.lastIndex)
                                            val targetTab = entries[slotIndex].first
                                            if (targetTab != currentTabState) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTabSelectedState(targetTab)
                                            }
                                        }
                                    }
                                }

                                if (dragActive) {
                                    isDragging = false
                                }
                            }
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabEntries.forEachIndexed { index, (tab, icons, label) ->
                    val isSelected = currentTab == tab
                    val isFirst = index == 0
                    val isLast = index == tabEntries.lastIndex

                    val segmentWeight by animateFloatAsState(
                        targetValue = if (isSelected) 2.1f else 1f,
                        animationSpec = spatialSpring,
                        label = "dockWeight_$index"
                    )
                    val startRadius by animateDpAsState(
                        targetValue = if (isSelected || isFirst) 28.dp else 12.dp,
                        animationSpec = dpSpring,
                        label = "dockStartRadius_$index"
                    )
                    val endRadius by animateDpAsState(
                        targetValue = if (isSelected || (isLast && onSearchClick == null)) 28.dp else 12.dp,
                        animationSpec = dpSpring,
                        label = "dockEndRadius_$index"
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = colorSpring,
                        label = "dockBg_$index"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = colorSpring,
                        label = "dockFg_$index"
                    )
                    val shadowElevation by animateDpAsState(
                        targetValue = when {
                            isSelected && isDragging -> 8.dp
                            isSelected -> 4.dp
                            else -> 1.dp
                        },
                        animationSpec = dpSpring,
                        label = "dockElev_$index"
                    )
                    val activeScale by animateFloatAsState(
                        targetValue = if (isSelected && isDragging) 1.04f else 1f,
                        animationSpec = spatialSpring,
                        label = "dockScale_$index"
                    )

                    val segmentShape = RoundedCornerShape(
                        topStart = startRadius,
                        bottomStart = startRadius,
                        topEnd = endRadius,
                        bottomEnd = endRadius
                    )

                    Surface(
                        modifier = Modifier
                            .weight(segmentWeight)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = activeScale
                                scaleY = activeScale
                            }
                            .clip(segmentShape)
                            .clickable { onTabSelected(tab) },
                        shape = segmentShape,
                        color = containerColor,
                        shadowElevation = shadowElevation
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (isSelected) 12.dp else 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) icons.first else icons.second,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(if (isSelected) 20.dp else 22.dp)
                                )
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(animationSpec = spring(dampingRatio = 1f, stiffness = 1600f)) +
                                        expandHorizontally(animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)),
                                    exit = fadeOut(animationSpec = spring(dampingRatio = 1f, stiffness = 1600f)) +
                                        shrinkHorizontally(animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onSearchClick != null) {
                val searchShape = RoundedCornerShape(
                    topStart = 12.dp,
                    bottomStart = 12.dp,
                    topEnd = 28.dp,
                    bottomEnd = 28.dp
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSearchClick()
                    },
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight(),
                    shape = searchShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 2.dp
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Поиск",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 412, heightDp = 390)
@Composable
fun ExpressiveDockRedesignPreview() {
    val greenMonet = darkColorScheme(
        primary = Color(0xFF8CD6A4),
        onPrimary = Color(0xFF00391D),
        primaryContainer = Color(0xFF0A522D),
        onPrimaryContainer = Color(0xFFA7F3BF),
        secondaryContainer = Color(0xFF284D37),
        onSecondaryContainer = Color(0xFFC6EBD0),
        background = Color(0xFF111411),
        surface = Color(0xFF111411),
        onSurface = Color(0xFFE1E3DF),
        onSurfaceVariant = Color(0xFFC1C9C0),
        surfaceContainer = Color(0xFF1D211D),
        surfaceContainerHigh = Color(0xFF232823),
        surfaceContainerHighest = Color(0xFF2F352F),
        outlineVariant = Color(0xFF414942),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005)
    )
    MaterialTheme(colorScheme = greenMonet) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Вариант 1: M3 Expressive Expanding Pill Dock
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Вариант 1: Капсула с раскрытием активного таба",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.height(46.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                    Text("Расписание", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                IconButton(onClick = {}) {
                                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Grade, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Вариант 2: Сбалансированная капсула (все подписи)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Вариант 2: Сбалансированная капсула (все подписи)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val items = listOf(
                                Triple("Главная", Icons.Rounded.Home, false),
                                Triple("Уроки", Icons.Rounded.CalendarToday, true),
                                Triple("ДЗ", Icons.Rounded.EditNote, false),
                                Triple("Оценки", Icons.Rounded.Grade, false)
                            )
                            items.forEach { (label, icon, active) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(30.dp)
                                            .width(56.dp)
                                            .clip(CircleShape)
                                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Вариант 3: M3 Expressive Morphing Connected Dock (без общей оболочки, зазор 4dp, морфинг углов и цвета)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Вариант 3: M3 Connected Morphing Dock (сегменты + бейджи)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Главная (внешний левый край 28dp, внутренний 12dp)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                            }
                        }
                        // Активный таб — полная пилюля в primary + onPrimary (расширенный)
                        Surface(
                            modifier = Modifier
                                .weight(2.1f)
                                .fillMaxHeight(),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Уроки", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1)
                            }
                        }
                        // Задания (внутренний 12dp + бейдж)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 10.dp)
                                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                        Text("3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
                                    }
                                }
                            }
                        }
                        // Оценки (внешний правый край 28dp, внутренний 12dp)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 28.dp, bottomEnd = 28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Grade, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 412, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SegmentedDockWithSearchPreview() {
    ru.mesh.expressive.ui.theme.MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveFloatingDock(
                    currentTab = MainTab.DASHBOARD,
                    onTabSelected = {},
                    onSearchClick = {}
                )
                ExpressiveFloatingDock(
                    currentTab = MainTab.HOMEWORK,
                    onTabSelected = {},
                    onSearchClick = {}
                )
            }
        }
    }
}
