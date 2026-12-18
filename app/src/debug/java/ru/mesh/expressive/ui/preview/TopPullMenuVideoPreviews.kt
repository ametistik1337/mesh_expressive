package ru.mesh.expressive.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.DrawerMenuItem
import ru.mesh.expressive.ExpressiveFloatingDock
import ru.mesh.expressive.data.model.*
import ru.mesh.expressive.ui.components.*
import ru.mesh.expressive.ui.components.IconButton
import ru.mesh.expressive.ui.screens.DashboardContent
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.DashboardDay
import ru.mesh.expressive.ui.viewmodel.MainTab

private val sampleProfile = StudentProfile(
    firstName = "Александр",
    lastName = "Смирнов",
    className = "10 «А»",
    schoolName = "Школа № 1502",
    gpa = 4.86
)

private val sampleTodayLessons = listOf(
    LessonScheduleItem(
        id = "1",
        lessonNumber = 1,
        subject = "Алгебра и начала анализа",
        room = "304",
        startTime = "08:30",
        endTime = "09:15",
        teacherName = "Иванова Е. В.",
        mark = 5,
        rawMark = "5"
    ),
    LessonScheduleItem(
        id = "2",
        lessonNumber = 2,
        subject = "Информатика",
        room = "214",
        startTime = "09:30",
        endTime = "10:15",
        teacherName = "Петров С. А.",
        isOngoing = true,
        testMaterials = listOf(LessonMaterialItem("ЦДЗ: Логарифмы"))
    ),
    LessonScheduleItem(
        id = "3",
        lessonNumber = 3,
        subject = "Физика",
        room = "108",
        startTime = "10:30",
        endTime = "11:15",
        teacherName = "Сидорова М. Н."
    )
)

private val sampleHomework = listOf(
    HomeworkItem(
        id = "101",
        subject = "Алгебра",
        description = "Логарифмические уравнения № 12–18",
        targetDate = "Завтра",
        dueDate = "Завтра",
        isDone = false
    ),
    HomeworkItem(
        id = "102",
        subject = "Физика",
        description = "Закон сохранения импульса, § 24",
        targetDate = "Завтра",
        dueDate = "Завтра",
        isDone = false
    )
)

private val sampleNavSections = listOf(
    NavMenuSection(
        title = "ОБРАЗОВАНИЕ",
        entries = listOf(
            NavMenuEntry(MainTab.MEALS, "Питание «Москвёнок»", Icons.Rounded.Restaurant),
            NavMenuEntry(MainTab.MOSKVENOK, "Карта «Москвёнок»", Icons.Rounded.Badge),
            NavMenuEntry(MainTab.ATTENDANCE, "Посещаемость", Icons.Rounded.CheckCircle),
            NavMenuEntry(MainTab.CLASSMATES, "Мой класс", Icons.Rounded.Groups),
            NavMenuEntry(MainTab.CIRCLES, "Кружки и секции", Icons.Rounded.Explore),
            NavMenuEntry(MainTab.SOFT_SKILLS, "Учебные навыки", Icons.Rounded.Psychology)
        )
    ),
    NavMenuSection(
        title = "ДОСТИЖЕНИЯ",
        entries = listOf(
            NavMenuEntry(MainTab.PORTFOLIO, "Портфолио и Экзамены", Icons.Rounded.MilitaryTech),
            NavMenuEntry(MainTab.GIFTS, "Подарки и Звёзды", Icons.Rounded.CardGiftcard),
            NavMenuEntry(MainTab.RATING, "Рейтинг", Icons.Rounded.EmojiEvents)
        )
    ),
    NavMenuSection(
        title = "СИСТЕМА",
        entries = listOf(
            NavMenuEntry(MainTab.SETTINGS, "Настройки", Icons.Rounded.Settings),
            NavMenuEntry(MainTab.AUTH, "Сменить аккаунт", Icons.Rounded.AccountCircle)
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoDashboardScaffoldShell(
    translucentCards: Boolean = false,
    cardAlpha: Float = 1f,
    hasWallpaper: Boolean = false
) {
    MeshExpressiveTheme(
        darkTheme = true,
        dynamicColor = false,
        translucentCards = translucentCards,
        cardAlpha = cardAlpha,
        hasWallpaper = hasWallpaper
    ) {
        Scaffold(
            topBar = {
                Surface(
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = "Дневник МЭШ",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Меню")
                            }
                        },
                        actions = {
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "Лента")
                            }
                            IconButton(onClick = {}) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "АС",
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                }
            },
            containerColor = if (hasWallpaper) Color.Transparent else MaterialTheme.colorScheme.surface
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
            ) {
                DashboardContent(
                    profile = sampleProfile,
                    scheduleToday = sampleTodayLessons,
                    scheduleTomorrow = emptyList(),
                    homeworkList = sampleHomework,
                    meals = MealsBalance(clientBalanceRub = 480.50),
                    dashboardDay = DashboardDay.TODAY,
                    isCompactSchedule = false,
                    isRefreshing = false,
                    activeGpa = 4.86,
                    dashboardGpaScope = "YEAR",
                    studyPeriodMode = "QUARTERS",
                    isLoggedIn = true,
                    dashboardBlocks = listOf(
                        DashboardBlockType.PROFILE_HEADER,
                        DashboardBlockType.GPA_CARD,
                        DashboardBlockType.MEALS_CARD,
                        DashboardBlockType.SCHEDULE,
                        DashboardBlockType.HOMEWORK
                    ),
                    onRefresh = {},
                    onNavigate = {},
                    onSelectDashboardDay = {},
                    onOpenLessonDetails = {},
                    onOpenHomeworkDetails = {},
                    onToggleHomework = {},
                    vacationsCard = {}
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video01_MainDashboardOpaquePreview() {
    VideoDashboardScaffoldShell(translucentCards = false, cardAlpha = 1f, hasWallpaper = false)
}

@Preview(showBackground = false, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video01b_MainDashboardTranslucentLayerPreview() {
    VideoDashboardScaffoldShell(translucentCards = true, cardAlpha = 0.62f, hasWallpaper = true)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video01c_WallpaperBackgroundPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF141022), Color(0xFF20183B), Color(0xFF121829))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF9E7BFF).copy(alpha = 0.72f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.25f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.18f, size.height * 0.25f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE68BB8).copy(alpha = 0.68f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.42f),
                radius = size.width * 0.62f
            ),
            radius = size.width * 0.62f,
            center = Offset(size.width * 0.85f, size.height * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF6BB4FF).copy(alpha = 0.60f), Color.Transparent),
                center = Offset(size.width * 0.35f, size.height * 0.78f),
                radius = size.width * 0.70f
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * 0.35f, size.height * 0.78f)
        )
        drawCircle(
            color = Color(0xFFFFD8EB).copy(alpha = 0.22f),
            radius = size.width * 0.19f,
            center = Offset(size.width * 0.74f, size.height * 0.32f)
        )
        drawCircle(
            color = Color(0xFFD0BCFF).copy(alpha = 0.25f),
            radius = size.width * 0.16f,
            center = Offset(size.width * 0.25f, size.height * 0.56f)
        )
    }
}

@Preview(showBackground = false, widthDp = 412, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video02_TopPullMenuPanelPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        val panelShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape),
            shape = panelShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            shadowElevation = 14.dp,
            tonalElevation = 2.dp
        ) {
            TopPullMenuPanelBody(
                profile = sampleProfile,
                activeGpa = 4.86,
                currentTab = MainTab.DASHBOARD,
                sections = sampleNavSections,
                onSelectEntry = {},
                onProfileClick = {},
                onOpenMenuConfig = {},
                onCloseClick = {}
            )
        }
    }
}

@Preview(showBackground = false, widthDp = 264, heightDp = 290, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video03a_ContextMenuNewPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        MenuButtonContextMenuBody(
            onOpenDashboardSections = {},
            onOpenDockSettings = {},
            onOpenDrawerSettings = {},
            menuStyle = "NEW",
            onSelectMenuStyle = {}
        )
    }
}

@Preview(showBackground = false, widthDp = 264, heightDp = 290, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video03b_ContextMenuOldPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        MenuButtonContextMenuBody(
            onOpenDashboardSections = {},
            onOpenDockSettings = {},
            onOpenDrawerSettings = {},
            menuStyle = "OLD",
            onSelectMenuStyle = {}
        )
    }
}

@Preview(showBackground = false, widthDp = 320, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video04_OldDrawerSheetPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        ModalDrawerSheet(
            modifier = Modifier
                .width(320.dp)
                .fillMaxHeight(),
            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                            Text(
                                text = "АС",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Александр Смирнов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("10 «А» • МЭШ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = PillShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = "4.86",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                sampleNavSections.forEach { sec ->
                    if (!sec.title.isNullOrBlank()) {
                        Text(
                            text = sec.title!!,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                        )
                    }
                    sec.entries.forEach { entry ->
                        DrawerMenuItem(
                            icon = entry.icon,
                            label = entry.label,
                            isSelected = false,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = false, widthDp = 192, heightDp = 120, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video05_GpaCardSinglePreview() {
    MeshExpressiveTheme(
        darkTheme = true,
        dynamicColor = false,
        translucentCards = true,
        cardAlpha = 0.72f,
        hasWallpaper = true
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ср. балл",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = ScoreGreenDark,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "4.86",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = ScoreGreenDark
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "За год",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = false, widthDp = 412, heightDp = 390, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video06_GpaPeriodBottomSheetPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        val options = listOf(
            Triple("YEAR", "Год", "Средний балл за весь учебный год"),
            Triple("MONTH", "Месяц", "Средний балл за последние 30 дней"),
            Triple("QUARTERS", "Четверть", "Текущая четверть"),
            Triple("TRIMESTERS", "Триместр", "Текущий триместр")
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveBottomSheetShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                }
                Text(
                    text = "Период среднего балла",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                )
                options.forEachIndexed { idx, (key, title, subtitle) ->
                    val isSelected = key == "YEAR"
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = expressiveSheetSegmentShape(idx, options.size),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingAppearanceWindowContent(
    translucentCards: Boolean,
    cardOpacity: Float,
    dockOpacity: Float,
    blur: Float
) {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "Стекло и блюр",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Тумблер полупрозрачности
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Полупрозрачные карточки",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveSwitch(
                        checked = translucentCards,
                        onCheckedChange = {}
                    )
                }

                // Слайдер Прозрачность всего
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Прозрачность всего", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${(cardOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    M3ExpressiveSlider(
                        value = cardOpacity,
                        valueRange = 0.35f..1f,
                        onValueChange = {}
                    )
                }

                // Слайдер Прозрачность дока
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Прозрачность дока", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${(dockOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    M3ExpressiveSlider(
                        value = dockOpacity,
                        valueRange = 0.35f..1f,
                        onValueChange = {}
                    )
                }

                // Слайдер Блюр под карточками
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Блюр под карточками", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${blur.toInt()} dp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    M3ExpressiveSlider(
                        value = blur,
                        valueRange = 0f..25f,
                        onValueChange = {}
                    )
                }
            }
        }
    }
}

@Preview(showBackground = false, widthDp = 312, heightDp = 370, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video07a_FloatingAppearanceOffPreview() {
    FloatingAppearanceWindowContent(
        translucentCards = false,
        cardOpacity = 1f,
        dockOpacity = 1f,
        blur = 0f
    )
}

@Preview(showBackground = false, widthDp = 312, heightDp = 370, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video07b_FloatingAppearanceMidPreview() {
    FloatingAppearanceWindowContent(
        translucentCards = true,
        cardOpacity = 0.65f,
        dockOpacity = 0.72f,
        blur = 12.5f
    )
}

@Preview(showBackground = false, widthDp = 412, heightDp = 92, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video08_DockSegmentedPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        ExpressiveFloatingDock(
            currentTab = MainTab.DASHBOARD,
            onTabSelected = {},
            dockOpacity = 1f
        )
    }
}

@Preview(showBackground = false, widthDp = 412, heightDp = 92, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Video09_DockCapsulePreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false) {
        ExpressiveCapsuleDock(
            currentTab = MainTab.DASHBOARD,
            tabs = listOf(MainTab.DASHBOARD, MainTab.SCHEDULE, MainTab.HOMEWORK, MainTab.MARKS),
            onTabSelected = {},
            rightAction = "DRAWER",
            dockOpacity = 1f
        )
    }
}
