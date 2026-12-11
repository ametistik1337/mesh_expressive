package ru.mesh.expressive.ui.preview

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.DashboardBlockType
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.MealsBalance
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.ui.components.BlurredWallpaperState
import ru.mesh.expressive.ui.components.ExpressiveCapsuleDock
import ru.mesh.expressive.ui.components.LocalBlurredWallpaper
import ru.mesh.expressive.ui.components.liveDockBackdropBlur
import ru.mesh.expressive.ui.components.stackBlurInPlace
import ru.mesh.expressive.ui.screens.DashboardContent
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.viewmodel.DashboardDay
import ru.mesh.expressive.ui.viewmodel.MainTab
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Generates a rich, lush botanical-floral & liquid-silk wallpaper bitmap
 * with high local contrast and vivid color transitions so optical edge
 * refraction and chromatic dispersion of Liquid Glass are clearly visible.
 */
private fun createLushWallpaperBitmap(width: Int, height: Int, darkTheme: Boolean): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Deep lush sky/garden backdrop gradient
    paint.shader = LinearGradient(
        0f, 0f, width.toFloat(), height.toFloat(),
        if (darkTheme) {
            intArrayOf(
                0xFF0A1628.toInt(),
                0xFF132A3E.toInt(),
                0xFF28193D.toInt(),
                0xFF0F2C2B.toInt()
            )
        } else {
            intArrayOf(
                0xFF1D4E89.toInt(),
                0xFF00B2CA.toInt(),
                0xFFF79256.toInt(),
                0xFF7DCFB6.toInt()
            )
        },
        floatArrayOf(0f, 0.35f, 0.7f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

    // Vivid glowing silk-floral orbs
    data class Orb(val cx: Float, val cy: Float, val r: Float, val c0: Int, val c1: Int)
    val orbs = listOf(
        Orb(0.18f, 0.14f, 0.42f, 0xFFFF5E7E.toInt(), 0x00FF5E7E),
        Orb(0.84f, 0.18f, 0.46f, 0xFF00E5FF.toInt(), 0x0000E5FF),
        Orb(0.55f, 0.36f, 0.40f, 0xFFFFB703.toInt(), 0x00FFB703),
        Orb(0.16f, 0.54f, 0.44f, 0xFF2EC4B6.toInt(), 0x002EC4B6),
        Orb(0.86f, 0.62f, 0.48f, 0xFFC77DFF.toInt(), 0x00C77DFF),
        Orb(0.32f, 0.84f, 0.46f, 0xFFFF6B6B.toInt(), 0x00FF6B6B),
        Orb(0.82f, 0.90f, 0.42f, 0xFF38EF7D.toInt(), 0x0038EF7D)
    )
    for (o in orbs) {
        paint.shader = RadialGradient(
            width * o.cx,
            height * o.cy,
            width * o.r,
            intArrayOf(o.c0, o.c1),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(width * o.cx, height * o.cy, width * o.r, paint)
    }

    // Lush layered translucent petals / leaves with crisp sunlit veins
    val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width * 0.0045f
    }

    data class FlowerCluster(val cx: Float, val cy: Float, val radius: Float, val colorA: Int, val colorB: Int, val count: Int)
    val clusters = listOf(
        FlowerCluster(0.78f, 0.12f, 0.28f, 0xCCFF758F.toInt(), 0xAAFFD166.toInt(), 7),
        FlowerCluster(0.18f, 0.34f, 0.30f, 0xCC06D6A0.toInt(), 0xAA118AB2.toInt(), 8),
        FlowerCluster(0.85f, 0.48f, 0.32f, 0xCC9D4EDD.toInt(), 0xAAFF4D6D.toInt(), 7),
        FlowerCluster(0.24f, 0.70f, 0.30f, 0xCCFF9F1C.toInt(), 0xAAFF595E.toInt(), 8),
        FlowerCluster(0.72f, 0.86f, 0.28f, 0xCC00F5D4.toInt(), 0xAA4361EE.toInt(), 7)
    )

    for (cl in clusters) {
        val cx = width * cl.cx
        val cy = height * cl.cy
        val r = width * cl.radius
        for (i in 0 until cl.count) {
            val angle = (i.toFloat() / cl.count) * (2.0 * Math.PI)
            val tipX = cx + (cos(angle) * r).toFloat()
            val tipY = cy + (sin(angle) * r * 1.15f).toFloat()
            val perpAngle = angle + Math.PI / 2.0
            val bulge = r * 0.42f
            val midX = (cx + tipX) * 0.5f
            val midY = (cy + tipY) * 0.5f
            val c1x = midX + (cos(perpAngle) * bulge).toFloat()
            val c1y = midY + (sin(perpAngle) * bulge).toFloat()
            val c2x = midX - (cos(perpAngle) * bulge).toFloat()
            val c2y = midY - (sin(perpAngle) * bulge).toFloat()

            val path = Path().apply {
                moveTo(cx, cy)
                quadTo(c1x, c1y, tipX, tipY)
                quadTo(c2x, c2y, cx, cy)
                close()
            }
            petalPaint.shader = LinearGradient(cx, cy, tipX, tipY, cl.colorA, cl.colorB, Shader.TileMode.CLAMP)
            canvas.drawPath(path, petalPaint)

            veinPaint.color = 0x66FFFFFF
            canvas.drawLine(cx, cy, tipX, tipY, veinPaint)
        }
        // Bright glowing stamen center
        petalPaint.shader = RadialGradient(
            cx, cy, r * 0.26f,
            intArrayOf(0xFFFFF3B0.toInt(), 0x00FFF3B0),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 0.26f, petalPaint)
    }

    // Crisp flowing silk ribbons crossing card edges to showcase edge refraction clearly
    val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val ribbonColors = intArrayOf(0xAAFFFFFF.toInt(), 0xBBFFE66D.toInt(), 0xBB00F5D4.toInt(), 0xBBFF5D8F.toInt())
    for (k in 0 until 4) {
        val yBase = height * (0.16f + k * 0.22f)
        val path = Path().apply {
            moveTo(-width * 0.1f, yBase)
            cubicTo(
                width * 0.30f, yBase - height * 0.08f,
                width * 0.68f, yBase + height * 0.09f,
                width * 1.1f, yBase - height * 0.03f
            )
        }
        ribbonPaint.color = ribbonColors[k]
        ribbonPaint.strokeWidth = width * (0.012f + (k % 2) * 0.008f)
        canvas.drawPath(path, ribbonPaint)
    }

    return bmp
}

@Composable
private fun LiquidGlassDashboardShowcase(darkTheme: Boolean) {
    MeshExpressiveTheme(
        darkTheme = darkTheme,
        accentId = "MONOCHROME",
        translucentCards = true,
        cardAlpha = 0.35f,
        hasWallpaper = true
    ) {
        // Override container alphas to crystal-clear glass tint (without Theme.kt's 0.35f floor)
        val baseScheme = MaterialTheme.colorScheme
        val glassAlpha = if (darkTheme) 0.14f else 0.18f
        val glassScheme = baseScheme.copy(
            surfaceContainerLowest = baseScheme.surfaceContainerLowest.copy(alpha = glassAlpha),
            surfaceContainerLow = baseScheme.surfaceContainerLow.copy(alpha = glassAlpha),
            surfaceContainer = baseScheme.surfaceContainer.copy(alpha = glassAlpha),
            surfaceContainerHigh = baseScheme.surfaceContainerHigh.copy(alpha = glassAlpha),
            surfaceContainerHighest = baseScheme.surfaceContainerHighest.copy(alpha = glassAlpha),
            surfaceVariant = baseScheme.surfaceVariant.copy(alpha = glassAlpha)
        )
        MaterialTheme(colorScheme = glassScheme, typography = MaterialTheme.typography) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val screenWPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                val screenHPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)

                val (sharpBmp, blurredBmp) = remember(screenWPx, screenHPx, darkTheme) {
                    val bmpW = (screenWPx * 0.5f).roundToInt().coerceIn(360, 540)
                    val bmpH = (screenHPx * 0.5f).roundToInt().coerceIn(720, 1200)
                    val sharp = createLushWallpaperBitmap(bmpW, bmpH, darkTheme)
                    val blurred = sharp.copy(Bitmap.Config.ARGB_8888, true)
                    // Light crystal blur (radius 6) instead of heavy muddy frost
                    stackBlurInPlace(blurred, 6)
                    sharp to blurred
                }

                val wallpaperState = remember(sharpBmp, blurredBmp, screenWPx, screenHPx, darkTheme) {
                    BlurredWallpaperState(
                        bitmap = blurredBmp.asImageBitmap(),
                        androidBitmap = blurredBmp,
                        sharpAndroidBitmap = sharpBmp,
                        dimColor = if (darkTheme) {
                            Color.Black.copy(alpha = 0.16f)
                        } else {
                            Color.White.copy(alpha = 0.16f)
                        },
                        screenWidthPx = screenWPx,
                        screenHeightPx = screenHPx,
                        isDarkTheme = darkTheme,
                        liquidGlass = true
                    )
                }

            CompositionLocalProvider(
                LocalBlurredWallpaper provides wallpaperState,
                LocalContentColor provides MaterialTheme.colorScheme.onBackground
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = sharpBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(modifier = Modifier.fillMaxSize().padding(top = 54.dp)) {
                        DashboardContent(
                        profile = StudentProfile(
                            firstName = "Александр",
                            lastName = "Смирнов",
                            className = "10 «А»",
                            schoolName = "Школа № 1502"
                        ),
                        scheduleToday = listOf(
                            LessonScheduleItem(
                                id = "1",
                                lessonNumber = 1,
                                subject = "Алгебра и начала анализа",
                                room = "304",
                                startTime = "08:30",
                                endTime = "09:15",
                                marks = listOf(MarkItem(id = "m1", subject = "Алгебра", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-11"))
                            ),
                            LessonScheduleItem(
                                id = "2",
                                lessonNumber = 2,
                                subject = "Физика",
                                room = "218",
                                startTime = "09:25",
                                endTime = "10:10"
                            ),
                            LessonScheduleItem(
                                id = "3",
                                lessonNumber = 3,
                                subject = "Английский язык",
                                room = "412",
                                startTime = "10:30",
                                endTime = "11:15"
                            ),
                            LessonScheduleItem(
                                id = "4",
                                lessonNumber = 4,
                                subject = "Информатика",
                                room = "309",
                                startTime = "11:35",
                                endTime = "12:20"
                            )
                        ),
                        scheduleTomorrow = emptyList(),
                        homeworkList = listOf(
                            HomeworkItem(
                                id = "101",
                                subject = "Физика",
                                description = "Решить задачи № 412–415 по оптике и преломлению света",
                                targetDate = "Завтра",
                                dueDate = "Завтра",
                                isDone = false
                            ),
                            HomeworkItem(
                                id = "102",
                                subject = "Алгебра",
                                description = "Повторить тригонометрические тождества, § 14",
                                targetDate = "Завтра",
                                dueDate = "Завтра",
                                isDone = false
                            )
                        ),
                        meals = MealsBalance(clientBalanceRub = 640.50),
                        dashboardDay = DashboardDay.TODAY,
                        isCompactSchedule = false,
                        isRefreshing = false,
                        activeGpa = 4.86,
                        isLoggedIn = true,
                        dashboardBlocks = listOf(
                            DashboardBlockType.PROFILE_HEADER,
                            DashboardBlockType.GPA_CARD,
                            DashboardBlockType.MEALS_CARD,
                            DashboardBlockType.SCHEDULE,
                            DashboardBlockType.HOMEWORK
                        ),
                        recentMarks = listOf(
                            MarkItem(id = "1", subject = "Алгебра", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-11"),
                            MarkItem(id = "2", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-10"),
                            MarkItem(id = "3", subject = "История", value = 4, rawValue = "4", weight = 1.0, date = "2026-12-09")
                        ),
                        isEditMode = false,
                        isLayoutModified = false,
                        onRefresh = {},
                        onNavigate = {},
                        onSelectDashboardDay = {},
                        onOpenLessonDetails = {},
                        onOpenHomeworkDetails = {},
                            onToggleHomework = {},
                            vacationsCard = {}
                        )
                    }

                    // HIG Navigation Layer: floating top toolbar controls in Liquid Glass
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.25f),
                                    spotColor = Color.Black.copy(alpha = 0.25f)
                                )
                                .liveDockBackdropBlur(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Меню",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 8.dp)
                                .height(40.dp)
                                .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.20f), spotColor = Color.Black.copy(alpha = 0.20f))
                                .liveDockBackdropBlur(CircleShape)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Главная",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = CircleShape,
                                        ambientColor = Color.Black.copy(alpha = 0.25f),
                                        spotColor = Color.Black.copy(alpha = 0.25f)
                                    )
                                    .liveDockBackdropBlur(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Поиск",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = CircleShape,
                                        ambientColor = Color.Black.copy(alpha = 0.25f),
                                        spotColor = Color.Black.copy(alpha = 0.25f)
                                    )
                                    .liveDockBackdropBlur(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "События",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // HIG Navigation Layer: floating Liquid Glass Tab Bar capsule
                    ExpressiveCapsuleDock(
                        currentTab = MainTab.DASHBOARD,
                        tabs = listOf(
                            MainTab.DASHBOARD,
                            MainTab.SCHEDULE,
                            MainTab.MARKS,
                            MainTab.HOMEWORK
                        ),
                        onTabSelected = {},
                        dockOpacity = if (darkTheme) 0.12f else 0.16f,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    )
                }
            }
        }
        }
    }
}

@Preview(
    name = "Liquid Glass Dashboard Dark",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun LiquidGlassDashboardDarkPreview() {
    LiquidGlassDashboardShowcase(darkTheme = true)
}

@Preview(
    name = "Liquid Glass Settings Pills Dark",
    showBackground = true,
    widthDp = 412,
    heightDp = 120,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun LiquidGlassSettingsPillsDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME", translucentCards = true, hasWallpaper = true) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
            val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
            val (sharp, blurred) = remember(wPx, hPx) {
                val s = createLushWallpaperBitmap(360, 120, true)
                val b = s.copy(Bitmap.Config.ARGB_8888, true)
                stackBlurInPlace(b, 6)
                s to b
            }
            val wp = remember(sharp, blurred) {
                BlurredWallpaperState(
                    bitmap = blurred.asImageBitmap(),
                    androidBitmap = blurred,
                    sharpAndroidBitmap = sharp,
                    dimColor = Color.Black.copy(alpha = 0.16f),
                    screenWidthPx = wPx,
                    screenHeightPx = hPx,
                    isDarkTheme = true,
                    liquidGlass = true
                )
            }
            CompositionLocalProvider(LocalBlurredWallpaper provides wp) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(bitmap = sharp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    ru.mesh.expressive.ui.components.ExpressiveLiquidGlassPillSelector(
                        items = listOf("APPEARANCE" to "Вид и меню", "GENERAL" to "Общее", "AI" to "ИИ", "WIDGETS" to "Виджеты"),
                        selectedItem = "APPEARANCE" to "Вид и меню",
                        onItemSelected = {},
                        label = { it.second },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Preview(
    name = "Liquid Glass Dashboard Light",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
fun LiquidGlassDashboardLightPreview() {
    LiquidGlassDashboardShowcase(darkTheme = false)
}
