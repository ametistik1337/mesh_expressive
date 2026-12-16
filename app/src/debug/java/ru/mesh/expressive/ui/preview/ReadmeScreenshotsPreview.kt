package ru.mesh.expressive.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.AcademicClassRankItem
import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.model.DashboardBlockType
import ru.mesh.expressive.data.model.HomeworkAttachmentItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonMaterialItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.MealsBalance
import ru.mesh.expressive.data.model.RatingInfo
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.data.model.StudyPeriodOption
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.data.model.TournamentUiItem
import ru.mesh.expressive.ExpressiveFloatingDock
import ru.mesh.expressive.ui.components.ExpressiveCapsuleDock
import ru.mesh.expressive.ui.components.M3ConnectedButtonGroup
import ru.mesh.expressive.ui.components.NavMenuEntry
import ru.mesh.expressive.ui.components.NavMenuSection
import ru.mesh.expressive.ui.components.TopPullMenuPanelBody
import ru.mesh.expressive.ui.screens.DashboardContent
import ru.mesh.expressive.ui.screens.DetailedLessonCard
import ru.mesh.expressive.ui.screens.FixableMarksGroupCard
import ru.mesh.expressive.ui.screens.HomeworkContent
import ru.mesh.expressive.ui.screens.RatingScreenContent
import ru.mesh.expressive.ui.screens.StudyPeriodSelectorRow
import ru.mesh.expressive.ui.screens.SubjectMarksCard
import ru.mesh.expressive.ui.screens.TournamentsListContent
import ru.mesh.expressive.ui.theme.ExpressiveHeroShape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.viewmodel.DashboardDay
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.RatingPeriodMode

private val readmeProfile = StudentProfile(
    firstName = "Александр",
    lastName = "Смирнов",
    className = "10 «А»",
    schoolName = "Школа № 1502",
    gpa = 4.86,
    contingentGuid = "4"
)

private val readmeDockTabs = listOf(
    MainTab.DASHBOARD,
    MainTab.SCHEDULE,
    MainTab.HOMEWORK,
    MainTab.MARKS
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadmeScreenShell(
    title: String,
    currentTab: MainTab,
    showDock: Boolean = true,
    useConnectedDock: Boolean = false,
    content: @Composable () -> Unit
) {
    MeshExpressiveTheme(
        darkTheme = true,
        dynamicColor = false,
        accentId = "MONET"
    ) {
        Scaffold(
            topBar = {
                Surface(
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CenterAlignedTopAppBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        title = {
                            Text(
                                text = title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Меню")
                            }
                        },
                        actions = {
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                            }
                            IconButton(onClick = {}) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "События")
                            }
                            IconButton(onClick = {}) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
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
            containerColor = MaterialTheme.colorScheme.surface
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                content()
                if (showDock) {
                    if (useConnectedDock) {
                        ExpressiveFloatingDock(
                            currentTab = currentTab,
                            tabs = readmeDockTabs,
                            onTabSelected = {},
                            dockOpacity = 1f,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    } else {
                        ExpressiveCapsuleDock(
                            currentTab = currentTab,
                            tabs = readmeDockTabs,
                            onTabSelected = {},
                            rightAction = "SETTINGS",
                            dockOpacity = 1f,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

private val readmeTodayLessons = listOf(
    LessonScheduleItem(
        id = "1",
        lessonNumber = 1,
        subject = "Алгебра и начала анализа",
        room = "304",
        startTime = "08:30",
        endTime = "09:15",
        teacherName = "Иванова Е. В.",
        topic = "Логарифмические уравнения и неравенства",
        homework = "№ 14.1–14.8, тест ЦДЗ",
        mark = 5,
        rawMark = "5",
        marks = listOf(MarkItem(id = "m1", subject = "Алгебра", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-16")),
        testMaterials = listOf(LessonMaterialItem("ЦДЗ: Логарифмы"))
    ),
    LessonScheduleItem(
        id = "2",
        lessonNumber = 2,
        subject = "Информатика и ИКТ",
        room = "214",
        startTime = "09:30",
        endTime = "10:15",
        teacherName = "Петров С. А.",
        topic = "Динамическое программирование и графы",
        isOngoing = true,
        lessonType = "ELECTRONIC"
    ),
    LessonScheduleItem(
        id = "3",
        lessonNumber = 3,
        subject = "Физика",
        room = "108",
        startTime = "10:30",
        endTime = "11:15",
        teacherName = "Сидорова М. Н.",
        topic = "Закон сохранения импульса",
        homework = "§ 24, задачи 12–16",
        mark = 5,
        rawMark = "5",
        marks = listOf(MarkItem(id = "m2", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-16"))
    ),
    LessonScheduleItem(
        id = "4",
        lessonNumber = 4,
        subject = "Английский язык",
        room = "412",
        startTime = "11:35",
        endTime = "12:20",
        teacherName = "Волкова А. Д.",
        topic = "Academic Writing & Essays",
        isReplaced = true
    )
)

private val readmeHomeworkList = listOf(
    HomeworkItem(
        id = "h1",
        subject = "Алгебра и начала анализа",
        description = "Пройти цифровой тест ЦДЗ: Логарифмические уравнения и решить № 14.1–14.8 в тетради",
        targetDate = "Завтра",
        dueDate = "Завтра",
        rawDueDate = "2026-12-17",
        isDone = false,
        hasDigitalTest = true
    ),
    HomeworkItem(
        id = "h2",
        subject = "Физика",
        description = "Подготовиться к лабораторной работе № 3 и повторить формулы импульса",
        targetDate = "Завтра",
        dueDate = "Завтра",
        rawDueDate = "2026-12-17",
        isDone = false,
        attachments = listOf(HomeworkAttachmentItem(name = "lab_3.pdf", url = "https://example.com"))
    ),
    HomeworkItem(
        id = "h3",
        subject = "Информатика и ИКТ",
        description = "Реализовать алгоритм Дейкстры для взвешенного графа на Kotlin/Python",
        targetDate = "Завтра",
        dueDate = "Завтра",
        rawDueDate = "2026-12-17",
        isDone = false,
        hasDigitalTest = true
    ),
    HomeworkItem(
        id = "h4",
        subject = "История России",
        description = "Конспект § 18, таблица основных реформ",
        targetDate = "Завтра",
        dueDate = "Завтра",
        rawDueDate = "2026-12-17",
        isDone = true
    )
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme01_DashboardPreview() {
    ReadmeScreenShell(title = "Дневник МЭШ", currentTab = MainTab.DASHBOARD) {
        DashboardContent(
            profile = readmeProfile,
            scheduleToday = readmeTodayLessons,
            scheduleTomorrow = emptyList(),
            homeworkList = readmeHomeworkList,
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
                MarkItem(id = "1", subject = "Алгебра", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-16"),
                MarkItem(id = "2", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-15")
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

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme02_SchedulePreview() {
    val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт")
    ReadmeScreenShell(title = "Расписание", currentTab = MainTab.SCHEDULE, useConnectedDock = true) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 110.dp)
        ) {
            item {
                M3ConnectedButtonGroup(
                    items = days,
                    selectedItem = "Ср",
                    onItemSelected = {},
                    label = { it },
                    showCheckmark = true,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(readmeTodayLessons, key = { it.id }) { lesson ->
                DetailedLessonCard(lesson = lesson, isCompact = false)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme03_HomeworkPreview() {
    ReadmeScreenShell(title = "Задания", currentTab = MainTab.HOMEWORK) {
        HomeworkContent(
            homeworkList = readmeHomeworkList,
            isRefreshing = false,
            hideCompletedHomework = false,
            onRefresh = {},
            onToggleHomework = {},
            onOpenHomeworkDetails = {},
            initialFilter = "Все"
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme04_MarksPreview() {
    val periods = listOf(
        StudyPeriodOption(id = "1", title = "1 четв.", shortTitle = "1", isCurrent = false),
        StudyPeriodOption(id = "2", title = "2 четв.", shortTitle = "2", isCurrent = true),
        StudyPeriodOption(id = "3", title = "3 четв.", shortTitle = "3", isCurrent = false),
        StudyPeriodOption(id = "all", title = "Весь год", shortTitle = "Все", isCurrent = false)
    )
    val subjects = listOf(
        SubjectSummary(
            subjectId = 1L,
            subject = "Алгебра и начала анализа",
            averageMark = 4.80,
            teacher = "Иванова Е. В.",
            marks = listOf(
                MarkItem(id = "m1", subject = "Алгебра", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-16"),
                MarkItem(id = "m2", subject = "Алгебра", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-12"),
                MarkItem(id = "m3", subject = "Алгебра", value = 4, rawValue = "4", weight = 1.0, date = "2026-12-08")
            )
        ),
        SubjectSummary(
            subjectId = 2L,
            subject = "Информатика и ИКТ",
            averageMark = 5.00,
            teacher = "Петров С. А.",
            marks = listOf(
                MarkItem(id = "m4", subject = "Информатика", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-14"),
                MarkItem(id = "m5", subject = "Информатика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-05")
            )
        ),
        SubjectSummary(
            subjectId = 3L,
            subject = "Физика",
            averageMark = 4.67,
            teacher = "Сидорова М. Н.",
            marks = listOf(
                MarkItem(id = "m6", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-16"),
                MarkItem(id = "m7", subject = "Физика", value = 4, rawValue = "4", weight = 1.0, date = "2026-12-10"),
                MarkItem(id = "m8", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-12-03")
            )
        )
    )
    ReadmeScreenShell(title = "Оценки", currentTab = MainTab.MARKS, useConnectedDock = true) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 110.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveHeroShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Локальный расчёт (2 четв.): 4.86",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Средний балл: 4.86",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2 четв. (05.11 — 28.12)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "5 от 4.50",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Авто",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                StudyPeriodSelectorRow(
                    periods = periods,
                    selectedPeriod = periods[1],
                    onPeriodSelected = {}
                )
            }
            item {
                M3ConnectedButtonGroup(
                    items = listOf("Предметы", "По датам"),
                    selectedItem = "Предметы",
                    onItemSelected = {},
                    label = { it },
                    showCheckmark = true,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                FixableMarksGroupCard(
                    fixableMarks = listOf(
                        MarkItem(
                            id = "fix1",
                            subject = "Химия",
                            value = 2,
                            rawValue = "2.",
                            isPoint = true,
                            pointDate = "2026-12-20",
                            date = "2026-12-10",
                            controlFormName = "Лабораторная работа"
                        )
                    )
                )
            }
            items(subjects, key = { it.subject }) { subj ->
                SubjectMarksCard(
                    subjectSummary = subj,
                    showWeightedGpa = true,
                    onOpenCalculator = {}
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme05_ServicesMenuPreview() {
    val sections = listOf(
        NavMenuSection(
            title = "ОБРАЗОВАНИЕ",
            entries = listOf(
                NavMenuEntry(MainTab.MEALS, "Питание «Москвёнок»", Icons.Rounded.Restaurant),
                NavMenuEntry(MainTab.MOSKVENOK, "Карта «Москвёнок»", Icons.Rounded.Badge),
                NavMenuEntry(MainTab.ATTENDANCE, "Посещаемость и ЕМИАС", Icons.Rounded.CheckCircle),
                NavMenuEntry(MainTab.CLASSMATES, "Мой класс", Icons.Rounded.Groups),
                NavMenuEntry(MainTab.CIRCLES, "Кружки и секции", Icons.Rounded.Explore),
                NavMenuEntry(MainTab.WORKBOOK, "Электронная тетрадь", Icons.Rounded.AutoStories)
            )
        ),
        NavMenuSection(
            title = "ДОСТИЖЕНИЯ",
            entries = listOf(
                NavMenuEntry(MainTab.PORTFOLIO, "Портфолио и Экзамены", Icons.Rounded.MilitaryTech),
                NavMenuEntry(MainTab.GIFTS, "Подарки и Звёзды", Icons.Rounded.CardGiftcard),
                NavMenuEntry(MainTab.TOURNAMENTS, "Турниры на звёзды", Icons.Rounded.EmojiEvents),
                NavMenuEntry(MainTab.RATING, "Рейтинг успеваемости", Icons.Rounded.EmojiEvents)
            )
        ),
        NavMenuSection(
            title = "СИСТЕМА",
            entries = listOf(
                NavMenuEntry(MainTab.SETTINGS, "Настройки", Icons.Rounded.Settings)
            )
        )
    )
    ReadmeScreenShell(title = "Дневник МЭШ", currentTab = MainTab.DASHBOARD, showDock = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            DashboardContent(
                profile = readmeProfile,
                scheduleToday = readmeTodayLessons,
                scheduleTomorrow = emptyList(),
                homeworkList = readmeHomeworkList,
                meals = MealsBalance(clientBalanceRub = 640.50),
                dashboardDay = DashboardDay.TODAY,
                isCompactSchedule = false,
                isRefreshing = false,
                activeGpa = 4.86,
                isLoggedIn = true,
                onRefresh = {},
                onNavigate = {},
                onSelectDashboardDay = {},
                onOpenLessonDetails = {},
                onOpenHomeworkDetails = {},
                onToggleHomework = {},
                vacationsCard = {}
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
            )
            val panelShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            Surface(
                shape = panelShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
            ) {
                TopPullMenuPanelBody(
                    profile = readmeProfile,
                    activeGpa = 4.86,
                    currentTab = MainTab.DASHBOARD,
                    sections = sections,
                    onSelectEntry = {},
                    onProfileClick = {},
                    onOpenMenuConfig = {},
                    onCloseClick = {}
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme06_RatingPreview() {
    val ranks = listOf(
        AcademicClassRankItem(rankPlace = 1, averageMark = 4.94, rankStatus = "stable", isCurrentUser = false, personId = "1", displayName = "Мария Петрова"),
        AcademicClassRankItem(rankPlace = 2, averageMark = 4.89, rankStatus = "up", isCurrentUser = false, personId = "2", displayName = "Дмитрий Волков"),
        AcademicClassRankItem(rankPlace = 3, averageMark = 4.86, rankStatus = "up", isCurrentUser = true, personId = "4", displayName = "Александр Смирнов (Вы)"),
        AcademicClassRankItem(rankPlace = 4, averageMark = 4.58, rankStatus = "down", isCurrentUser = false, personId = "5", displayName = "Алина Морозова"),
        AcademicClassRankItem(rankPlace = 5, averageMark = 4.32, rankStatus = "stable", isCurrentUser = false, personId = "7", displayName = "Егор Соколов")
    )
    ReadmeScreenShell(title = "Рейтинг", currentTab = MainTab.RATING, useConnectedDock = true) {
        RatingScreenContent(
            rating = RatingInfo(classRank = 3, totalInClass = 28, score = 94, rankChange = 1),
            academicRanks = ranks,
            semesterAcademicRanks = emptyList(),
            classmates = emptyList(),
            profile = readmeProfile,
            isRefreshing = false,
            subjectSummaries = listOf(
                SubjectSummary(subjectId = 1L, subject = "Алгебра"),
                SubjectSummary(subjectId = 2L, subject = "Физика"),
                SubjectSummary(subjectId = 3L, subject = "Информатика")
            ),
            selectedRatingSubjectId = null,
            subjectAcademicRanks = emptyList(),
            isSubjectRankLoading = false,
            ratingPeriodMode = RatingPeriodMode.YEAR,
            onRefresh = {},
            onSelectPeriodMode = {},
            onSelectSubject = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme07_TournamentsPreview() {
    val tournaments = listOf(
        TournamentUiItem(
            id = "1",
            name = "Зимний математический марафон",
            description = "Задания повышенной сложности по алгебре и олимпиадной математике.",
            imageUrl = null,
            statusLabel = "Идёт сейчас",
            executionStatus = "IN_PROGRESS",
            executionResult = "NONE",
            datesText = "10 — 25 декабря",
            subjectsText = "Алгебра, Геометрия",
            tasksQuantityText = "7 заданий",
            pointsForFirstPlace = 250,
            pointsForSecondPlace = 180,
            pointsForThirdPlace = 120,
            receivedPoints = 0,
            score = 340,
            place = 2,
            isPrizePlace = true,
            hasStarted = true,
            hasEndedByDate = false,
            hasEndedByStatus = false,
            hasSignedUp = true,
            hasSuccessByResult = false,
            canClaimCoins = false,
            buttonText = "Перейти к заданиям",
            rewardBannerTitle = "Призовой фонд турнира",
            rewardBannerText = "до 250 звёзд",
            ratingTitle = "Топ-10 участников",
            ratingDescription = "Вы на 2 месте в параллели",
            tasks = emptyList()
        ),
        TournamentUiItem(
            id = "2",
            name = "Алгоритмы и логика 2026",
            description = "Задачи на графы, динамическое программирование и структуры данных.",
            imageUrl = null,
            statusLabel = "Открыт",
            executionStatus = "READY",
            executionResult = "NONE",
            datesText = "12 — 30 декабря",
            subjectsText = "Информатика и ИКТ",
            tasksQuantityText = "5 заданий",
            pointsForFirstPlace = 200,
            pointsForSecondPlace = 150,
            pointsForThirdPlace = 100,
            receivedPoints = 0,
            score = 120,
            place = 5,
            isPrizePlace = false,
            hasStarted = true,
            hasEndedByDate = false,
            hasEndedByStatus = false,
            hasSignedUp = true,
            hasSuccessByResult = false,
            canClaimCoins = false,
            buttonText = "Продолжить",
            rewardBannerTitle = "Лидеры рейтинга получат",
            rewardBannerText = "от 100 звёзд",
            ratingTitle = "",
            ratingDescription = "",
            tasks = emptyList()
        )
    )
    ReadmeScreenShell(title = "Турниры на звёзды", currentTab = MainTab.TOURNAMENTS, useConnectedDock = true) {
        TournamentsListContent(
            tournaments = tournaments,
            starsBalance = 420,
            infiniteStars = false,
            isLoading = false,
            errorMessage = null,
            onRefresh = {},
            onSelectTournament = {}
        )
    }
}
