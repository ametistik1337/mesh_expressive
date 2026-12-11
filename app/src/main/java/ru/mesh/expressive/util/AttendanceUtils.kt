package ru.mesh.expressive.util

import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.SchoolVisitRecord
import ru.mesh.expressive.data.remote.AttendanceLessonItemDTO

/**
 * Группирует проходы по дню, сохраняя все посещения и порядок, в котором их
 * вернул API.
 *
 * За день может быть несколько входов/выходов (например, ребёнок уходил и
 * возвращался), поэтому нельзя оставлять только последний проход.
 */
internal fun groupVisitsByDate(
    visits: List<SchoolVisitRecord>
): Map<String, List<SchoolVisitRecord>> =
    visits
        .filter { it.rawDate.isNotBlank() }
        .groupBy { it.rawDate }

/**
 * Сопоставляет конкретный урок в расписании с записью об отсутствии из API посещаемости.
 *
 * Не допускает переноса отметки «Н» на другой урок того же предмета в тот же день,
 * если у записи об отсутствии указан другой `scheduleItemId` или другое время начала.
 */
internal fun matchMissedLessonForScheduleItem(
    lesson: LessonScheduleItem,
    missedLessons: List<AttendanceLessonItemDTO>,
    dayLessons: List<LessonScheduleItem>
): AttendanceLessonItemDTO? {
    if (missedLessons.isEmpty()) return null

    fun LessonScheduleItem.matchesScheduleId(sid: Long): Boolean =
        id == sid.toString() ||
            id.endsWith("_$sid") ||
            mergedLessons?.any { it.id == sid.toString() || it.id.endsWith("_$sid") } == true

    fun LessonScheduleItem.matchesSubject(missed: AttendanceLessonItemDTO): Boolean {
        val byName = !missed.subjectName.isNullOrBlank() &&
            subject.equals(missed.subjectName, ignoreCase = true)
        val byId = missed.subjectId != null && missed.subjectId > 0L && subjectId == missed.subjectId
        return byName || byId
    }

    // 1. Точное сопоставление по scheduleItemId
    missedLessons.firstOrNull { missed ->
        val sid = missed.scheduleItemId
        sid != null && sid > 0L && lesson.matchesScheduleId(sid)
    }?.let { return it }

    // Если у урока есть собственный числовой ID из расписания, запись с другим
    // положительным scheduleItemId относится строго к другому уроку.
    val lessonHasNumericId = lesson.id.toLongOrNull() != null ||
        lesson.mergedLessons?.any { it.id.toLongOrNull() != null } == true

    // 2. Сопоставление по времени начала и предмету
    val lessonStartNorm = lesson.startTime.trim().take(5)
    if (lessonStartNorm.length == 5) {
        missedLessons.firstOrNull { missed ->
            val sid = missed.scheduleItemId
            val incompatibleSid = lessonHasNumericId && sid != null && sid > 0L
            if (incompatibleSid) return@firstOrNull false

            val missedStartNorm = missed.beginTime?.trim()?.take(5).orEmpty()
            missedStartNorm.length == 5 &&
                lessonStartNorm == missedStartNorm &&
                (missed.subjectName.isNullOrBlank() && (missed.subjectId == null || missed.subjectId <= 0L) ||
                    lesson.matchesSubject(missed))
        }?.let { return it }
    }

    // 3. Fallback только по предмету разрешён лишь тогда, когда в записи об отсутствии
    // нет ни scheduleItemId, ни beginTime, и в этот день ровно один урок данного предмета.
    return missedLessons.firstOrNull { missed ->
        val hasSid = missed.scheduleItemId != null && missed.scheduleItemId > 0L
        val hasBeginTime = !missed.beginTime.isNullOrBlank()
        if (hasSid || hasBeginTime) return@firstOrNull false
        if (!lesson.matchesSubject(missed)) return@firstOrNull false

        dayLessons.count { it.matchesSubject(missed) } == 1
    }
}
