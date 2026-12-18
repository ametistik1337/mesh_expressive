package ru.mesh.expressive.ui.components

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.mesh.expressive.MeshApplication
import ru.mesh.expressive.feature.cdz.CdzNativeScreen
import ru.mesh.expressive.feature.cdz.CdzSolveViewModel
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

/**
 * Полноэкранный нативный решатель ЦДЗ в отдельном окне [Dialog].
 *
 * Изолирован от основного окна приложения (собственные статус-бар, хедер и инсеты),
 * рисует реальные пользовательские обои с заблюренным хедером и непрозрачными карточками.
 */
@Composable
fun CdzSolveOverlay(viewModel: MeshMainViewModel) {
    val launch by viewModel.activeCdzSolve.collectAsState()
    val current = launch ?: return

    val context = LocalContext.current
    val application = (context.applicationContext as? Application)
        ?: (MeshApplication.appContext as? Application)
        ?: return

    val wallpaperPath by viewModel.wallpaperPath.collectAsState()
    val wallpaperDim by viewModel.wallpaperDim.collectAsState()
    val wallpaperBlur by viewModel.wallpaperBlur.collectAsState()
    val isDarkTheme = LocalIsDarkTheme.current
    val hasWallpaper = !wallpaperPath.isNullOrBlank()

    val solveViewModel: CdzSolveViewModel = viewModel(
        key = "cdz-solve-${current.nonce}",
        factory = CdzSolveViewModel.Factory(
            app = application,
            sessionManager = viewModel.sessionManager,
            url = current.url,
            refreshLaunchUrl = { viewModel.refreshActiveTestLaunchUrl() },
            materialUuid = current.materialUuid,
            homeworkEntryId = current.homeworkEntryId,
        ),
    )

    Dialog(
        onDismissRequest = { viewModel.closeCdzSolve() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    window.setDimAmount(0f)
                    @Suppress("DEPRECATION")
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !isDarkTheme
                        isAppearanceLightNavigationBars = !isDarkTheme
                    }
                }
            }
        }

        var dialogBoxSize by remember { mutableStateOf(IntSize.Zero) }
        val blurredWallpaperState = rememberBlurredWallpaperState(
            wallpaperPath = wallpaperPath,
            dimAlpha = wallpaperDim,
            blurRadius = wallpaperBlur,
            isDarkTheme = isDarkTheme,
            targetWidthPx = dialogBoxSize.width,
            targetHeightPx = dialogBoxSize.height,
        )

        CompositionLocalProvider(LocalBlurredWallpaper provides blurredWallpaperState) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (hasWallpaper) {
                            Color.Transparent
                        } else {
                            MaterialTheme.colorScheme.background.copy(alpha = 1f)
                        }
                    )
                    .onSizeChanged { dialogBoxSize = it },
            ) {
                if (hasWallpaper) {
                    WallpaperBackground(
                        wallpaperPath = wallpaperPath,
                        dimAlpha = wallpaperDim,
                        blurRadius = wallpaperBlur,
                        isDarkTheme = isDarkTheme,
                    )
                }
                CdzNativeScreen(
                    viewModel = solveViewModel,
                    title = current.title,
                    pageUrl = current.url,
                    hasWallpaper = hasWallpaper,
                    onClose = { viewModel.closeCdzSolve() },
                    onOpenResult = { url -> viewModel.openCdzResult(url) },
                    onOpenInBrowser = {
                        viewModel.closeCdzSolve()
                        viewModel.openTestInAppBrowser(current.url, current.title)
                    },
                    onOpenExternalBrowser = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(current.url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    },
                )
            }
        }
    }
}
