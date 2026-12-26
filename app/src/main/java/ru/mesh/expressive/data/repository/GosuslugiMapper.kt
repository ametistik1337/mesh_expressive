package ru.mesh.expressive.data.repository

import com.google.gson.Gson
import ru.mesh.expressive.data.model.AttendanceDayRecord
import ru.mesh.expressive.data.model.AttendanceSummary
import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.model.CorePeriodItemDTO
import ru.mesh.expressive.data.model.HomeworkAttachmentItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonMaterialItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.MissedLessonItem
import ru.mesh.expressive.data.model.PeriodScheduleItemDTO
import ru.mesh.expressive.data.model.PortfolioAchievementItem
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.data.model.StudyPeriodOption
import ru.mesh.expressive.data.model.SubjectPeriodInfo
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.data.remote.EpguClassDto
import ru.mesh.expressive.data.remote.EpguCollegeHomeworkDto
import ru.mesh.expressive.data.remote.EpguCollegeLessonDto
import ru.mesh.expressive.data.remote.EpguCollegeMarkDto
import ru.mesh.expressive.data.remote.EpguDatamartResponse
import ru.mesh.expressive.data.remote.EpguGtoDto
import ru.mesh.expressive.data.remote.EpguHomeworkDto
import ru.mesh.expressive.data.remote.EpguLessonDto
import ru.mesh.expressive.data.remote.EpguMarkDto
import ru.mesh.expressive.data.remote.EpguOlympiadDto
import ru.mesh.expressive.data.remote.EpguPeriodMarkDto
import ru.mesh.expressive.data.remote.EpguStatSubjectDto
import ru.mesh.expressive.data.remote.EpguStudentInfoDto
import ru.mesh.expressive.data.remote.EpguTeachingStaffDto
import ru.mesh.expressive.data.remote.EpguVolunteerDto
import ru.mesh.expressive.data.remote.EpguYearMarkDto
import ru.mesh.expressive.data.remote.RegionRegistry
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object GosuslugiMapper {
    private val gson = Gson()
    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun <T> extractItems(
        responses: List<EpguDatamartResponse>,
        objType: String,
        clazz: Class<T>
    ): List<T> {
        val dedupMap = LinkedHashMap<String, T>()
        val unkeyedResult = mutableListOf<T>()
        for (resp in responses) {
            if (resp.objType != objType) continue
            if (resp.dataStatus.equals("error", ignoreCase = true)) {
                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                    "EPGU_MAP",
                    "datamart error status for obj_type=$objType, interval=${resp.intervalId}"
                )
                continue
            }
            val items = resp.data ?: continue
            for (jsonObj in items) {
                val action = jsonObj.get("obj_action")?.takeIf { !it.isJsonNull }?.asString
                val itemKey = jsonObj.get("marks_id")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                    ?: jsonObj.get("object_id")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                if (action.equals("delete", ignoreCase = true)) {
                    if (itemKey != null) {
                        dedupMap.remove(itemKey)
                    }
                    continue
                }
                try {
                    val parsed = gson.fromJson(jsonObj, clazz)
                    if (itemKey != null) {
                        dedupMap[itemKey] = parsed
                    } else {
                        unkeyedResult.add(parsed)
                    }
                } catch (e: Exception) {
                    ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                        "EPGU_MAP",
                        "Failed to parse $objType: ${e.javaClass.simpleName}: ${e.message}"
                    )
                }
            }
        }
        return if (unkeyedResult.isEmpty()) dedupMap.values.toList()
        else if (dedupMap.isEmpty()) unkeyedResult
        else dedupMap.values.toList() + unkeyedResult
    }

    fun mapStudentProfile(
        student: EpguStudentInfoDto,
        classes: List<EpguClassDto> = emptyList(),
        gpa: Double = 0.0,
        avatarUrl: String? = null,
        isCollege: Boolean = false
    ): StudentProfile {
        val activeClass = classes.maxByOrNull { it.academYear ?: 0 }
        val classNum = activeClass?.classNum ?: 0
        val classLetter = activeClass?.classLetter?.trim().orEmpty()
        val className = when {
            classNum > 0 -> "$classNum$classLetter"
            isCollege -> "СПО"
            else -> ""
        }
        val regionTitle = RegionRegistry.currentRegion.shortName.takeIf { it.isNotBlank() }
        val schoolTitle = when {
            isCollege && regionTitle != null -> "Госуслуги СПО • $regionTitle"
            regionTitle != null && RegionRegistry.currentRegion.rgn != RegionRegistry.REGION_GOSUSLUGI_RF ->
                "Моя школа • $regionTitle"
            else -> "Госуслуги Моя школа"
        }

        return StudentProfile(
            id = student.studentId,
            profileId = student.studentId.toLongOrNull() ?: 0L,
            personId = student.kidId?.toLongOrNull() ?: 0L,
            contingentGuid = student.studentOid.orEmpty(),
            classUid = activeClass?.classId.orEmpty(),
            classUnitId = activeClass?.classId?.toLongOrNull() ?: 0L,
            classLevelId = classNum,
            firstName = student.firstName.orEmpty(),
            lastName = student.lastName.orEmpty(),
            middleName = student.middleName.orEmpty(),
            className = className,
            schoolName = schoolTitle,
            gpa = gpa,
            avatarUrl = avatarUrl
        )
    }

    fun convertCollegeLessons(items: List<EpguCollegeLessonDto>): List<EpguLessonDto> =
        items.map { c ->
            val roomLabel = listOfNotNull(
                c.room?.takeIf { it.isNotBlank() },
                c.campusName?.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { null }
            val skipType = when {
                c.skipLesson != true && c.skippingId.isNullOrBlank() -> null
                c.skipRespectful == true -> 2
                else -> 3
            }
            EpguLessonDto(
                lessonId = c.lessonId,
                subjectName = c.subjectName,
                room = roomLabel,
                startDatetime = c.startDatetime,
                endDatetime = c.endDatetime,
                isDistant = c.isDistant,
                link = c.link,
                firstName = c.firstName,
                lastName = c.lastName,
                patronymic = c.patronymic,
                lessonType = c.lessonType,
                skippingId = c.skippingId ?: if (c.skipLesson == true) "college_skip" else null,
                skipDate = c.skipDate,
                typeValue = skipType,
                createDatetime = c.createDatetime,
                active = c.active
            )
        }

    fun convertCollegeHomeworks(items: List<EpguCollegeHomeworkDto>): List<EpguHomeworkDto> =
        items.map { c ->
            EpguHomeworkDto(
                homeworksId = c.homeworksId,
                subjectId = c.subjectId,
                subjectName = c.subjectName,
                description = c.description,
                planReadyDate = c.planReadyDate,
                issueLessonId = c.issueLessonId,
                readyLessonId = c.readyLessonId,
                createDatetime = c.createDatetime,
                materials = c.materials
            )
        }

    fun convertCollegeMarks(items: List<EpguCollegeMarkDto>): List<EpguMarkDto> =
        items.map { c ->
            EpguMarkDto(
                marksId = c.marksId,
                studentId = c.studentId,
                periodId = c.periodId,
                lessonId = c.lessonId,
                subjectName = c.subjectName,
                markDate = c.markDate,
                correctionMaybe = c.correctionMaybe,
                correctionDate = c.correctionDate,
                workKind = c.workKind ?: c.practicType,
                workName = c.workName,
                markValue1 = c.markValue1,
                workTypeValue = c.workTypeValue,
                createDatetime = c.createDatetime
            )
        }

    fun mapAttendance(lessons: List<EpguLessonDto>): AttendanceSummary {
        val activeLessons = lessons.filter { it.active != false }
        val grouped = activeLessons
            .filter { !it.skippingId.isNullOrBlank() }
            .groupBy { extractDate(it.skipDate ?: it.startDatetime) }
            .filterKeys { it.isNotBlank() }
        val dayRecords = grouped.entries.sortedByDescending { it.key }.map { (date, skipped) ->
            val missedLessons = skipped.mapIndexed { idx, dto ->
                val reason = when (dto.typeValue) {
                    1 -> "Болезнь"
                    2 -> "Уважительная причина"
                    3 -> "Неуважительная причина"
                    4 -> "Опоздание"
                    else -> "Пропуск"
                }
                MissedLessonItem(
                    lessonNumber = idx + 1,
                    subjectName = dto.subjectName.orEmpty().ifBlank { "Урок" },
                    timeStr = "${extractTime(dto.startDatetime)}—${extractTime(dto.endDatetime)}".trim('—'),
                    theme = dto.theme.orEmpty(),
                    reason = reason,
                    description = "",
                    isExcused = dto.typeValue == 1 || dto.typeValue == 2
                )
            }
            val excused = missedLessons.all { it.isExcused }
            val hasIllness = skipped.any { it.typeValue == 1 }
            AttendanceDayRecord(
                rawDate = date,
                dateFormatted = date,
                missedLessons = missedLessons,
                hasIllness = hasIllness,
                isExcused = excused,
                summary = if (excused) "Уважительный пропуск" else "Пропуск"
            )
        }
        val totalSkipped = dayRecords.sumOf { it.missedLessons.size }
        val totalLessons = activeLessons.size
        val attendedLessons = (totalLessons - totalSkipped).coerceAtLeast(0)
        val pct = if (totalLessons > 0) (attendedLessons.toDouble() / totalLessons) * 100.0 else 100.0
        return AttendanceSummary(
            totalLessons = totalLessons,
            attendedLessons = attendedLessons,
            excusedAbsences = dayRecords.count { it.isExcused },
            unexcusedAbsences = dayRecords.count { !it.isExcused },
            percentage = pct,
            totalAbsenceLessons = totalSkipped,
            illnessAbsences = dayRecords.count { it.hasIllness },
            days = dayRecords
        )
    }

    fun mapDspAchievements(
        gtoList: List<EpguGtoDto>,
        volunteerList: List<EpguVolunteerDto>,
        olympiadsList: List<EpguOlympiadDto>
    ): List<PortfolioAchievementItem> {
        val items = mutableListOf<PortfolioAchievementItem>()
        var nextId = 1L

        gtoList.flatMap { it.events.orEmpty() }.forEach { ev ->
            val title = ev.gtoType?.takeIf { it.isNotBlank() } ?: "ГТО"
            items.add(
                PortfolioAchievementItem(
                    id = nextId++,
                    title = title,
                    category = "Спорт (ГТО)",
                    level = ev.gtoAgeLevel.orEmpty().ifBlank { "Всероссийский" },
                    type = "Знак ГТО",
                    date = ev.gtoPassYear?.let { "$it-01-01" }.orEmpty(),
                    organization = ev.gtoPassOrganization.orEmpty(),
                    resultText = ev.gtoLicense.orEmpty(),
                    isVerified = true
                )
            )
        }

        volunteerList.flatMap { it.events.orEmpty() }.forEach { ev ->
            val hours = ev.verifiedHours ?: ev.workedHours
            items.add(
                PortfolioAchievementItem(
                    id = nextId++,
                    title = ev.eventName.orEmpty().ifBlank { "Волонтёрство" },
                    category = "Волонтёрство",
                    type = ev.eventType.orEmpty().ifBlank { "Мероприятие" },
                    date = extractDate(ev.dateStart),
                    endDate = extractDate(ev.dateEnd),
                    resultText = hours?.let { "${it.toInt()} ч." }.orEmpty(),
                    isVerified = (ev.verifiedHours ?: 0.0) > 0.0
                )
            )
        }

        olympiadsList.flatMap { it.events.orEmpty() }.forEach { ev ->
            items.add(
                PortfolioAchievementItem(
                    id = nextId++,
                    title = ev.eventName.orEmpty().ifBlank { "Олимпиада" },
                    category = "Олимпиады",
                    level = ev.eventLevel.orEmpty().ifBlank { "Региональный" },
                    type = ev.eventType.orEmpty().ifBlank { "Олимпиада" },
                    date = ev.studyYear.orEmpty(),
                    resultText = ev.eventAchievement.orEmpty(),
                    subjects = listOfNotNull(ev.eventSubject?.takeIf { it.isNotBlank() }),
                    isVerified = true,
                    isOlympiad = true
                )
            )
        }

        return items
    }

    fun buildTeacherMapFromStaff(staffList: List<EpguTeachingStaffDto>): Map<String, String> {
        val result = mutableMapOf<String, String>()
        staffList.flatMap { it.teachingStaff.orEmpty() }.forEach { t ->
            val subject = t.name?.trim().orEmpty()
            val fio = listOfNotNull(
                t.lastName?.trim()?.takeIf { it.isNotEmpty() },
                t.firstName?.trim()?.takeIf { it.isNotEmpty() },
                t.patronymic?.trim()?.takeIf { it.isNotEmpty() }
            ).joinToString(" ")
            if (subject.isNotBlank() && fio.isNotBlank()) {
                result.putIfAbsent(subject, fio)
            }
        }
        return result
    }

    fun mapLessons(
        lessons: List<EpguLessonDto>,
        marks: List<EpguMarkDto> = emptyList(),
        homeworks: List<EpguHomeworkDto> = emptyList()
    ): List<LessonScheduleItem> {
        val marksByLesson = marks.filter { !it.lessonId.isNullOrBlank() }.groupBy { it.lessonId!! }
        val hwByLesson = homeworks.filter { !it.readyLessonId.isNullOrBlank() }.groupBy { it.readyLessonId!! }

        val groupedByDate = lessons
            .filter { it.active != false }
            .sortedBy { it.startDatetime.orEmpty() }
            .groupBy { extractDate(it.startDatetime) }

        val result = mutableListOf<LessonScheduleItem>()
        for ((date, rawDayLessons) in groupedByDate) {
            val dedupedGroups = rawDayLessons.groupBy { dto ->
                Triple(
                    extractTime(dto.startDatetime),
                    extractTime(dto.endDatetime),
                    dto.subjectName.orEmpty().trim().lowercase()
                )
            }.values.toList()

            dedupedGroups.forEachIndexed { index, groupDtos ->
                val dto = groupDtos.firstOrNull { !it.lessonId.isNullOrBlank() && (!marksByLesson[it.lessonId].isNullOrEmpty() || !hwByLesson[it.lessonId].isNullOrEmpty()) }
                    ?: groupDtos.first()
                val allLessonIds = groupDtos.mapNotNull { it.lessonId?.takeIf(String::isNotBlank) }.distinct()
                val lessonId = dto.lessonId.orEmpty()
                val lessonMarks = allLessonIds.flatMap { marksByLesson[it].orEmpty() }
                val firstMark = lessonMarks.firstOrNull()
                val parsedMark = parseMarkValue(firstMark)

                val lessonHws = allLessonIds.flatMap { hwByLesson[it].orEmpty() }
                val hwText = lessonHws
                    .flatMap { it.description.orEmpty().lines() }
                    .map { it.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString("\n")
                    .ifBlank { null }

                val fileMaterials = lessonHws.flatMap { hw ->
                    hw.materials.orEmpty().map { att ->
                        LessonMaterialItem(
                            title = att.name ?: "Файл",
                            typeName = "Файл",
                            url = att.link,
                            sizeText = att.size?.let { "${(it / 1024.0).toLong().coerceAtLeast(1L)} КБ" },
                            isFile = true
                        )
                    }
                }
                val testMaterials = lessonHws.flatMap { hw ->
                    hw.additionalContent.orEmpty().map { mat ->
                        LessonMaterialItem(
                            title = mat.materialName ?: "Материал",
                            typeName = "Материал",
                            url = mat.materialUrl,
                            isFile = false
                        )
                    }
                }

                val teacherName = listOfNotNull(
                    dto.lastName?.trim()?.takeIf { it.isNotEmpty() },
                    dto.firstName?.trim()?.takeIf { it.isNotEmpty() },
                    dto.patronymic?.trim()?.takeIf { it.isNotEmpty() }
                ).joinToString(" ")

                val attendance = when {
                    dto.skippingId.isNullOrBlank() -> AttendanceType.PRESENT
                    dto.typeValue == 1 -> AttendanceType.ABSENT_ILLNESS
                    dto.typeValue == 2 -> AttendanceType.ABSENT_EXCUSED
                    dto.typeValue == 3 -> AttendanceType.ABSENT_UNEXCUSED
                    dto.typeValue == 4 -> AttendanceType.LATE
                    else -> AttendanceType.ABSENT_EXCUSED
                }

                result.add(
                    LessonScheduleItem(
                        id = lessonId,
                        subject = dto.subjectName.orEmpty(),
                        subjectId = dto.subjectId?.toLongOrNull() ?: 0L,
                        date = date,
                        lessonNumber = index + 1,
                        startTime = extractTime(dto.startDatetime),
                        endTime = extractTime(dto.endDatetime),
                        room = dto.room.orEmpty(),
                        teacherName = teacherName,
                        isCanceled = dto.active == false,
                        attendanceStatus = attendance,
                        mark = parsedMark.numericValue,
                        rawMark = parsedMark.rawValue,
                        isPoint = parsedMark.isPoint,
                        pointDate = firstMark?.correctionDate,
                        markId = firstMark?.marksId?.toLongOrNull(),
                        markWeight = firstMark?.weight?.toDoubleOrNull() ?: 1.0,
                        markComment = firstMark?.comment,
                        markControlForm = firstMark?.workKind ?: firstMark?.workName,
                        markCreatedAt = firstMark?.createDatetime,
                        homework = hwText,
                        topic = dto.theme,
                        testMaterials = testMaterials,
                        fileMaterials = fileMaterials,
                        materialsCount = fileMaterials.size + testMaterials.size
                    )
                )
            }
        }
        return result
    }

    private fun deduplicateHomeworkText(raw: String?): String {
        return raw.orEmpty()
            .lines()
            .map { it.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n")
    }

    fun mapHomeworks(homeworks: List<EpguHomeworkDto>): List<HomeworkItem> {
        return homeworks.map { dto ->
            val dueDate = extractDate(dto.planReadyDate)
            val assignedDate = extractDate(dto.createDatetime)
            val attachments = dto.materials.orEmpty().map { att ->
                HomeworkAttachmentItem(
                    id = att.id?.toLongOrNull(),
                    name = att.name.orEmpty(),
                    url = att.link.orEmpty()
                )
            }
            val materials = dto.additionalContent.orEmpty().map { mat ->
                LessonMaterialItem(
                    title = mat.materialName ?: "Материал",
                    typeName = "Материал",
                    url = mat.materialUrl,
                    isFile = false
                )
            }
            val firstUrl = materials.firstOrNull { !it.url.isNullOrBlank() }?.url

            HomeworkItem(
                id = dto.homeworksId.orEmpty(),
                lessonId = dto.readyLessonId?.toLongOrNull() ?: dto.issueLessonId?.toLongOrNull(),
                subject = dto.subjectName.orEmpty(),
                subjectId = dto.subjectId?.toLongOrNull() ?: 0L,
                description = deduplicateHomeworkText(dto.description),
                date = dueDate,
                dueDate = dueDate,
                isDone = false,
                hasDigitalTest = !firstUrl.isNullOrBlank(),
                digitalTestUrl = firstUrl,
                createdAt = dto.createDatetime,
                attachments = attachments,
                teacherFiles = materials,
                materialsCount = attachments.size + materials.size,
                rawDueDate = dto.planReadyDate.orEmpty(),
                rawTargetDate = dto.planReadyDate.orEmpty(),
                targetDate = dueDate,
                assignedDate = assignedDate
            )
        }.distinctBy { item ->
            if (item.lessonId != null && item.description.isNotBlank()) {
                "${item.lessonId}|${item.subject.trim()}|${item.description.trim()}"
            } else {
                item.id.ifBlank { "${item.date}|${item.subject}|${item.description}" }
            }
        }
    }

    fun mapMarks(
        marks: List<EpguMarkDto>,
        targetStudentId: String? = null,
        lessonSubjectById: Map<String, String> = emptyMap(),
        subjectNameById: Map<String, String> = emptyMap()
    ): List<MarkItem> {
        val filterByStudentId = !targetStudentId.isNullOrBlank() &&
            marks.any { it.studentId.equals(targetStudentId, ignoreCase = true) }
        return marks.mapNotNull { dto ->
            if (filterByStudentId && !dto.studentId.isNullOrBlank() &&
                !dto.studentId.equals(targetStudentId, ignoreCase = true)
            ) {
                return@mapNotNull null
            }
            val parsed = parseMarkValue(dto, targetStudentId)
            if (parsed.rawValue.isBlank()) return@mapNotNull null

            val resolvedSubject = dto.subjectName?.takeIf { it.isNotBlank() }
                ?: dto.lessonId?.let { lessonSubjectById[it] }
                ?: dto.subjectId?.let { subjectNameById[it] }
                ?: ""

            val numeric = parsed.numericValue ?: 0
            val markDate = extractDate(dto.markDate)
            MarkItem(
                id = dto.marksId.orEmpty(),
                subject = resolvedSubject,
                subjectId = dto.subjectId?.toLongOrNull() ?: 0L,
                value = numeric,
                rawValue = parsed.rawValue,
                isPoint = parsed.isPoint,
                pointDate = dto.correctionDate,
                weight = dto.weight?.toDoubleOrNull() ?: 1.0,
                date = markDate,
                topic = dto.workName.orEmpty(),
                isExam = false,
                controlFormName = dto.workKind,
                comment = dto.comment,
                createdAt = dto.createDatetime
            )
        }
    }

    fun mapSubjectSummaries(
        marks: List<EpguMarkDto>,
        periodMarks: List<EpguPeriodMarkDto> = emptyList(),
        yearMarks: List<EpguYearMarkDto> = emptyList(),
        lessons: List<EpguLessonDto> = emptyList(),
        staffTeachers: Map<String, String> = emptyMap(),
        statSubjects: List<EpguStatSubjectDto> = emptyList(),
        targetStudentId: String? = null
    ): List<SubjectSummary> {
        val lessonSubjectById = lessons
            .filter { !it.lessonId.isNullOrBlank() && !it.subjectName.isNullOrBlank() }
            .associate { it.lessonId!! to it.subjectName!! }
        val subjectNameById = lessons
            .filter { !it.subjectId.isNullOrBlank() && !it.subjectName.isNullOrBlank() }
            .associate { it.subjectId!! to it.subjectName!! }
        val mappedMarks = mapMarks(marks, targetStudentId, lessonSubjectById, subjectNameById)
        val markPeriodById = marks
            .filter { !it.marksId.isNullOrBlank() && !it.periodId.isNullOrBlank() }
            .associate { it.marksId!! to it.periodId!! }
        val marksBySubject = mappedMarks.groupBy { it.subject }

        val periodItemsBySubject = periodMarks
            .flatMap { it.periods.orEmpty() }
            .filter { !it.subjectName.isNullOrBlank() }
            .groupBy { it.subjectName!! }

        val yearBySubject = yearMarks
            .filter { !it.subjectName.isNullOrBlank() }
            .associateBy { it.subjectName!! }

        val statByPeriodAndSubject = mutableMapOf<Pair<String, String>, Double>()
        val statBySubject = mutableMapOf<String, Double>()
        for (stat in statSubjects) {
            val pid = stat.periodId?.takeIf { it.isNotBlank() }
            for (item in stat.student.orEmpty()) {
                val subjName = item.subjectName?.takeIf { it.isNotBlank() } ?: continue
                val value = item.fivepointTotal?.takeIf { it > 0.0 }
                    ?: parseFlexibleDouble(item.total)?.takeIf { it > 0.0 }
                    ?: continue
                if (pid != null) {
                    statByPeriodAndSubject[pid to subjName] = value
                }
                statBySubject[subjName] = value
            }
        }

        val teacherBySubject = lessons
            .filter { !it.subjectName.isNullOrBlank() && (!it.lastName.isNullOrBlank() || !it.firstName.isNullOrBlank()) }
            .associate { dto ->
                val name = listOfNotNull(
                    dto.lastName?.trim()?.takeIf { it.isNotEmpty() },
                    dto.firstName?.trim()?.takeIf { it.isNotEmpty() },
                    dto.patronymic?.trim()?.takeIf { it.isNotEmpty() }
                ).joinToString(" ")
                dto.subjectName!! to name
            }

        val allSubjects = (marksBySubject.keys + periodItemsBySubject.keys + yearBySubject.keys + statBySubject.keys)
            .filter { it.isNotBlank() }
            .sorted()

        return allSubjects.map { subject ->
            val subjMarks = marksBySubject[subject].orEmpty()
            val subjPeriodItems = periodItemsBySubject[subject].orEmpty()
            val subjYear = yearBySubject[subject]

            val avg = statBySubject[subject]?.takeIf { it > 0.0 } ?: computeWeightedAverage(subjMarks)

            val periods = subjPeriodItems.sortedBy { it.periodNum ?: 0 }.map { p ->
                val start = extractDate(p.periodStartDate)
                val end = extractDate(p.periodEndDate)
                val targetPeriodId = p.periodId?.takeIf { it.isNotBlank() }
                val pMarks = subjMarks.filter { m ->
                    val markPeriodId = markPeriodById[m.id]
                    val dateMatches = (start.isBlank() || m.date >= start) && (end.isBlank() || m.date <= end)
                    if (targetPeriodId != null && markPeriodId != null) {
                        markPeriodId == targetPeriodId ||
                            (m.date.isNotBlank() && start.isNotBlank() && end.isNotBlank() && dateMatches)
                    } else {
                        dateMatches
                    }
                }
                val serverPAvg = targetPeriodId?.let { statByPeriodAndSubject[it to subject] }?.takeIf { it > 0.0 }
                    ?: parseFlexibleDouble(p.recentPlan)?.takeIf { it > 0.0 }
                val pAvg = serverPAvg ?: computeWeightedAverage(pMarks)

                val num = p.periodNum ?: 1
                val typeLabel = formatPeriodTypeLabel(p.periodTypeValue)
                val title = "$num $typeLabel"
                val fixed = p.fact?.takeIf { it.isNotBlank() }
                SubjectPeriodInfo(
                    title = title,
                    average = pAvg,
                    value = fixed ?: p.recentPlan.orEmpty(),
                    fixedValue = fixed,
                    startDate = start,
                    endDate = end,
                    count = pMarks.size,
                    marks = pMarks
                )
            }

            val finalMark = subjYear?.finalFact?.takeIf { it.isNotBlank() }
                ?: subjYear?.fact?.takeIf { it.isNotBlank() }
                ?: periods.lastOrNull { !it.fixedValue.isNullOrBlank() }?.fixedValue

            SubjectSummary(
                subject = subject,
                subjectId = subjMarks.firstOrNull()?.subjectId ?: 0L,
                averageMark = avg,
                finalMark = finalMark,
                marks = subjMarks,
                periods = periods,
                teacher = teacherBySubject[subject] ?: staffTeachers[subject] ?: "Учитель предмета"
            )
        }
    }

    private fun parseFlexibleDouble(raw: String?): Double? =
        raw?.trim()?.replace(',', '.')?.toDoubleOrNull()

    private fun computeWeightedAverage(marks: List<MarkItem>): Double {
        val valid = marks.filter { (!it.isPoint || it.isPointExpired) && it.effectiveValue in 1..5 }
        if (valid.isEmpty()) return 0.0
        val totalW = valid.sumOf { it.weight }
        return if (totalW > 0.0) {
            valid.sumOf { it.effectiveValue * it.weight } / totalW
        } else {
            valid.map { it.effectiveValue }.average()
        }
    }

    private fun formatPeriodTypeLabel(rawType: String?): String {
        val trimmed = rawType?.trim().orEmpty()
        return when (trimmed) {
            "" -> "четверть"
            "0" -> "семестр"
            "1" -> "четверть"
            "2" -> "модуль"
            "3" -> "триместр"
            "4" -> "полугодие"
            else -> trimmed
        }
    }

    fun mapStudyPeriods(classes: List<EpguClassDto>): List<StudyPeriodOption> {
        val today = LocalDate.now().format(isoDateFormatter)
        val periods = classes.maxByOrNull { it.academYear ?: 0 }?.periods.orEmpty()
        return periods
            .filter { it.periodIsStudy != false }
            .sortedBy { it.periodNum ?: 0 }
            .map { p ->
                val num = p.periodNum ?: 1
                val start = extractDate(p.periodStartDate)
                val end = extractDate(p.periodEndDate)
                val typeLabel = formatPeriodTypeLabel(p.periodTypeValue)
                val isCurrent = start.isNotBlank() && end.isNotBlank() && today >= start && today <= end
                StudyPeriodOption(
                    id = p.periodId ?: num.toString(),
                    title = "$num $typeLabel",
                    shortTitle = "${num}ч",
                    startDate = start,
                    endDate = end,
                    isCurrent = isCurrent
                )
            }
    }

    fun mapCorePeriods(classes: List<EpguClassDto>): List<CorePeriodItemDTO> {
        val periods = classes.maxByOrNull { it.academYear ?: 0 }?.periods.orEmpty()
        return periods
            .sortedBy { it.periodNum ?: 0 }
            .map { p ->
                val num = p.periodNum ?: 1
                val typeLabel = formatPeriodTypeLabel(p.periodTypeValue)
                val isVac = p.periodIsStudy == false
                CorePeriodItemDTO(
                    id = p.periodId?.toLongOrNull() ?: num.toLong(),
                    name = if (isVac && !p.periodTypeValue.isNullOrBlank()) p.periodTypeValue else "$num $typeLabel",
                    beginDate = extractDate(p.periodStartDate).ifBlank { null },
                    endDate = extractDate(p.periodEndDate).ifBlank { null },
                    isVacation = isVac
                )
            }
    }

    fun mapPeriodSchedule(
        classes: List<EpguClassDto>,
        startDate: String,
        endDate: String
    ): List<PeriodScheduleItemDTO> {
        val periods = classes.maxByOrNull { it.academYear ?: 0 }?.periods.orEmpty()
        // В ru.gosuslugi.school (rq.c / HolidaysHolderImpl) периоды с period_is_study == false/null — это учебные периоды,
        // а каникулы определяются как промежутки между учебными периодами (внутри границ учебного года).
        val explicitVacationRanges = periods.filter {
            it.periodTypeValue?.contains("каникул", ignoreCase = true) == true
        }.mapNotNull { p ->
            val s = extractDate(p.periodStartDate)
            val e = extractDate(p.periodEndDate)
            if (s.isNotBlank() && e.isNotBlank()) Triple(s, e, p.periodTypeValue ?: "Каникулы") else null
        }

        val studyRanges = periods.filter {
            (it.periodIsStudy == false || it.periodIsStudy == null) &&
                it.periodTypeValue?.contains("каникул", ignoreCase = true) != true
        }.mapNotNull { p ->
            val s = extractDate(p.periodStartDate)
            val e = extractDate(p.periodEndDate)
            if (s.isNotBlank() && e.isNotBlank()) s to e else null
        }

        val yearMinStart = studyRanges.minOfOrNull { it.first }
        val yearMaxEnd = studyRanges.maxOfOrNull { it.second }

        val start = runCatching { LocalDate.parse(startDate.take(10)) }.getOrNull() ?: return emptyList()
        val end = runCatching { LocalDate.parse(endDate.take(10)) }.getOrNull() ?: return emptyList()
        if (end.isBefore(start)) return emptyList()

        val result = mutableListOf<PeriodScheduleItemDTO>()
        var cursor = start
        while (!cursor.isAfter(end)) {
            val dStr = cursor.format(isoDateFormatter)
            val explicitVac = explicitVacationRanges.firstOrNull { dStr >= it.first && dStr <= it.second }
            val inStudyRange = studyRanges.any { dStr >= it.first && dStr <= it.second }
            val betweenStudyPeriods = studyRanges.isNotEmpty() &&
                yearMinStart != null && yearMaxEnd != null &&
                dStr >= yearMinStart && dStr <= yearMaxEnd && !inStudyRange

            when {
                explicitVac != null -> {
                    result.add(PeriodScheduleItemDTO(date = dStr, type = "vacation", title = explicitVac.third))
                }
                betweenStudyPeriods -> {
                    result.add(PeriodScheduleItemDTO(date = dStr, type = "vacation", title = "Каникулы"))
                }
                else -> {
                    result.add(PeriodScheduleItemDTO(date = dStr, type = "workday", title = ""))
                }
            }
            cursor = cursor.plusDays(1)
        }
        return result
    }

    private data class ParsedMark(
        val numericValue: Int?,
        val rawValue: String,
        val isPoint: Boolean
    )

    private fun parseMarkValue(dto: EpguMarkDto?, targetStudentId: String? = null): ParsedMark {
        if (dto == null) return ParsedMark(null, "", false)
        val matchedTest = if (!targetStudentId.isNullOrBlank()) {
            dto.studentsTest?.firstOrNull { it.studentId == targetStudentId }
        } else null
        val raw = dto.markValue1?.trim()
            ?: matchedTest?.markValue1?.trim()
            ?: dto.studentsTest?.firstOrNull()?.markValue1?.trim()
            ?: ""
        if (raw.isBlank()) return ParsedMark(null, "", false)

        val isPoint = raw == "." || raw.endsWith(".") || (dto.correctionMaybe ?: 0) > 0
        val cleanNum = raw.removeSuffix(".").toIntOrNull()
        return ParsedMark(
            numericValue = cleanNum,
            rawValue = raw,
            isPoint = isPoint
        )
    }

    private fun extractDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.substringBefore("T").substringBefore(" ").trim()
    }

    private fun extractTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val timePart = when {
            raw.contains("T") -> raw.substringAfter("T")
            raw.contains(" ") -> raw.substringAfter(" ")
            else -> return ""
        }
        return timePart.take(5)
    }
}
