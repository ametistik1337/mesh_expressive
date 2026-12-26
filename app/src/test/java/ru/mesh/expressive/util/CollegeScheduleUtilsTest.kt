package ru.mesh.expressive.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.model.CustomClubItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonMaterialItem
import ru.mesh.expressive.data.model.LessonNoteItem
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.ReminderUnit
import java.time.LocalDateTime
import java.time.ZoneId

class CollegeScheduleUtilsTest {

    @Test
    fun `analyzeCollegeDay detects Monday and first pair at 08_00`() {
        // 2026-11-30 is Monday
        val mondayLessons = listOf(
            LessonScheduleItem(id = "1", subject = "Разговоры о важном", date = "2026-11-30", startTime = "08:00", endTime = "09:30"),
            LessonScheduleItem(id = "2", subject = "Математика", date = "2026-11-30", startTime = "09:45", endTime = "11:15"),
            LessonScheduleItem(id = "3", subject = "Физика", date = "2026-11-30", startTime = "11:30", endTime = "13:00")
        )

        val info = CollegeScheduleUtils.analyzeCollegeDay("2026-11-30", mondayLessons)
        assertTrue(info.isMonday)
        assertEquals(CollegeArrivalPair.FIRST, info.arrivalPair)
        assertEquals(3, info.pairCount)
        assertFalse(info.hasLateStart)
        assertFalse(info.hasFewerPairs)
    }

    @Test
    fun `analyzeCollegeDay detects late start at 11_00 (second pair) and fewer pairs`() {
        // 2026-12-01 is Tuesday
        val lessons = listOf(
            LessonScheduleItem(id = "1", subject = "География", date = "2026-12-01", startTime = "11:00", endTime = "12:30"),
            LessonScheduleItem(id = "2", subject = "История", date = "2026-12-01", startTime = "12:45", endTime = "14:15")
        )

        val info = CollegeScheduleUtils.analyzeCollegeDay("2026-12-01", lessons)
        assertFalse(info.isMonday)
        assertEquals(CollegeArrivalPair.SECOND, info.arrivalPair)
        assertEquals(2, info.pairCount)
        assertTrue(info.hasLateStart)
        assertTrue(info.hasFewerPairs)
    }

    @Test
    fun `analyzeCollegeDay detects third pair at 13_00 with 3 pairs`() {
        val lessons = listOf(
            LessonScheduleItem(id = "1", subject = "Информатика", date = "2026-12-02", startTime = "13:00", endTime = "14:30"),
            LessonScheduleItem(id = "2", subject = "Английский", date = "2026-12-02", startTime = "14:40", endTime = "16:10"),
            LessonScheduleItem(id = "3", subject = "Литература", date = "2026-12-02", startTime = "16:20", endTime = "17:50")
        )

        val info = CollegeScheduleUtils.analyzeCollegeDay("2026-12-02", lessons)
        assertEquals(CollegeArrivalPair.THIRD, info.arrivalPair)
        assertEquals(3, info.pairCount)
        assertTrue(info.hasLateStart)
        assertFalse(info.hasFewerPairs)
    }

    @Test
    fun `analyzeCollegeDay ignores custom clubs and canceled lessons`() {
        val lessons = listOf(
            LessonScheduleItem(id = "1", subject = "Химия", date = "2026-12-03", startTime = "09:00", endTime = "10:30", isCanceled = true),
            LessonScheduleItem(id = "2", subject = "Биология", date = "2026-12-03", startTime = "11:00", endTime = "12:30"),
            LessonScheduleItem(id = "c1", subject = "Робототехника", date = "2026-12-03", startTime = "16:50", endTime = "18:20", source = SOURCE_CUSTOM_CLUB)
        )

        val info = CollegeScheduleUtils.analyzeCollegeDay("2026-12-03", lessons)
        assertEquals(CollegeArrivalPair.SECOND, info.arrivalPair)
        assertEquals(1, info.pairCount)
        assertTrue(info.hasLateStart)
        assertTrue(info.hasFewerPairs)
    }

    @Test
    fun `mergeScheduleWithCustomClubs appends clubs at 16_50 only on matching weekdays`() {
        val clubs = listOf(
            CustomClubItem(id = "c1", title = "Робототехника", daysOfWeek = setOf(1, 3), startTime = "16:50", endTime = "18:20"),
            CustomClubItem(id = "c2", title = "Баскетбол", daysOfWeek = setOf(2), startTime = "17:30", endTime = "19:00", isEnabled = true),
            CustomClubItem(id = "c3", title = "Выключенный", daysOfWeek = setOf(1), startTime = "16:50", isEnabled = false)
        )
        val mondayLessons = listOf(
            LessonScheduleItem(id = "1", subject = "Математика", date = "2026-11-30", lessonNumber = 1, startTime = "08:00", endTime = "09:30")
        )

        val mergedMonday = CollegeScheduleUtils.mergeScheduleWithCustomClubs(mondayLessons, "2026-11-30", clubs)
        assertEquals(2, mergedMonday.size)
        assertEquals("Математика", mergedMonday[0].subject)
        assertEquals("Робототехника", mergedMonday[1].subject)
        assertEquals("16:50", mergedMonday[1].startTime)
        assertEquals(SOURCE_CUSTOM_CLUB, mergedMonday[1].source)

        val mergedTuesday = CollegeScheduleUtils.mergeScheduleWithCustomClubs(emptyList(), "2026-12-01", clubs)
        assertEquals(1, mergedTuesday.size)
        assertEquals("Баскетбол", mergedTuesday[0].subject)
    }

    @Test
    fun `notesForLesson matches reminder by date, permanent always, and combined always`() {
        val notes = listOf(
            LessonNoteItem(id = "n1", subject = "География", targetDate = "2026-12-16", text = "Принести глобус", type = LessonNoteType.REMINDER),
            LessonNoteItem(id = "n2", subject = "География", text = "Контурные карты", type = LessonNoteType.PERMANENT),
            LessonNoteItem(id = "n3", subject = "география ", text = "Атлас + напомнить", type = LessonNoteType.COMBINED),
            LessonNoteItem(id = "n4", subject = "Физика", targetDate = "2026-12-16", text = "Линейка", type = LessonNoteType.REMINDER)
        )

        val dec16Geo = CollegeScheduleUtils.notesForLesson(notes, "География", "2026-12-16")
        assertEquals(listOf("n1", "n2", "n3"), dec16Geo.map { it.id })

        val dec17Geo = CollegeScheduleUtils.notesForLesson(notes, "География", "2026-12-17")
        assertEquals(listOf("n2", "n3"), dec17Geo.map { it.id })
    }

    @Test
    fun `computeReminderTriggerMillis supports hours and days offsets`() {
        val zone = ZoneId.of("Europe/Moscow")
        val oneHourBefore = CollegeScheduleUtils.computeReminderTriggerMillis(
            targetDate = "2026-12-16",
            lessonStartTime = "11:00",
            amount = 1,
            unit = ReminderUnit.HOURS,
            zoneId = zone
        )
        val expected1h = LocalDateTime.of(2026, 12, 16, 10, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected1h, oneHourBefore)

        val oneDayBefore = CollegeScheduleUtils.computeReminderTriggerMillis(
            targetDate = "2026-12-16",
            lessonStartTime = "11:00",
            amount = 1,
            unit = ReminderUnit.DAYS,
            zoneId = zone
        )
        val expected1d = LocalDateTime.of(2026, 12, 15, 11, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected1d, oneDayBefore)
    }

    @Test
    fun `findNextReminderForNote picks next scheduled lesson for combined note`() {
        val zone = ZoneId.of("Europe/Moscow")
        val note = LessonNoteItem(
            id = "c1",
            subject = "География",
            text = "Взять атлас",
            type = LessonNoteType.COMBINED,
            reminderOffsetAmount = 1,
            reminderOffsetUnit = ReminderUnit.HOURS,
            remindEveryOccurrence = true
        )
        val schedule = mapOf(
            "2026-12-01" to listOf(
                LessonScheduleItem(id = "l1", subject = "География", date = "2026-12-01", startTime = "11:00", endTime = "12:30")
            ),
            "2026-12-04" to listOf(
                LessonScheduleItem(id = "l2", subject = "География", date = "2026-12-04", startTime = "09:00", endTime = "10:30")
            )
        )
        // Current time: 2026-12-01 10:30 (past 10:00 reminder for Dec 1, so next is Dec 4 08:00)
        val nowMs = LocalDateTime.of(2026, 12, 1, 10, 30).atZone(zone).toInstant().toEpochMilli()
        val next = CollegeScheduleUtils.findNextReminderForNote(note, schedule, nowMs, zone)
        assertNotNull(next)
        assertEquals("2026-12-04", next!!.occurrenceDate)
        val expectedTrigger = LocalDateTime.of(2026, 12, 4, 8, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedTrigger, next.triggerAtMillis)

        // Permanent note produces no reminder
        val perm = note.copy(type = LessonNoteType.PERMANENT)
        assertNull(CollegeScheduleUtils.findNextReminderForNote(perm, schedule, nowMs, zone))
    }

    @Test
    fun `collectTomorrowCdzItems gathers pending CDZ from homework and schedule`() {
        val tomorrow = "2026-11-30"
        val homeworks = listOf(
            HomeworkItem(id = "1", subject = "Алгебра", description = "Логарифмы", rawTargetDate = tomorrow, hasDigitalTest = true, isDone = false),
            HomeworkItem(id = "2", subject = "История", description = "Уже сделано", rawTargetDate = tomorrow, hasDigitalTest = true, isDone = true),
            HomeworkItem(id = "3", subject = "Физика", description = "Обычное ДЗ", rawTargetDate = tomorrow, hasDigitalTest = false, isDone = false)
        )
        val schedule = mapOf(
            tomorrow to listOf(
                LessonScheduleItem(
                    id = "s1",
                    subject = "География",
                    date = tomorrow,
                    testMaterials = listOf(LessonMaterialItem(title = "Тест: Карты", isDone = false))
                )
            )
        )

        val entries = CollegeScheduleUtils.collectTomorrowCdzItems(homeworks, schedule, tomorrow)
        assertEquals(2, entries.size)
        assertEquals("Алгебра", entries[0].subject)
        assertEquals("География", entries[1].subject)
        assertEquals("Тест: Карты", entries[1].title)
    }

    @Test
    fun `mergeConsecutiveCollegePairs merges identical half-lessons and combines all fields`() {
        val lessons = listOf(
            LessonScheduleItem(
                id = "101",
                subject = "Информатика",
                subjectId = 10L,
                date = "2026-12-01",
                lessonNumber = 1,
                startTime = "08:30",
                endTime = "09:15",
                room = "Каб. 305",
                teacherName = "Иванов И.И.",
                attendanceStatus = AttendanceType.PRESENT,
                mark = 5,
                rawMark = "5",
                markId = 501L,
                homework = "Лабораторная работа №1",
                topic = "Алгоритмы",
                locationInfo = "ул. Ленина, 1",
                testMaterials = listOf(LessonMaterialItem(title = "Тест 1", url = "https://t1")),
                fileMaterials = listOf(LessonMaterialItem(title = "Файл 1", url = "https://f1", isFile = true)),
                materialsCount = 2,
                beginUtcMs = 1000L,
                endUtcMs = 2000L
            ),
            LessonScheduleItem(
                id = "102",
                subject = "информатика ",
                subjectId = 10L,
                date = "2026-12-01",
                lessonNumber = 2,
                startTime = "09:25",
                endTime = "10:10",
                room = "Каб. 307",
                teacherName = "Петров П.П.",
                isReplaced = true,
                isControlWork = true,
                lessonFormName = "Практическая работа",
                attendanceStatus = AttendanceType.ABSENT_UNEXCUSED,
                marks = listOf(MarkItem(id = "502", subject = "Информатика", value = 4, rawValue = "4", weight = 2.0, date = "2026-12-01")),
                homework = "Отчёт по работе",
                topic = "Алгоритмы",
                fileMaterials = listOf(
                    LessonMaterialItem(title = "Файл 1", url = "https://f1", isFile = true),
                    LessonMaterialItem(title = "Файл 2", url = "https://f2", isFile = true)
                ),
                materialsCount = 2,
                beginUtcMs = 2500L,
                endUtcMs = 3500L
            ),
            LessonScheduleItem(
                id = "103",
                subject = "Математика",
                subjectId = 20L,
                date = "2026-12-01",
                lessonNumber = 3,
                startTime = "10:25",
                endTime = "11:55",
                room = "Каб. 201"
            )
        )

        val merged = CollegeScheduleUtils.mergeConsecutiveCollegePairs(lessons)
        assertEquals(2, merged.size)

        val pair = merged[0]
        assertTrue(pair.isMergedPair)
        assertEquals(listOf("101", "102"), pair.mergedLessons?.map { it.id })
        assertEquals(1, pair.lessonNumber)
        assertEquals("08:30", pair.startTime)
        assertEquals("10:10", pair.endTime)
        assertEquals(1000L, pair.beginUtcMs)
        assertEquals(3500L, pair.endUtcMs)
        assertEquals("Каб. 305 / 307", pair.room)
        assertEquals("Иванов И.И., Петров П.П.", pair.teacherName)
        assertTrue(pair.isReplaced)
        assertTrue(pair.isControlWork)
        assertEquals("Практическая работа", pair.lessonFormName)
        assertEquals(AttendanceType.ABSENT_UNEXCUSED, pair.attendanceStatus)
        assertEquals(listOf("5", "4"), pair.marks.map { it.rawValue })
        assertEquals("Лабораторная работа №1\nОтчёт по работе", pair.homework)
        assertEquals("Алгоритмы", pair.topic)
        assertEquals("ул. Ленина, 1", pair.locationInfo)
        assertEquals(1, pair.testMaterials.size)
        assertEquals(2, pair.fileMaterials.size)
        assertEquals(3, pair.materialsCount)

        val math = merged[1]
        assertFalse(math.isMergedPair)
        assertEquals(2, math.lessonNumber)
    }

    @Test
    fun `mergeConsecutiveCollegePairs does not merge full 90min pairs, clubs, or mismatched cancel state`() {
        val lessons = listOf(
            LessonScheduleItem(id = "1", subject = "Физика", lessonNumber = 1, startTime = "08:30", endTime = "10:00"),
            LessonScheduleItem(id = "2", subject = "Физика", lessonNumber = 2, startTime = "10:10", endTime = "11:40"),
            LessonScheduleItem(id = "3", subject = "История", lessonNumber = 3, startTime = "11:50", endTime = "12:35"),
            LessonScheduleItem(id = "4", subject = "История", lessonNumber = 4, startTime = "12:45", endTime = "13:30"),
            LessonScheduleItem(id = "5", subject = "История", lessonNumber = 5, startTime = "13:40", endTime = "14:25"),
            LessonScheduleItem(id = "6", subject = "История", lessonNumber = 6, startTime = "14:35", endTime = "15:20"),
            LessonScheduleItem(id = "7", subject = "Химия", lessonNumber = 7, startTime = "15:30", endTime = "16:15", isCanceled = true),
            LessonScheduleItem(id = "8", subject = "Химия", lessonNumber = 8, startTime = "16:20", endTime = "17:05", isCanceled = false),
            LessonScheduleItem(id = "c1", subject = "Химия", lessonNumber = 0, startTime = "17:10", endTime = "17:55", source = SOURCE_CUSTOM_CLUB)
        )

        val merged = CollegeScheduleUtils.mergeConsecutiveCollegePairs(lessons)
        // 2 full Physics pairs + 2 merged History pairs + 2 Chemistry (different cancel state) + 1 custom club = 7 items
        assertEquals(7, merged.size)
        assertFalse(merged[0].isMergedPair)
        assertFalse(merged[1].isMergedPair)
        assertTrue(merged[2].isMergedPair)
        assertEquals("11:50", merged[2].startTime)
        assertEquals("13:30", merged[2].endTime)
        assertEquals(3, merged[2].lessonNumber)
        assertTrue(merged[3].isMergedPair)
        assertEquals("13:40", merged[3].startTime)
        assertEquals("15:20", merged[3].endTime)
        assertEquals(4, merged[3].lessonNumber)
        assertFalse(merged[4].isMergedPair)
        assertFalse(merged[5].isMergedPair)
        assertEquals(0, merged[6].lessonNumber)
    }

    @Test
    fun `mergeConsecutiveCollegePairs merges 20min break but not 30min gap`() {
        val lessons = listOf(
            LessonScheduleItem(id = "1", subject = "Алгебра", lessonNumber = 1, startTime = "09:15", endTime = "10:00"),
            LessonScheduleItem(id = "2", subject = "Алгебра", lessonNumber = 2, startTime = "10:20", endTime = "11:05"),
            LessonScheduleItem(id = "3", subject = "Геометрия", lessonNumber = 3, startTime = "11:05", endTime = "11:50"),
            LessonScheduleItem(id = "4", subject = "Геометрия", lessonNumber = 4, startTime = "12:20", endTime = "13:05")
        )

        val merged = CollegeScheduleUtils.mergeConsecutiveCollegePairs(lessons)
        assertEquals(3, merged.size)
        assertTrue(merged[0].isMergedPair)
        assertEquals("09:15", merged[0].startTime)
        assertEquals("11:05", merged[0].endTime)
        assertFalse(merged[1].isMergedPair)
        assertFalse(merged[2].isMergedPair)
    }
}
