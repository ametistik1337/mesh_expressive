package ru.mesh.expressive.util

import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.model.CustomClubItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonNoteItem
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.ReminderUnit
import ru.mesh.expressive.data.model.StudentWorkInfo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

const val SOURCE_CUSTOM_CLUB = "CUSTOM_CLUB"

enum class CollegeArrivalPair {
    FIRST,       // к 1-й паре (< 10:00)
    SECOND,      // ко 2-й паре (10:00..11:59)
    THIRD,       // к 3-й паре (12:00..13:59)
    FOURTH_PLUS  // к 4-й+ паре (>= 14:00)
}

data class CollegeDayBadgeInfo(
    val isMonday: Boolean,
    val arrivalPair: CollegeArrivalPair?,
    val pairCount: Int,
    val hasLateStart: Boolean,
    val hasFewerPairs: Boolean
)

data class ScheduledNoteReminder(
    val note: LessonNoteItem,
    val triggerAtMillis: Long,
    val occurrenceDate: String,
    val occurrenceStartTime: String
)

data class TomorrowCdzEntry(
    val subject: String,
    val title: String
)

object CollegeScheduleUtils {

    fun parseTimeMinutes(timeStr: String?): Int? {
        if (timeStr.isNullOrBlank()) return null
        val clean = timeStr.trim().substringBefore(" ")
        val parts = clean.split(":")
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().take(2).toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun isoDayOfWeekFromDate(dateStr: String?): Int? {
        if (dateStr.isNullOrBlank()) return null
        return try {
            LocalDate.parse(dateStr.substringBefore("T").trim()).dayOfWeek.value
        } catch (_: Exception) {
            null
        }
    }

    fun canFormCollegePair(first: LessonScheduleItem, second: LessonScheduleItem): Boolean {
        if (first.isExtraActivity || second.isExtraActivity) return false
        if (first.source == SOURCE_CUSTOM_CLUB || second.source == SOURCE_CUSTOM_CLUB) return false
        if (first.isCanceled != second.isCanceled) return false

        val firstSubj = first.subject.trim()
        val secondSubj = second.subject.trim()
        if (firstSubj.isEmpty() || !firstSubj.equals(secondSubj, ignoreCase = true)) return false

        val firstStart = parseTimeMinutes(first.startTime) ?: return false
        val firstEnd = parseTimeMinutes(first.endTime) ?: return false
        val secondStart = parseTimeMinutes(second.startTime) ?: return false
        val secondEnd = parseTimeMinutes(second.endTime) ?: return false

        val firstDur = firstEnd - firstStart
        val secondDur = secondEnd - secondStart
        val gap = secondStart - firstEnd
        return firstDur in 1..55 && secondDur in 1..55 && gap in 0..25
    }

    fun countCollegePairs(lessons: List<LessonScheduleItem>): Int {
        if (lessons.isEmpty()) return 0
        var pairs = 0
        var i = 0
        while (i < lessons.size) {
            if (i + 1 < lessons.size && canFormCollegePair(lessons[i], lessons[i + 1])) {
                pairs++
                i += 2
                continue
            }
            pairs++
            i++
        }
        return pairs
    }

    fun mergeConsecutiveCollegePairs(lessons: List<LessonScheduleItem>): List<LessonScheduleItem> {
        if (lessons.isEmpty()) return emptyList()
        val sorted = lessons.sortedWith(
            compareBy<LessonScheduleItem> { parseTimeMinutes(it.startTime) ?: Int.MAX_VALUE }
                .thenBy { it.lessonNumber }
        )
        val merged = mutableListOf<LessonScheduleItem>()
        var pairIndex = 1
        var i = 0
        while (i < sorted.size) {
            val cur = sorted[i]
            val next = sorted.getOrNull(i + 1)
            if (next != null && canFormCollegePair(cur, next)) {
                merged.add(
                    combineLessonPairDetails(
                        parts = listOf(cur, next),
                        pairNumber = pairIndex++
                    )
                )
                i += 2
            } else {
                val number = if (cur.source == SOURCE_CUSTOM_CLUB || cur.isExtraActivity) cur.lessonNumber else pairIndex++
                merged.add(if (cur.lessonNumber != number) cur.copy(lessonNumber = number) else cur)
                i++
            }
        }
        return merged
    }

    fun combineLessonPairDetails(
        parts: List<LessonScheduleItem>,
        pairNumber: Int? = null
    ): LessonScheduleItem {
        require(parts.isNotEmpty())
        if (parts.size == 1) {
            val single = parts.first()
            return if (pairNumber != null && single.lessonNumber != pairNumber) {
                single.copy(lessonNumber = pairNumber)
            } else {
                single
            }
        }

        val first = parts.first()
        val last = parts.last()
        val leafParts = parts.flatMap { item ->
            item.mergedLessons?.takeIf { it.isNotEmpty() } ?: listOf(item)
        }

        val realRooms = parts.map { it.room.trim() }
            .filter { it.isNotBlank() && it != "—" && !it.equals("Кабинет", ignoreCase = true) && !it.equals("Колледж", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        val combinedRoom = when {
            realRooms.isEmpty() -> ""
            realRooms.size == 1 -> realRooms.first()
            realRooms.all { it.startsWith("Каб. ", ignoreCase = true) } -> {
                "Каб. " + realRooms.joinToString(" / ") { it.removePrefix("Каб. ").removePrefix("каб. ").trim() }
            }
            else -> realRooms.joinToString(" / ")
        }

        val realTeachers = parts.map { it.teacherName.trim() }
            .filter { it.isNotBlank() && !it.equals("Учитель", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        val combinedTeacher = realTeachers.joinToString(", ")
            .ifBlank { parts.firstOrNull { it.teacherName.isNotBlank() }?.teacherName.orEmpty() }

        val combinedLocation = parts.mapNotNull { it.locationInfo?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .distinctBy { it.lowercase() }
            .joinToString(" • ")
            .ifBlank { null }

        val attendancePriority = mapOf(
            AttendanceType.PRESENT to 0,
            AttendanceType.LATE to 1,
            AttendanceType.ABSENT_EXCUSED to 2,
            AttendanceType.ABSENT_ILLNESS to 3,
            AttendanceType.ABSENT_UNEXCUSED to 4
        )
        val combinedAttendance = parts.maxByOrNull { attendancePriority[it.attendanceStatus] ?: 0 }?.attendanceStatus
            ?: AttendanceType.PRESENT

        val allMarks = parts.flatMap { part ->
            if (part.marks.isNotEmpty()) {
                part.marks
            } else if (part.mark != null || part.isPoint || !part.rawMark.isNullOrBlank()) {
                val raw = part.rawMark?.takeIf { it.isNotBlank() }
                    ?: part.mark?.toString()
                    ?: if (part.isPoint) "." else ""
                listOf(
                    MarkItem(
                        id = part.markId?.toString() ?: "lesson_${part.id}",
                        subject = part.subject,
                        subjectId = part.subjectId,
                        value = part.mark ?: 0,
                        rawValue = raw,
                        isPoint = part.isPoint,
                        pointDate = part.pointDate,
                        weight = part.markWeight,
                        date = part.date,
                        comment = part.markComment,
                        controlFormName = part.markControlForm,
                        createdAt = part.markCreatedAt,
                        isPointCorrected = part.isPointCorrected,
                        hasCorrection = part.hasCorrection
                    )
                )
            } else {
                emptyList()
            }
        }.distinctBy { m ->
            m.id.takeIf { it.isNotBlank() }
                ?: "${m.rawValue}_${m.value}_${m.weight}_${m.comment.orEmpty()}_${m.createdAt.orEmpty()}"
        }

        val primaryMark = allMarks.firstOrNull()
        val combinedHomework = parts.mapNotNull { it.homework?.trim()?.takeIf { h -> h.isNotEmpty() } }
            .distinctBy { it.lowercase() }
            .joinToString("\n")
            .ifBlank { null }

        val combinedTopic = parts.mapNotNull { it.topic?.trim()?.takeIf { t -> t.isNotEmpty() } }
            .distinctBy { it.lowercase() }
            .joinToString(" • ")
            .ifBlank { null }

        val combinedTests = parts.flatMap { it.testMaterials }
            .distinctBy { "${it.title.trim().lowercase()}|${it.url.orEmpty()}" }
        val combinedFiles = parts.flatMap { it.fileMaterials }
            .distinctBy { "${it.title.trim().lowercase()}|${it.url.orEmpty()}" }
        val combinedMaterialsCount = maxOf(
            combinedTests.size + combinedFiles.size,
            parts.maxOf { it.materialsCount }
        )

        val combinedFormName = parts.mapNotNull { it.lessonFormName?.trim()?.takeIf { f -> f.isNotEmpty() } }
            .distinctBy { it.lowercase() }
            .joinToString(" • ")
            .ifBlank { null }

        val workInfos = parts.mapNotNull { it.studentWork }
        val combinedStudentWork = if (workInfos.isEmpty()) {
            null
        } else {
            val baseWork = workInfos.first()
            val mergedWorkFiles = workInfos.flatMap { it.files }
                .distinctBy { it.id.ifBlank { "${it.fileName}_${it.fileUrl}" } }
            StudentWorkInfo(
                studentWorkId = baseWork.studentWorkId,
                variant = workInfos.firstNotNullOfOrNull { it.variant },
                files = mergedWorkFiles
            )
        }

        return first.copy(
            subject = first.subject.trim().ifBlank { last.subject.trim() },
            subjectId = parts.firstNotNullOfOrNull { it.subjectId.takeIf { id -> id != 0L } } ?: 0L,
            date = first.date.ifBlank { last.date },
            lessonNumber = pairNumber ?: first.lessonNumber,
            startTime = first.startTime.ifBlank { last.startTime },
            endTime = last.endTime.ifBlank { first.endTime },
            room = combinedRoom,
            teacherName = combinedTeacher,
            isOngoing = parts.any { it.isOngoing },
            isCanceled = parts.all { it.isCanceled },
            isReplaced = parts.any { it.isReplaced },
            attendanceStatus = combinedAttendance,
            mark = primaryMark?.let { if (it.value in 2..5) it.value else null } ?: parts.firstNotNullOfOrNull { it.mark },
            rawMark = primaryMark?.rawValue?.takeIf { it.isNotBlank() }
                ?: parts.firstNotNullOfOrNull { it.rawMark?.takeIf { r -> r.isNotBlank() } },
            isPoint = allMarks.any { it.isPoint } || parts.any { it.isPoint },
            pointDate = allMarks.firstNotNullOfOrNull { it.pointDate } ?: parts.firstNotNullOfOrNull { it.pointDate },
            markId = primaryMark?.id?.toLongOrNull() ?: parts.firstNotNullOfOrNull { it.markId },
            markWeight = primaryMark?.weight
                ?: parts.firstOrNull { it.mark != null || it.isPoint || !it.rawMark.isNullOrBlank() }?.markWeight
                ?: 1.0,
            markComment = primaryMark?.comment ?: parts.firstNotNullOfOrNull { it.markComment },
            markControlForm = primaryMark?.controlFormName ?: parts.firstNotNullOfOrNull { it.markControlForm },
            markCreatedAt = primaryMark?.createdAt ?: parts.firstNotNullOfOrNull { it.markCreatedAt },
            marks = allMarks,
            homework = combinedHomework,
            topic = combinedTopic,
            isPointCorrected = allMarks.any { it.isPointCorrected } || parts.any { it.isPointCorrected },
            hasCorrection = allMarks.any { it.hasCorrection } || parts.any { it.hasCorrection },
            testMaterials = combinedTests,
            fileMaterials = combinedFiles,
            materialsCount = combinedMaterialsCount,
            source = parts.firstNotNullOfOrNull { it.source?.takeIf { s -> s.isNotBlank() } },
            isControlWork = parts.any { it.isControlWork },
            lessonFormName = combinedFormName,
            locationInfo = combinedLocation,
            beginUtcMs = parts.mapNotNull { it.beginUtcMs }.minOrNull(),
            endUtcMs = parts.mapNotNull { it.endUtcMs }.maxOrNull(),
            studentWork = combinedStudentWork,
            mergedLessons = leafParts
        )
    }

    fun analyzeCollegeDay(dateStr: String, rawLessons: List<LessonScheduleItem>): CollegeDayBadgeInfo {
        val isMonday = isoDayOfWeekFromDate(dateStr) == 1
        val activeCollegeLessons = rawLessons
            .filter { !it.isCanceled && !it.isExtraActivity && it.source != SOURCE_CUSTOM_CLUB }
            .sortedBy { parseTimeMinutes(it.startTime) ?: Int.MAX_VALUE }

        if (activeCollegeLessons.isEmpty()) {
            return CollegeDayBadgeInfo(
                isMonday = isMonday,
                arrivalPair = null,
                pairCount = 0,
                hasLateStart = false,
                hasFewerPairs = false
            )
        }

        val earliestMinutes = activeCollegeLessons.mapNotNull { parseTimeMinutes(it.startTime) }.minOrNull()
        val arrivalPair = when {
            earliestMinutes == null -> CollegeArrivalPair.FIRST
            earliestMinutes < 10 * 60 -> CollegeArrivalPair.FIRST
            earliestMinutes < 12 * 60 -> CollegeArrivalPair.SECOND
            earliestMinutes < 14 * 60 -> CollegeArrivalPair.THIRD
            else -> CollegeArrivalPair.FOURTH_PLUS
        }

        val pairCount = countCollegePairs(activeCollegeLessons)
        return CollegeDayBadgeInfo(
            isMonday = isMonday,
            arrivalPair = arrivalPair,
            pairCount = pairCount,
            hasLateStart = arrivalPair != CollegeArrivalPair.FIRST,
            hasFewerPairs = pairCount in 1..2
        )
    }

    fun mergeScheduleWithCustomClubs(
        lessons: List<LessonScheduleItem>,
        dateStr: String,
        clubs: List<CustomClubItem>
    ): List<LessonScheduleItem> {
        val dow = isoDayOfWeekFromDate(dateStr) ?: return lessons
        val matchingClubs = clubs.filter { it.isEnabled && dow in it.daysOfWeek && it.title.isNotBlank() }
        if (matchingClubs.isEmpty()) return lessons

        val clubItems = matchingClubs.map { club ->
            val start = club.startTime.trim().ifBlank { "16:50" }
            val end = club.endTime.trim()
            LessonScheduleItem(
                id = "custom_club_${club.id}_$dateStr",
                subject = club.title.trim(),
                subjectId = 0L,
                date = dateStr,
                lessonNumber = 0,
                startTime = start,
                endTime = end,
                room = club.room.trim(),
                teacherName = club.teacher.trim(),
                source = SOURCE_CUSTOM_CLUB
            )
        }

        return (lessons + clubItems).sortedBy { lesson ->
            parseTimeMinutes(lesson.startTime) ?: 0
        }
    }

    fun notesForLesson(
        notes: List<LessonNoteItem>,
        subject: String,
        dateStr: String
    ): List<LessonNoteItem> {
        val targetKey = LessonNoteItem.normalizeSubjectKey(subject)
        if (targetKey.isBlank()) return emptyList()
        val cleanDate = dateStr.substringBefore("T").trim()
        return notes.filter { note ->
            val noteKey = note.subjectKey.ifBlank { LessonNoteItem.normalizeSubjectKey(note.subject) }
            if (noteKey != targetKey) return@filter false
            when (note.type) {
                LessonNoteType.PERMANENT, LessonNoteType.COMBINED -> true
                LessonNoteType.REMINDER -> cleanDate.isNotBlank() && note.targetDate?.substringBefore("T")?.trim() == cleanDate
            }
        }
    }

    fun computeReminderTriggerMillis(
        targetDate: String,
        lessonStartTime: String?,
        amount: Int,
        unit: ReminderUnit,
        customTriggerAtMillis: Long? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (customTriggerAtMillis != null && customTriggerAtMillis > 0L) {
            return customTriggerAtMillis
        }
        val date = try {
            LocalDate.parse(targetDate.substringBefore("T").trim())
        } catch (_: Exception) {
            return null
        }
        val mins = parseTimeMinutes(lessonStartTime) ?: (8 * 60 + 30)
        val lessonDateTime = LocalDateTime.of(date, LocalTime.of(mins / 60, mins % 60))
        val clampedAmount = amount.coerceAtLeast(1).toLong()
        val triggerDateTime = when (unit) {
            ReminderUnit.MINUTES -> lessonDateTime.minusMinutes(clampedAmount)
            ReminderUnit.HOURS -> lessonDateTime.minusHours(clampedAmount)
            ReminderUnit.DAYS -> lessonDateTime.minusDays(clampedAmount)
        }
        return triggerDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    fun findNextReminderForNote(
        note: LessonNoteItem,
        weekSchedule: Map<String, List<LessonScheduleItem>>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduledNoteReminder? {
        return when (note.type) {
            LessonNoteType.PERMANENT -> null
            LessonNoteType.REMINDER -> {
                val date = note.targetDate?.takeIf { it.isNotBlank() } ?: return null
                val triggerMs = computeReminderTriggerMillis(
                    targetDate = date,
                    lessonStartTime = note.lessonStartTime,
                    amount = note.reminderOffsetAmount,
                    unit = note.reminderOffsetUnit,
                    customTriggerAtMillis = note.customTriggerAtMillis,
                    zoneId = zoneId
                ) ?: return null
                if (triggerMs <= nowMillis) return null
                ScheduledNoteReminder(
                    note = note,
                    triggerAtMillis = triggerMs,
                    occurrenceDate = date,
                    occurrenceStartTime = note.lessonStartTime.orEmpty()
                )
            }
            LessonNoteType.COMBINED -> {
                if (!note.remindEveryOccurrence) {
                    val date = note.targetDate?.takeIf { it.isNotBlank() } ?: return null
                    val triggerMs = computeReminderTriggerMillis(
                        targetDate = date,
                        lessonStartTime = note.lessonStartTime,
                        amount = note.reminderOffsetAmount,
                        unit = note.reminderOffsetUnit,
                        customTriggerAtMillis = note.customTriggerAtMillis,
                        zoneId = zoneId
                    ) ?: return null
                    if (triggerMs <= nowMillis) return null
                    return ScheduledNoteReminder(
                        note = note,
                        triggerAtMillis = triggerMs,
                        occurrenceDate = date,
                        occurrenceStartTime = note.lessonStartTime.orEmpty()
                    )
                }

                val noteKey = note.subjectKey.ifBlank { LessonNoteItem.normalizeSubjectKey(note.subject) }
                val candidates = mutableListOf<ScheduledNoteReminder>()

                // Check cached schedule occurrences
                weekSchedule.entries.sortedBy { it.key }.forEach { (dateKey, dayLessons) ->
                    dayLessons.filter {
                        !it.isCanceled && LessonNoteItem.normalizeSubjectKey(it.subject) == noteKey
                    }.forEach { lesson ->
                        val triggerMs = computeReminderTriggerMillis(
                            targetDate = dateKey,
                            lessonStartTime = lesson.startTime.ifBlank { note.lessonStartTime },
                            amount = note.reminderOffsetAmount,
                            unit = note.reminderOffsetUnit,
                            zoneId = zoneId
                        )
                        if (triggerMs != null && triggerMs > nowMillis) {
                            candidates.add(
                                ScheduledNoteReminder(
                                    note = note,
                                    triggerAtMillis = triggerMs,
                                    occurrenceDate = dateKey,
                                    occurrenceStartTime = lesson.startTime
                                )
                            )
                        }
                    }
                }

                // Fallback to explicit targetDate if schedule has no future entries yet
                if (candidates.isEmpty() && !note.targetDate.isNullOrBlank()) {
                    val triggerMs = computeReminderTriggerMillis(
                        targetDate = note.targetDate,
                        lessonStartTime = note.lessonStartTime,
                        amount = note.reminderOffsetAmount,
                        unit = note.reminderOffsetUnit,
                        customTriggerAtMillis = note.customTriggerAtMillis,
                        zoneId = zoneId
                    )
                    if (triggerMs != null && triggerMs > nowMillis) {
                        candidates.add(
                            ScheduledNoteReminder(
                                note = note,
                                triggerAtMillis = triggerMs,
                                occurrenceDate = note.targetDate,
                                occurrenceStartTime = note.lessonStartTime.orEmpty()
                            )
                        )
                    }
                }

                candidates.minByOrNull { it.triggerAtMillis }
            }
        }
    }

    fun formatOffsetLabel(amount: Int, unit: ReminderUnit): String {
        val unitText = when (unit) {
            ReminderUnit.MINUTES -> "мин"
            ReminderUnit.HOURS -> when {
                amount % 100 in 11..14 -> "ч"
                amount % 10 == 1 -> "час"
                amount % 10 in 2..4 -> "часа"
                else -> "ч"
            }
            ReminderUnit.DAYS -> when {
                amount % 100 in 11..14 -> "дн."
                amount % 10 == 1 -> "день"
                amount % 10 in 2..4 -> "дня"
                else -> "дн."
            }
        }
        return "за $amount $unitText"
    }

    fun collectTomorrowCdzItems(
        homeworkList: List<HomeworkItem>,
        weekSchedule: Map<String, List<LessonScheduleItem>>,
        tomorrowIso: String,
        includeDone: Boolean = false
    ): List<TomorrowCdzEntry> {
        val result = mutableListOf<TomorrowCdzEntry>()
        val seenKeys = mutableSetOf<String>()

        homeworkList.forEach { hw ->
            val targetDate = hw.rawTargetDate.substringBefore("T").trim()
            val dueDate = hw.rawDueDate.substringBefore("T").trim()
            val matchesTomorrow = targetDate == tomorrowIso || dueDate == tomorrowIso
            val hasCdz = hw.hasDigitalTest || hw.testMaterials.isNotEmpty()
            if (matchesTomorrow && hasCdz && (includeDone || !hw.isDone)) {
                val title = hw.testMaterials.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    ?: hw.description.trim().ifBlank { "Тест ЦДЗ" }
                val key = "${hw.subject.trim().lowercase()}|${title.trim().lowercase()}"
                if (seenKeys.add(key)) {
                    result.add(TomorrowCdzEntry(subject = hw.subject.trim().ifBlank { "Предмет" }, title = title))
                }
            }
        }

        weekSchedule[tomorrowIso].orEmpty().forEach { lesson ->
            if (!lesson.isCanceled && lesson.testMaterials.isNotEmpty()) {
                lesson.testMaterials.forEach { testMat ->
                    if (includeDone || !testMat.isDone) {
                        val title = testMat.title.trim().ifBlank { "Тест ЦДЗ" }
                        val key = "${lesson.subject.trim().lowercase()}|${title.lowercase()}"
                        if (seenKeys.add(key)) {
                            result.add(TomorrowCdzEntry(subject = lesson.subject.trim().ifBlank { "Предмет" }, title = title))
                        }
                    }
                }
            }
        }

        return result
    }

    fun formatDurationUntil(targetMillis: Long, nowMillis: Long): String {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return "время уже прошло"
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val mins = totalMinutes % 60
        return buildString {
            append("через ")
            if (days > 0) append("${days} д ")
            if (hours > 0) append("${hours} ч ")
            if (days == 0L && mins > 0) append("${mins} мин")
            if (days == 0L && hours == 0L && mins == 0L) append("< 1 мин")
        }.trim()
    }
}
