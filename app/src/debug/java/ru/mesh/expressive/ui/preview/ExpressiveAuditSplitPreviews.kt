package ru.mesh.expressive.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.HomeworkAttachmentItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.MealsBalance
import ru.mesh.expressive.data.model.RewardItem
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.data.model.StudyPeriodOption
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.ui.components.ExpressiveChipSegmentedToggle
import ru.mesh.expressive.ui.components.ExpressiveMarkPlaque
import ru.mesh.expressive.ui.components.ExpressiveSwitch
import ru.mesh.expressive.ui.components.M3ConnectedButtonGroup
import ru.mesh.expressive.ui.components.M3WavyProgressIndicator
import ru.mesh.expressive.ui.screens.DashboardContent
import ru.mesh.expressive.ui.viewmodel.DashboardDay
import ru.mesh.expressive.ui.screens.FixableMarksGroupCard
import ru.mesh.expressive.ui.screens.HomeworkContent
import ru.mesh.expressive.ui.screens.ShowcaseGiftCard
import ru.mesh.expressive.ui.screens.SubjectMarksCard
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.ExpressiveHeroShape
import ru.mesh.expressive.ui.theme.M3Cookie7Shape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.MoskvionokBlue
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.ScoreGreen
import ru.mesh.expressive.ui.theme.ScoreGreenContainerDark
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreOrange
import ru.mesh.expressive.ui.theme.ScoreOrangeContainer
import ru.mesh.expressive.ui.theme.ScoreOrangeContainerDark
import ru.mesh.expressive.ui.theme.ScoreOrangeDark
import ru.mesh.expressive.ui.theme.StarGold

@Composable
private fun PhoneSplitFrame(
    darkTheme: Boolean,
    screenName: String,
    beforeContent: @Composable () -> Unit,
    afterContent: @Composable () -> Unit
) {
    MeshExpressiveTheme(darkTheme = darkTheme, accentId = "MONOCHROME") {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "БЫЛО · $screenName",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        beforeContent()
                    }
                }

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "СТАЛО (M3 Expressive) · $screenName",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        afterContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedGroupMorphed(
    items: List<String>,
    selected: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item == selected
            val shape = when {
                isSelected -> RoundedCornerShape(CornerSize(50))
                index == 0 -> RoundedCornerShape(
                    topStart = CornerSize(50),
                    bottomStart = CornerSize(50),
                    topEnd = CornerSize(8.dp),
                    bottomEnd = CornerSize(8.dp)
                )
                index == items.lastIndex -> RoundedCornerShape(
                    topStart = CornerSize(8.dp),
                    bottomStart = CornerSize(8.dp),
                    topEnd = CornerSize(50),
                    bottomEnd = CornerSize(50)
                )
                else -> RoundedCornerShape(8.dp)
            }
            Surface(
                shape = shape,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = item,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun sampleProfile() = StudentProfile(
    firstName = "Александр",
    lastName = "Смирнов",
    className = "10 «А»",
    schoolName = "Школа № 1502",
    gpa = 4.82
)

private fun sampleLessons() = listOf(
    LessonScheduleItem(
        id = "1",
        subject = "Алгебра и начала анализа",
        room = "304",
        startTime = "08:30",
        endTime = "09:15",
        teacherName = "Иванова Е. В.",
        isOngoing = false,
        mark = 3,
        rawMark = "3"
    ),
    LessonScheduleItem(
        id = "2",
        subject = "Информатика",
        room = "214",
        startTime = "09:30",
        endTime = "10:15",
        teacherName = "Петров С. А.",
        isOngoing = true
    ),
    LessonScheduleItem(
        id = "3",
        subject = "Физика",
        room = "108",
        startTime = "10:30",
        endTime = "11:15",
        teacherName = "Сидорова М. Н.",
        isOngoing = false
    )
)

private fun sampleHomework() = listOf(
    HomeworkItem(
        id = "101",
        subject = "Алгебра и начала анализа",
        description = "Параграф 14, № 14.1 – 14.8 решить в тетради",
        targetDate = "Завтра",
        dueDate = "Завтра",
        isDone = false,
        hasDigitalTest = true
    ),
    HomeworkItem(
        id = "102",
        subject = "Физика",
        description = "Подготовиться к лабораторной работе №3 и повторить формулы",
        targetDate = "Завтра",
        dueDate = "Завтра",
        isDone = false,
        attachments = listOf(HomeworkAttachmentItem(name = "lab_3.pdf", url = "https://example.com"))
    ),
    HomeworkItem(
        id = "103",
        subject = "Литература",
        description = "Прочитать главы 4–6 романа «Преступление и наказание»",
        targetDate = "Завтра",
        dueDate = "Завтра",
        isDone = true
    )
)

private fun sampleSubjects() = listOf(
    SubjectSummary(
        subject = "Алгебра и начала анализа",
        averageMark = 4.35,
        teacher = "Иванова Е. В.",
        marks = listOf(
            MarkItem(id = "m1", subject = "Алгебра", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-24"),
            MarkItem(id = "m2", subject = "Алгебра", value = 4, rawValue = "4", weight = 2.0, date = "2026-11-21"),
            MarkItem(id = "m3", subject = "Алгебра", value = 3, rawValue = "3", weight = 1.0, date = "2026-11-18")
        )
    ),
    SubjectSummary(
        subject = "Информатика и ИКТ",
        averageMark = 5.00,
        teacher = "Петров С. А.",
        marks = listOf(
            MarkItem(id = "m5", subject = "Информатика", value = 5, rawValue = "5", weight = 2.0, date = "2026-11-25"),
            MarkItem(id = "m6", subject = "Информатика", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-19")
        )
    ),
    SubjectSummary(
        subject = "Физика",
        averageMark = 4.67,
        teacher = "Сидорова М. Н.",
        marks = listOf(
            MarkItem(id = "m7", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-22"),
            MarkItem(id = "m8", subject = "Физика", value = 4, rawValue = "4", weight = 1.0, date = "2026-11-16"),
            MarkItem(id = "m9", subject = "Физика", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-10")
        )
    )
)

// =========================================================================
// 1. ГЛАВНАЯ (DashboardScreen)
// =========================================================================
@Preview(
    name = "Сплит 1 · Главная (Dark)",
    showBackground = true,
    widthDp = 860,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun SplitScreen_DashboardPreview() {
    val profile = sampleProfile()
    val lessons = sampleLessons()
    val hw = sampleHomework()

    PhoneSplitFrame(
        darkTheme = true,
        screenName = "Главная",
        beforeContent = {
            DashboardContent(
                profile = profile,
                scheduleToday = lessons,
                scheduleTomorrow = emptyList(),
                homeworkList = hw,
                meals = MealsBalance(clientBalanceRub = 450.50),
                dashboardDay = DashboardDay.TODAY,
                isCompactSchedule = false,
                isRefreshing = false,
                activeGpa = 4.82,
                isLoggedIn = true,
                onRefresh = {},
                onNavigate = {},
                onSelectDashboardDay = {},
                onOpenLessonDetails = {},
                onOpenHomeworkDetails = {},
                onToggleHomework = {},
                vacationsCard = {}
            )
        },
        afterContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                // Hero 28dp симметричный
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = M3Cookie7Shape(7),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("АС", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Привет, Александр", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("10 «А» · Школа № 1502", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Метрики GPA + Москвёнок (адаптивные 28dp + ScoreGreenDark)
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Средний балл", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text("4.82", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ScoreGreenDark)
                            }
                        }
                        Card(
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Москвёнок", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text("450.50 ₽", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // Заголовок расписания + M3ConnectedButtonGroup
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Расписание", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Box(modifier = Modifier.width(190.dp)) {
                            ConnectedGroupMorphed(items = listOf("Сегодня", "Завтра"), selected = "Сегодня")
                        }
                    }
                }

                // Карточки уроков: симметрия 28dp, M3WavyProgressIndicator, концентричность 12dp, адаптивный ScoreOrangeDark
                items(lessons) { lesson ->
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (lesson.isOngoing) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lesson.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${lesson.startTime}–${lesson.endTime} · Каб. ${lesson.room}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (lesson.mark != null) {
                                    Surface(shape = PillShape, color = ScoreOrangeContainerDark) {
                                        Text(
                                            lesson.rawMark ?: lesson.mark.toString(),
                                            color = ScoreOrangeDark,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            if (lesson.isOngoing) {
                                M3WavyProgressIndicator(
                                    progress = 0.62f,
                                    isAnimated = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Секция ДЗ с концентричными углами 28dp -> 12dp
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Домашка на завтра", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            hw.take(2).forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(item.subject, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(item.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

// =========================================================================
// 2. ОЦЕНКИ (MarksScreen)
// =========================================================================
@Preview(
    name = "Сплит 2 · Оценки (Dark)",
    showBackground = true,
    widthDp = 860,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun SplitScreen_MarksPreview() {
    val subjects = sampleSubjects()
    val fixable = listOf(
        MarkItem(id = "f1", subject = "Алгебра", value = 3, rawValue = "3", date = "2026-11-18", isPoint = false),
        MarkItem(id = "f2", subject = "История", value = 2, rawValue = "2", date = "2026-11-20", isPoint = true)
    )
    val period = StudyPeriodOption(id = "2", title = "2 четв.", shortTitle = "2", isCurrent = true)

    PhoneSplitFrame(
        darkTheme = true,
        screenName = "Оценки",
        beforeContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Text("Оценки", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    Card(
                        shape = ExpressiveHeroShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Средний балл (МЭШ · 2 четв.)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            Text("Средний балл: 4.67", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                item {
                    ExpressiveChipSegmentedToggle(
                        items = listOf("Предметы", "Даты"),
                        selectedItem = "Предметы",
                        onItemSelected = {},
                        label = { it }
                    )
                }
                item {
                    FixableMarksGroupCard(fixableMarks = fixable)
                }
                items(subjects) { subject ->
                    SubjectMarksCard(
                        subjectSummary = subject,
                        selectedPeriod = period,
                        onOpenCalculator = {}
                    )
                }
            }
        },
        afterContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Text("Оценки", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Средний балл (МЭШ · 2 четв.)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
                            Text("Средний балл: 4.67", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                item {
                    ConnectedGroupMorphed(items = listOf("Предметы", "Даты"), selected = "Предметы")
                }
                // Тональный errorContainer без BorderStroke
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Text("Оценки к исправлению · 2", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            fixable.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(m.subject, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        ExpressiveMarkPlaque(mark = m, size = 36.dp)
                                    }
                                }
                            }
                        }
                    }
                }
                // Сегментированный список предметов (20dp / 4dp, зазор 2dp)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        subjects.forEachIndexed { idx, subj ->
                            val segShape = when {
                                idx == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                idx == subjects.lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(4.dp)
                            }
                            Surface(
                                shape = segShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(subj.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text(subj.teacher.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Surface(shape = PillShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                            Text(
                                                String.format(java.util.Locale.US, "%.2f", subj.averageMark),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        subj.marks.forEach { mark ->
                                            ExpressiveMarkPlaque(mark = mark, size = 36.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

// =========================================================================
// 3. ДОМАШНИЕ ЗАДАНИЯ (HomeworkScreen)
// =========================================================================
@Preview(
    name = "Сплит 3 · Домашние задания (Light)",
    showBackground = true,
    widthDp = 860,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
fun SplitScreen_HomeworkPreview() {
    val hw = sampleHomework()

    PhoneSplitFrame(
        darkTheme = false,
        screenName = "ДЗ",
        beforeContent = {
            HomeworkContent(
                homeworkList = hw,
                isRefreshing = false,
                hideCompletedHomework = false,
                onRefresh = {},
                onToggleHomework = {},
                onOpenHomeworkDetails = {},
                initialFilter = "Все"
            )
        },
        afterContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Text("Домашние задания", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                // Симметричный Hero 28dp + непрозрачные тональные чипы + WavyProgress выполнения
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Осталось выполнить: 2", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            M3WavyProgressIndicator(
                                progress = 0.33f,
                                isAnimated = false,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                                    Text("На завтра: 2", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                                Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                                    Text("ЦДЗ: 1", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                    }
                }
                item {
                    ConnectedGroupMorphed(items = listOf("Все", "Активные", "ЦДЗ"), selected = "Все")
                }
                // Сегментированный список ДЗ со стыками 4dp (corner-extra-small)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        hw.forEachIndexed { idx, item ->
                            val segShape = when {
                                idx == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                idx == hw.lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(4.dp)
                            }
                            Surface(
                                shape = segShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (item.isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        if (item.isDone) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = item.subject,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.hasDigitalTest) {
                                            Surface(shape = PillShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                                Text(
                                                    "Цифровой тест ЦДЗ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

// =========================================================================
// 4. НАСТРОЙКИ (SettingsScreen)
// =========================================================================
@Preview(
    name = "Сплит 4 · Настройки (Dark)",
    showBackground = true,
    widthDp = 860,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun SplitScreen_SettingsPreview() {
    PhoneSplitFrame(
        darkTheme = true,
        screenName = "Настройки",
        beforeContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Text("Настройки", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    M3ConnectedButtonGroup(
                        items = listOf("Общее", "Оформление"),
                        selectedItem = "Общее",
                        onItemSelected = {},
                        label = { it },
                        scrollable = false
                    )
                }
                // Профиль со стыком 6dp и кнопками 14dp
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("АС", fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Александр Смирнов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("10 «А» · Школа № 1502", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("Аватар", "Класс", "Токен").forEach { title ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(title, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                // Сегменты со стыком 6dp + 14dp бейджи
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("Уведомления об оценках", "Пружинная физика").forEachIndexed { idx, title ->
                            val s = if (idx == 0) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                            else RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            Surface(shape = s, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
                                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    ExpressiveSwitch(checked = true, onCheckedChange = {})
                                }
                            }
                        }
                    }
                }
                // Полупрозрачный errorContainer + surfaceContainerLowest
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(12.dp))
                                Text("Сброс данных", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                                Spacer(Modifier.width(12.dp))
                                Text("О приложении", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        afterContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Text("Настройки", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    ConnectedGroupMorphed(items = listOf("Общее", "Оформление"), selected = "Общее")
                }
                // Профиль 20dp/4dp + быстрые кнопки PillShape 48dp minHeight
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = M3Cookie7Shape(7),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) { Text("АС", fontWeight = FontWeight.Bold) }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Александр Смирнов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("10 «А» · Школа № 1502", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Аватар", "Класс", "Токен").forEach { title ->
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(title, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Сегменты со стыком 4dp + концентрические иконки 12dp
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("Уведомления об оценках", "Пружинная физика").forEachIndexed { idx, title ->
                            val s = if (idx == 0) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                            else RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            Surface(shape = s, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
                                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    ExpressiveSwitch(checked = true, onCheckedChange = {})
                                }
                            }
                        }
                    }
                }
                // Сплошной тональный errorContainer + выровненный surfaceContainerLow
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Spacer(Modifier.width(12.dp))
                                Text("Сброс данных", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                                Spacer(Modifier.width(12.dp))
                                Text("О приложении", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    )
}


// =========================================================================
// 5. ПОДАРКИ (GiftsScreen)
// =========================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Preview(
    name = "Сплит 5 · Подарки (Dark)",
    showBackground = true,
    widthDp = 860,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun SplitScreen_GiftsPreview() {
    val sampleGift1 = RewardItem(id = "g1", title = "Космический кот", costStars = 150)
    val sampleGift2 = RewardItem(id = "g2", title = "Золотая сова", costStars = 300)

    PhoneSplitFrame(
        darkTheme = true,
        screenName = "Подарки",
        beforeContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Card(
                        shape = ExpressiveHeroShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Баланс звезд", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("420", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(28.dp))
                                    }
                                }
                                Button(
                                    onClick = {},
                                    shape = PillShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = StarGold, contentColor = Color.White)
                                ) {
                                    Text("+150 звезд")
                                }
                            }
                            M3WavyProgressIndicator(
                                progress = 0.65f,
                                isAnimated = false,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
                item {
                    PrimaryTabRow(
                        selectedTabIndex = 0,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Tab(selected = true, onClick = {}, text = { Text("Витрина") }, icon = { Icon(Icons.Rounded.CardGiftcard, null) })
                        Tab(selected = false, onClick = {}, text = { Text("Лента") }, icon = { Icon(Icons.Rounded.CardGiftcard, null) })
                        Tab(selected = false, onClick = {}, text = { Text("Рейтинг") }, icon = { Icon(Icons.Rounded.EmojiEvents, null) })
                    }
                }
                item {
                    Card(
                        shape = ExpressiveCardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(M3Cookie7Shape(8))
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary)
                            }
                            Column {
                                Text("Подарить подарок", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Порадуйте друзей", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(sampleGift1, sampleGift2).forEach { gift ->
                            Card(
                                modifier = Modifier.weight(1f),
                                shape = ExpressiveCardShape,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(36.dp))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(gift.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${gift.costStars} ★", color = StarGold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        afterContent = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Баланс звезд", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("420", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(28.dp))
                                    }
                                }
                                Button(
                                    onClick = {},
                                    shape = PillShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = StarGold, contentColor = Color(0xFF1D1B20))
                                ) {
                                    Text("+150 звезд", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            M3WavyProgressIndicator(
                                progress = 0.65f,
                                isAnimated = false,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
                item {
                    M3ConnectedButtonGroup(
                        items = listOf("Витрина", "Лента", "Рейтинг"),
                        selectedItem = "Витрина",
                        onItemSelected = {},
                        label = { it },
                        icon = { tab ->
                            when (tab) {
                                "Витрина" -> Icons.Rounded.CardGiftcard
                                "Лента" -> Icons.Rounded.DynamicFeed
                                else -> Icons.Rounded.EmojiEvents
                            }
                        },
                        scrollable = false
                    )
                }
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary)
                            }
                            Column {
                                Text("Подарить подарок", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Порадуйте друзей", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            ShowcaseGiftCard(gift = sampleGift1, onSendClick = {})
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            ShowcaseGiftCard(gift = sampleGift2, onSendClick = {})
                        }
                    }
                }
            }
        }
    )
}
