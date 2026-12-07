package ru.mesh.expressive.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.mesh.expressive.R
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM
import ru.mesh.expressive.ui.viewmodel.MainTab

@Composable
fun ExpressiveWidgetScaffold(
    targetTab: MainTab,
    palette: WidgetPalette,
    outerPadding: Dp = WidgetTokens.OuterPadding,
    cornerRadius: Dp = WidgetTokens.OuterRadius,
    containerColor: Color = palette.active.surfaceContainerLow,
    clickableRoot: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = GlanceModifier
        .fillMaxSize()
        .cornerRadius(cornerRadius)
        .background(ColorProvider(containerColor.copy(alpha = palette.containerAlpha)))
    val finalMod = (if (clickableRoot) base.clickable(openAppTabAction(targetTab)) else base)
        .padding(outerPadding)
    Column(
        modifier = finalMod,
        content = content
    )
}

@Composable
fun ExpressiveWidgetHeader(
    title: String,
    subtitle: String? = null,
    palette: WidgetPalette,
    showRefresh: Boolean = false,
    badgeText: String? = null,
    badgeContainerColor: Color = palette.active.primaryContainer,
    badgeContentColor: Color = palette.active.onPrimaryContainer,
    onClick: Action? = null
) {
    val rowMod = GlanceModifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick) else it }
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            WidgetFontText(
                text = title,
                color = palette.active.onSurface,
                fontSizeSp = 14f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                maxWidthDp = 210f
            )
            if (!subtitle.isNullOrBlank()) {
                WidgetFontText(
                    text = subtitle,
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    maxWidthDp = 210f
                )
            }
        }
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = GlanceModifier
                    .cornerRadius(99.dp)
                    .background(ColorProvider(badgeContainerColor))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                WidgetFontText(
                    text = badgeText,
                    color = badgeContentColor,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 110f
                )
            }
        }
        if (showRefresh) {
            Spacer(GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(ColorProvider(palette.active.surfaceContainerHigh))
                    .clickable(actionRunCallback<RefreshWidgetsAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Обновить",
                    colorFilter = ColorFilter.tint(ColorProvider(palette.active.onSurface)),
                    modifier = GlanceModifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ExpressiveInnerCard(
    palette: WidgetPalette,
    containerColor: Color = palette.active.surfaceContainerHigh,
    radius: Dp = WidgetTokens.InnerRadius,
    padding: Dp = 10.dp,
    onClick: Action? = null,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier
        .cornerRadius(radius)
        .background(ColorProvider(containerColor))
    val withClick = if (onClick != null) base.clickable(onClick) else base
    Column(
        modifier = withClick.padding(padding),
        content = content
    )
}

@Composable
fun ExpressiveMarkPill(
    text: String,
    markValue: Int,
    isDark: Boolean,
    size: Dp = 28.dp,
    cornerRadius: Dp = 8.dp
) {
    val (bg, fg) = WidgetThemeResolver.scoreColors(markValue, isDark)
    Box(
        modifier = GlanceModifier
            .size(size)
            .cornerRadius(cornerRadius)
            .background(ColorProvider(bg)),
        contentAlignment = Alignment.Center
    ) {
        WidgetFontText(
            text = text,
            color = fg,
            fontSizeSp = 12f,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            maxWidthDp = 24f
        )
    }
}

/**
 * M3 Expressive Segmented List Row with concentric outer corners (12dp) and tight inner seam corners (4dp).
 */
@Composable
fun ExpressiveSegmentedRow(
    index: Int,
    count: Int,
    palette: WidgetPalette,
    containerColor: Color = palette.active.surfaceContainerHigh,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 6.dp,
    onClick: Action? = null,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable RowScope.() -> Unit
) {
    val rOuter = 36f // 12dp @ 3x
    val rInner = 12f // 4dp @ 3x
    val (tl, tr, br, bl) = when {
        count <= 1 -> listOf(rOuter, rOuter, rOuter, rOuter)
        index == 0 -> listOf(rOuter, rOuter, rInner, rInner)
        index == count - 1 -> listOf(rInner, rInner, rOuter, rOuter)
        else -> listOf(rInner, rInner, rInner, rInner)
    }
    val bmp = WidgetBackgroundRenderer.renderAsymmetricCardBitmap(
        widthPx = 420,
        heightPx = 96,
        fillColor = containerColor,
        topLeftPx = tl,
        topRightPx = tr,
        bottomRightPx = br,
        bottomLeftPx = bl
    )
    val boxMod = modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick) else it }
    Box(
        modifier = boxMod,
        contentAlignment = Alignment.CenterStart
    ) {
        Image(
            provider = ImageProvider(bmp),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun WidgetAuthRequiredContent(
    title: String,
    palette: WidgetPalette
) {
    ExpressiveWidgetScaffold(
        targetTab = MainTab.AUTH,
        palette = palette
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WidgetFontText(
                text = title,
                color = palette.active.onSurface,
                fontSizeSp = 13f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                maxWidthDp = 180f
            )
            Spacer(GlanceModifier.height(4.dp))
            WidgetFontText(
                text = "Войдите в Дневник МЭШ",
                color = palette.active.primary,
                fontSizeSp = 11f,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                maxWidthDp = 180f
            )
        }
    }
}

@Composable
fun WidgetFontText(
    text: String,
    color: Color,
    fontSizeSp: Float,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    maxWidthDp: Float = 240f,
    modifier: GlanceModifier = GlanceModifier
) {
    val ctx = LocalContext.current
    val session = SessionManager(ctx)
    val fontId = session.widgetFontId
    val fontScale = session.widgetFontScale
    val weightDelta = session.widgetFontWeightDelta

    if (fontId == APP_FONT_SYSTEM && kotlin.math.abs(fontScale - 1f) < 0.01f && weightDelta == 0) {
        Text(
            text = text,
            modifier = modifier,
            style = TextStyle(
                color = ColorProvider(color),
                fontSize = fontSizeSp.sp,
                fontWeight = fontWeight
            ),
            maxLines = maxLines
        )
        return
    }

    val baseWeight = when (fontWeight) {
        FontWeight.Bold -> 700
        FontWeight.Medium -> 500
        else -> 400
    }
    val rendered = WidgetBackgroundRenderer.renderWidgetTextBitmap(
        context = ctx,
        text = text,
        fontId = fontId,
        fontScale = fontScale,
        fontWeightDelta = weightDelta,
        baseSp = fontSizeSp,
        baseWeight = baseWeight,
        color = color,
        maxWidthDp = maxWidthDp
    )
    Image(
        provider = ImageProvider(rendered.bitmap),
        contentDescription = text,
        modifier = modifier
            .width(rendered.widthDp.dp)
            .height(rendered.heightDp.dp),
        contentScale = ContentScale.Fit
    )
}
