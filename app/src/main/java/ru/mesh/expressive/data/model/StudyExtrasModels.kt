package ru.mesh.expressive.data.model

import java.util.Locale
import java.util.UUID

enum class LessonNoteType {
    REMINDER,   // Заметка с напоминанием на конкретную дату
    PERMANENT,  // Перманентная заметка, привязанная к предмету
    COMBINED    // Перманентная + напоминание
}

enum class ReminderUnit(val shortLabel: String) {
    MINUTES("мин"),
    HOURS("ч"),
    DAYS("дн")
}

data class LessonNoteItem(
    val id: String = UUID.randomUUID().toString(),
    val subject: String = "",
    val subjectKey: String = normalizeSubjectKey(subject),
    val targetDate: String? = null,
    val lessonStartTime: String? = null,
    val text: String = "",
    val type: LessonNoteType = LessonNoteType.REMINDER,
    val reminderOffsetAmount: Int = 1,
    val reminderOffsetUnit: ReminderUnit = ReminderUnit.HOURS,
    val remindEveryOccurrence: Boolean = true,
    val customTriggerAtMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun normalizeSubjectKey(subject: String): String {
            return subject.trim().lowercase(Locale.getDefault())
        }
    }
}

data class CustomClubItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val daysOfWeek: Set<Int> = emptySet(), // ISO 1 = ПН .. 7 = ВС
    val startTime: String = "16:50",
    val endTime: String = "18:20",
    val room: String = "",
    val teacher: String = "",
    val isEnabled: Boolean = true
)
