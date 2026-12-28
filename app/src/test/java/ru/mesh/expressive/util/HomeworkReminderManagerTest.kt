package ru.mesh.expressive.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.ui.components.NextSchoolDayInfo
import java.util.Calendar
import java.util.TimeZone

class HomeworkReminderManagerTest {

    @Test
    fun `computeNextTriggerMillis schedules today at 17_00 when before 17_00`() {
        val tz = TimeZone.getTimeZone("Europe/Moscow")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 28, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val trigger = HomeworkReminderManager.computeNextTriggerMillis(now, 17, 0, tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = trigger }

        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(17, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertTrue(trigger > now)
    }

    @Test
    fun `computeNextTriggerMillis schedules tomorrow at 17_00 when at or after 17_00`() {
        val tz = TimeZone.getTimeZone("Europe/Moscow")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 28, 17, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val trigger = HomeworkReminderManager.computeNextTriggerMillis(now, 17, 0, tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = trigger }

        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(17, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
    }

    @Test
    fun `buildReminderPayload formats comma-separated pending subjects for tomorrow`() {
        val info = NextSchoolDayInfo(
            targetIso = "2026-12-29",
            targetReadable = "29 декабря",
            tomorrowIso = "2026-12-29",
            tomorrowFormatted = "29 декабря",
            dayTitle = "на завтра",
            isWeekendJump = false
        )
        val homeworks = listOf(
            HomeworkItem(id = "1", subject = "Алгебра", rawDueDate = "2026-12-29", isDone = false),
            HomeworkItem(id = "2", subject = "Русский язык", rawDueDate = "2026-12-29", isDone = false),
            HomeworkItem(id = "3", subject = "Алгебра", rawDueDate = "2026-12-29", isDone = false),
            HomeworkItem(id = "4", subject = "Физика", rawDueDate = "2026-12-29", isDone = true),
            HomeworkItem(id = "5", subject = "Биология", rawTargetDate = "2026-12-29", isDone = false),
            HomeworkItem(id = "6", subject = "История", rawDueDate = "2026-12-30", isDone = false)
        )

        val payload = HomeworkReminderManager.buildReminderPayload(homeworks, info)
        assertEquals("ДЗ на завтра", payload?.title)
        assertEquals("Алгебра, Русский язык, Биология", payload?.body)
        assertEquals(3, payload?.subjectCount)
    }

    @Test
    fun `buildReminderPayload uses Monday fallback on weekend jump when tomorrow has no tasks`() {
        val info = NextSchoolDayInfo(
            targetIso = "2026-12-28",
            targetReadable = "28 декабря",
            tomorrowIso = "2026-12-26",
            tomorrowFormatted = "26 декабря",
            dayTitle = "на понедельник",
            isWeekendJump = true
        )
        val homeworks = listOf(
            HomeworkItem(id = "1", subject = "Геометрия", rawDueDate = "2026-12-28", isDone = false),
            HomeworkItem(id = "2", subject = "Химия", rawDueDate = "2026-12-28", isDone = false)
        )

        val payload = HomeworkReminderManager.buildReminderPayload(homeworks, info)
        assertEquals("ДЗ на понедельник", payload?.title)
        assertEquals("Геометрия, Химия", payload?.body)
        assertEquals(2, payload?.subjectCount)
    }

    @Test
    fun `buildReminderPayload returns null when all homework is completed`() {
        val info = NextSchoolDayInfo(
            targetIso = "2026-12-29",
            targetReadable = "29 декабря",
            tomorrowIso = "2026-12-29",
            tomorrowFormatted = "29 декабря",
            dayTitle = "на завтра",
            isWeekendJump = false
        )
        val homeworks = listOf(
            HomeworkItem(id = "1", subject = "Алгебра", rawDueDate = "2026-12-29", isDone = true)
        )

        assertNull(HomeworkReminderManager.buildReminderPayload(homeworks, info))
    }

    @Test
    fun `parseShortHomeworksJson extracts subjects, dates, and completion status`() {
        val json = """
            {
              "payload": [
                {"homework_entry_student_id": 101, "subject_name": "Алгебра", "date": "2026-12-29", "is_done": false, "description": "№12"},
                {"homework_entry_student_id": 102, "subject_name": "Русский язык", "date": "2026-12-29T00:00:00", "is_done": true}
              ]
            }
        """.trimIndent()

        val items = HomeworkReminderManager.parseShortHomeworksJson(json)
        assertEquals(2, items.size)
        assertEquals("Алгебра", items[0].subject)
        assertEquals("2026-12-29", items[0].rawDueDate)
        assertEquals(false, items[0].isDone)
        assertEquals("Русский язык", items[1].subject)
        assertEquals("2026-12-29", items[1].rawDueDate)
        assertEquals(true, items[1].isDone)
    }
}
