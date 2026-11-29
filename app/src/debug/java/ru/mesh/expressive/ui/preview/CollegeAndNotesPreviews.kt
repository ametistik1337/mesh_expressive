package ru.mesh.expressive.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.CustomClubItem
import ru.mesh.expressive.data.model.LessonNoteItem
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.ReminderUnit
import ru.mesh.expressive.ui.components.LessonNoteEditorDialog
import ru.mesh.expressive.ui.components.LessonNotesSectionCard
import ru.mesh.expressive.ui.screens.CustomClubsSettingsSection
import ru.mesh.expressive.ui.screens.DailyCdzNotificationSettingsSection
import ru.mesh.expressive.ui.screens.DetailedLessonCard
import ru.mesh.expressive.ui.screens.ScheduleContent
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Preview(showBackground = true, widthDp = 412, heightDp = 820)
@Preview(showBackground = true, widthDp = 412, heightDp = 820, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CollegeScheduleWithBadgesAndNotesPreview() {
    val today = LocalDate.now()
    val monday = if (today.dayOfWeek == DayOfWeek.SUNDAY) {
        today.plusDays(1)
    } else {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val tuesday = monday.plusDays(1)
    val wednesday = monday.plusDays(2)
    val thursday = monday.plusDays(3)
    val friday = monday.plusDays(4)
    val saturday = monday.plusDays(5)

    val weekSchedule = mapOf(
        monday.toString() to listOf(
            LessonScheduleItem(id = "m1", lessonNumber = 1, subject = "Разговоры о важном", date = monday.toString(), startTime = "08:00", endTime = "09:30", room = "Акт. зал"),
            LessonScheduleItem(id = "m2", lessonNumber = 2, subject = "Высшая математика", date = monday.toString(), startTime = "09:45", endTime = "11:15", room = "204"),
            LessonScheduleItem(id = "m3", lessonNumber = 3, subject = "Информатика", date = monday.toString(), startTime = "11:30", endTime = "13:00", room = "310")
        ),
        // Вторник: ко 2-й паре (11:00) + 2 пары (обе звёздочки в разных углах!)
        tuesday.toString() to listOf(
            LessonScheduleItem(id = "t1", lessonNumber = 1, subject = "География", date = tuesday.toString(), startTime = "11:00", endTime = "12:30", room = "112", homework = "Параграф 14"),
            LessonScheduleItem(id = "t2", lessonNumber = 2, subject = "История", date = tuesday.toString(), startTime = "12:45", endTime = "14:15", room = "205")
        ),
        // Среда: к 3-й паре (13:00), 3 пары (ромб в верхнем левом углу)
        wednesday.toString() to listOf(
            LessonScheduleItem(id = "w1", lessonNumber = 1, subject = "Физика", date = wednesday.toString(), startTime = "13:00", endTime = "14:30", room = "301"),
            LessonScheduleItem(id = "w2", lessonNumber = 2, subject = "Химия", date = wednesday.toString(), startTime = "14:40", endTime = "16:10", room = "302"),
            LessonScheduleItem(id = "w3", lessonNumber = 3, subject = "Литература", date = wednesday.toString(), startTime = "16:20", endTime = "17:50", room = "108")
        ),
        // Четверг: к 1-й паре, но всего 2 пары (звёздочка в правом нижнем углу)
        thursday.toString() to listOf(
            LessonScheduleItem(id = "th1", lessonNumber = 1, subject = "Английский язык", date = thursday.toString(), startTime = "09:00", endTime = "10:30", room = "215"),
            LessonScheduleItem(id = "th2", lessonNumber = 2, subject = "Право", date = thursday.toString(), startTime = "10:45", endTime = "12:15", room = "110")
        ),
        // Пятница: обычный день 3 пары с 09:00
        friday.toString() to listOf(
            LessonScheduleItem(id = "f1", lessonNumber = 1, subject = "Экономика", date = friday.toString(), startTime = "09:00", endTime = "10:30", room = "102"),
            LessonScheduleItem(id = "f2", lessonNumber = 2, subject = "Физкультура", date = friday.toString(), startTime = "10:45", endTime = "12:15", room = "Спортзал"),
            LessonScheduleItem(id = "f3", lessonNumber = 3, subject = "ОБЖ", date = friday.toString(), startTime = "12:30", endTime = "14:00", room = "119")
        ),
        // Суббота: к 4-й паре (14:20) + 1 пара (треугольник в левом верхнем + звёздочка в правом нижнем)
        saturday.toString() to listOf(
            LessonScheduleItem(id = "s1", lessonNumber = 1, subject = "Проектная работа", date = saturday.toString(), startTime = "14:20", endTime = "15:50", room = "401")
        )
    )

    val notes = listOf(
        LessonNoteItem(
            id = "n1",
            subject = "География",
            targetDate = tuesday.toString(),
            lessonStartTime = "11:00",
            text = "Принести глобус",
            type = LessonNoteType.REMINDER,
            reminderOffsetAmount = 1,
            reminderOffsetUnit = ReminderUnit.DAYS
        ),
        LessonNoteItem(
            id = "n2",
            subject = "Высшая математика",
            text = "Тетрадь в клетку 96 листов",
            type = LessonNoteType.PERMANENT
        )
    )

    val clubs = listOf(
        CustomClubItem(
            id = "c1",
            title = "Робототехника",
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            startTime = "16:50",
            endTime = "18:20",
            room = "Технопарк"
        )
    )

    MeshExpressiveTheme(dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ScheduleContent(
                weekSchedule = weekSchedule,
                scheduleToday = weekSchedule[monday.toString()].orEmpty(),
                scheduleTomorrow = weekSchedule[tuesday.toString()].orEmpty(),
                isCompactSchedule = false,
                hideExtraActivities = false,
                hideEmptyScheduleDays = false,
                isRefreshing = false,
                isCollegeMode = true,
                lessonNotes = notes,
                customClubs = clubs
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412)
@Composable
fun LessonNotesAndClubsSettingsPreview() {
    val sampleLesson = LessonScheduleItem(
        id = "1",
        lessonNumber = 1,
        subject = "География",
        date = "2026-12-16",
        startTime = "11:00",
        endTime = "12:30",
        room = "Каб. 112",
        homework = "Параграф 14"
    )
    val sampleNotes = listOf(
        LessonNoteItem(
            id = "n1",
            subject = "География",
            targetDate = "2026-12-16",
            lessonStartTime = "11:00",
            text = "Принести глобус",
            type = LessonNoteType.REMINDER,
            reminderOffsetAmount = 1,
            reminderOffsetUnit = ReminderUnit.DAYS
        ),
        LessonNoteItem(
            id = "n2",
            subject = "География",
            text = "Брать атлас и контурные карты",
            type = LessonNoteType.COMBINED,
            reminderOffsetAmount = 1,
            reminderOffsetUnit = ReminderUnit.HOURS
        )
    )
    val clubs = listOf(
        CustomClubItem(
            id = "c1",
            title = "Робототехника",
            daysOfWeek = setOf(1, 3, 5),
            startTime = "16:50",
            endTime = "18:20",
            room = "Каб. 402"
        )
    )

    MeshExpressiveTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailedLessonCard(
                    lesson = sampleLesson,
                    isCompact = false,
                    notes = sampleNotes
                )
                LessonNotesSectionCard(
                    lesson = sampleLesson,
                    notes = sampleNotes,
                    onSaveNote = {},
                    onDeleteNote = {}
                )
                CustomClubsSettingsSection(
                    clubs = clubs,
                    onAddClub = {},
                    onEditClub = {},
                    onToggleClub = { _, _ -> },
                    onDeleteClub = {}
                )
                DailyCdzNotificationSettingsSection(
                    config = MeshMainViewModel.DailyCdzNotifyConfig(
                        enabled = true,
                        hour = 20,
                        minute = 0,
                        notifyIfEmpty = false
                    ),
                    onToggleEnabled = {},
                    onPickTime = {},
                    onToggleNotifyIfEmpty = {},
                    onSendTest = {}
                )
            }
        }
    }
}
