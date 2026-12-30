package ru.mesh.expressive.data.remote

import com.google.gson.JsonParser
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.repository.GosuslugiMapper

class RegionConfigAndGosuslugiTest {

    @After
    fun resetRegion() {
        RegionRegistry.setActiveRegion(RegionRegistry.REGION_MOSCOW)
        RegionRegistry.setCollegeRoleId("32")
        RegionRegistry.applyCampusCardOverride(CampusCardKind.AUTO)
    }

    @Test
    fun `fgis regions match decompiled domains and alternate codes`() {
        val kaluga = RegionRegistry.findById(40)
        assertEquals("https://education.admoblkaluga.ru", kaluga.apiSchoolUrl)
        assertEquals("https://dnevnik.admoblkaluga.ru", kaluga.apiBaseUrl)
        assertEquals("", kaluga.aupdRoleCookie)
        assertEquals("fgismobile", kaluga.fosSlug)
        assertTrue(kaluga.isRegionalFgisMesh)
        assertFalse(kaluga.supportsMoscowExclusiveFeatures)

        val mo = RegionRegistry.findById(50)
        assertEquals("https://authedu.mosreg.ru", mo.apiSchoolUrl)
        assertEquals("https://myschool.mosreg.ru", mo.apiBaseUrl)

        val tatarstan = RegionRegistry.findById(16)
        assertEquals("https://ms-edu.tatar.ru", tatarstan.apiSchoolUrl)
        assertEquals("https://school-edu.tatar.ru", tatarstan.apiBaseUrl)

        val dagestan = RegionRegistry.findById(5)
        assertEquals("https://myschool.05edu.ru", dagestan.apiSchoolUrl)
        assertEquals("https://education.05edu.ru", dagestan.apiBaseUrl)

        val tyumen = RegionRegistry.findById(72)
        assertEquals("https://myschool.72to.ru", tyumen.apiSchoolUrl)
        assertEquals("https://education.72to.ru", tyumen.apiBaseUrl)
        assertEquals("https://www.oao-tts.ru/ttshelp/getting/index.php", tyumen.transportStopListUrl)

        val yanaoByAlt = RegionRegistry.findById(189)
        assertEquals(89, yanaoByAlt.rgn)
        assertEquals("fgismobile_89", yanaoByAlt.fosSlug)

        val chechnyaByAlt = RegionRegistry.findById(195)
        assertEquals(20, chechnyaByAlt.rgn)
        assertEquals("fgismobile_95", chechnyaByAlt.fosSlug)
    }

    @Test
    fun `tatarstan uses obrkarta while moscow uses moskvenok`() {
        val tatarstan = RegionRegistry.findById(RegionRegistry.REGION_TATARSTAN)
        assertTrue(tatarstan.isTatarstanRegion)
        assertEquals("Обркарта", tatarstan.campusCardName)
        assertEquals("Карта «Обркарта»", tatarstan.campusCardTitle)
        assertEquals("https://lk.obrkarta.ru", tatarstan.campusCardCabinetUrl)
        assertEquals("https://lk.obrkarta.ru/replenish-obrcard", tatarstan.campusCardRechargeUrl)
        assertFalse(tatarstan.supportsCampusCardQr)

        val moscow = RegionRegistry.MOSCOW
        assertFalse(moscow.isTatarstanRegion)
        assertEquals("Москвёнок", moscow.campusCardName)
        assertEquals("https://newpay.mos.ru/services/PIP", moscow.campusCardRechargeUrl)
        assertTrue(moscow.supportsCampusCardQr)
    }

    @Test
    fun `manual card override wins over region default`() {
        RegionRegistry.applyCampusCardOverride(CampusCardKind.OBRKARTA)
        val moscow = RegionRegistry.MOSCOW
        assertEquals("Обркарта", moscow.campusCardName)
        assertEquals("https://lk.obrkarta.ru/replenish-obrcard", moscow.campusCardRechargeUrl)
        assertFalse(moscow.supportsCampusCardQr)

        RegionRegistry.applyCampusCardOverride(CampusCardKind.MOSKVENOK)
        val tatarstan = RegionRegistry.findById(RegionRegistry.REGION_TATARSTAN)
        assertEquals("Москвёнок", tatarstan.campusCardName)
        assertEquals("https://moskvenok.mos.ru/", tatarstan.campusCardCabinetUrl)
        assertFalse(tatarstan.supportsCampusCardQr)
    }

    @Test
    fun `qr login is available only in moscow school region`() {
        assertTrue(RegionRegistry.MOSCOW.supportsQrLogin)
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.supportsQrLogin)
        assertFalse(RegionRegistry.findById(50).supportsQrLogin)
        assertFalse(RegionRegistry.findById(RegionRegistry.REGION_GOSUSLUGI_RF).supportsQrLogin)
        assertFalse(RegionRegistry.findById(RegionRegistry.REGION_CUSTOM, "https://example.org").supportsQrLogin)
    }

    @Test
    fun `college and moscow regions expose correct subsystems and rewriteUrl targets`() {
        val college = RegionRegistry.setActiveRegion(RegionRegistry.REGION_MOSCOW_COLLEGE)
        assertTrue(college.isCollege)
        assertEquals("familypom", college.mesSubsystem)
        assertEquals("api/profeducation", college.ejApiPrefix)
        assertEquals("api/profeducation/eventcalendar", college.eventCalendarPrefix)
        assertEquals("59:32", college.aupdRoleCookie)
        assertEquals("mp_college", college.fosSlug)

        RegionRegistry.setActiveRegion(50)
        assertEquals(
            "https://authedu.mosreg.ru/api/ej/partners/v1/homeworks/launch",
            RegionRegistry.rewriteUrl("https://school.mos.ru/api/ej/partners/v1/homeworks/launch")
        )
        assertEquals(
            "https://myschool.mosreg.ru/diary/home",
            RegionRegistry.rewriteUrl("https://dnevnik.mos.ru/diary/home")
        )
    }

    @Test
    fun `kursk and other epgu regions use gosuslugi provider`() {
        val kursk = RegionRegistry.findById(46)
        assertTrue(kursk.isGosuslugiProvider)
        assertEquals("https://www.gosuslugi.ru", kursk.apiSchoolUrl)
        assertEquals("https://lk.gosuslugi.ru", kursk.apiBaseUrl)
        assertEquals("https://esia.gosuslugi.ru", kursk.authBaseUrl)
    }

    @Test
    fun `gosuslugi mapper converts college lessons marks and dsp achievements`() {
        val collegeLessons = listOf(
            EpguCollegeLessonDto(
                lessonId = "101",
                subjectName = "Алгоритмизация",
                room = "304",
                campusName = "Главный корпус",
                startDatetime = "2026-11-28T09:00:00",
                endDatetime = "2026-11-28T10:30:00",
                firstName = "Иван",
                lastName = "Петров",
                skipLesson = true,
                skipRespectful = false
            )
        )
        val convertedLessons = GosuslugiMapper.convertCollegeLessons(collegeLessons)
        val mappedLessons = GosuslugiMapper.mapLessons(convertedLessons)
        assertEquals(1, mappedLessons.size)
        assertEquals("304 • Главный корпус", mappedLessons[0].room)
        assertEquals(AttendanceType.ABSENT_UNEXCUSED, mappedLessons[0].attendanceStatus)

        val attendance = GosuslugiMapper.mapAttendance(convertedLessons)
        assertEquals(1, attendance.days.size)
        assertEquals(1, attendance.totalAbsenceLessons)
        assertEquals(1, attendance.unexcusedAbsences)

        val dsp = GosuslugiMapper.mapDspAchievements(
            gtoList = listOf(EpguGtoDto(events = listOf(EpguGtoEventDto(gtoType = "Золотой знак ГТО", gtoPassYear = 2025)))),
            volunteerList = listOf(EpguVolunteerDto(events = listOf(EpguVolunteerEventDto(eventName = "Эко-акция", verifiedHours = 6.0)))),
            olympiadsList = listOf(EpguOlympiadDto(events = listOf(EpguOlympiadEventDto(eventName = "ВсОШ", eventSubject = "Информатика", eventAchievement = "Призёр"))))
        )
        assertEquals(3, dsp.size)
        assertEquals("Золотой знак ГТО", dsp[0].title)
        assertEquals("6 ч.", dsp[1].resultText)
        assertTrue(dsp[2].isOlympiad)
    }

    @Test
    fun `gosuslugi mapper skips error datamart responses and uses statSubjects fallback`() {
        val errorObj = JsonParser.parseString("""{"marks_id":"1","subject_name":"Физика","mark_value1":"5"}""").asJsonObject
        val okObj = JsonParser.parseString("""{"marks_id":"2","subject_name":"Химия","mark_value1":"4","mark_date":"2026-11-25"}""").asJsonObject
        val responses = listOf(
            EpguDatamartResponse(objType = "student_marks", dataStatus = "error", data = listOf(errorObj)),
            EpguDatamartResponse(objType = "student_marks", dataStatus = "actual", data = listOf(okObj))
        )
        val extracted = GosuslugiMapper.extractItems(responses, "student_marks", EpguMarkDto::class.java)
        assertEquals(1, extracted.size)
        assertEquals("Химия", extracted[0].subjectName)

        val statSubjects = listOf(
            EpguStatSubjectDto(
                periodId = "1",
                fivepointTotal = 4.5,
                student = listOf(
                    EpguStatSubjectItemDto(subjectId = "10", subjectName = "История", total = "4.67", fivepointTotal = 4.67)
                )
            )
        )
        val summaries = GosuslugiMapper.mapSubjectSummaries(
            marks = extracted,
            statSubjects = statSubjects,
            targetStudentId = "stu_1"
        )
        assertEquals(2, summaries.size)
        val history = summaries.first { it.subject == "История" }
        assertEquals(4.67, history.averageMark, 0.001)
    }

    @Test
    fun `epgu homework parses float attachment sizes and maps materials vs additional_content`() {
        val hwJson = """
            {
              "homeworks_id": "hw_1",
              "subject_name": "Физика",
              "description": "Решить задачи",
              "plan_ready_date": "2026-11-30T00:00:00",
              "materials": [
                {"id": "10", "name": "task.pdf", "size": 124.5, "link": "https://lk.gosuslugi.ru/file.pdf"}
              ],
              "additional_content": [
                {"id": "20", "material_name": "Тест", "active": true, "material_url": "https://uchebnik.mos.ru/test"}
              ]
            }
        """.trimIndent()
        val obj = JsonParser.parseString(hwJson).asJsonObject
        val resp = listOf(EpguDatamartResponse(objType = "student_homeworks_materials", dataStatus = "actual", data = listOf(obj)))
        val dtos = GosuslugiMapper.extractItems(resp, "student_homeworks_materials", EpguHomeworkDto::class.java)
        assertEquals(1, dtos.size)

        val mapped = GosuslugiMapper.mapHomeworks(dtos)
        assertEquals(1, mapped.size)
        assertEquals("task.pdf", mapped[0].attachments.first().name)
        assertEquals("Тест", mapped[0].teacherFiles.first().title)
        assertEquals("https://uchebnik.mos.ru/test", mapped[0].digitalTestUrl)
    }

    @Test
    fun `college and moscow interceptors set expected Auth-Token, Cookie, x-row-limit and role headers`() {
        val college = RegionRegistry.findById(RegionRegistry.REGION_MOSCOW_COLLEGE)

        val mapiReq = Request.Builder()
            .url("https://school.mos.ru/api/family/mobile/v1/profile")
            .header("Authorization", "Bearer jwt-token")
            .header("Profile-Id", "123")
            .header("x-mes-subsystem", "familymp")
            .build()
        val mapiOut = MeshNetworkClient.applyRegionAndAuthHeaders(mapiReq, college, "32")
        assertNull(mapiOut.header("Auth-Token"))
        assertEquals("application/json", mapiOut.header("Content-Type"))
        assertEquals("ru", mapiOut.header("Accept-Language"))
        assertEquals("familypom", mapiOut.header("X-Mes-Subsystem"))
        assertEquals("32", mapiOut.header("X-Mes-RoleId"))
        assertEquals("application/json", mapiOut.header("Accept"))
        assertEquals("6", mapiOut.header("x-row-limit"))

        val mapiNoPidReq = Request.Builder()
            .url("https://school.mos.ru/api/family/mobile/v1/profile")
            .header("Authorization", "Bearer jwt-token")
            .header("x-mes-subsystem", "familymp")
            .build()
        val mapiNoPidOut = MeshNetworkClient.applyRegionAndAuthHeaders(mapiNoPidReq, college, "32")
        assertEquals("application/json", mapiNoPidOut.header("Content-Type"))
        assertEquals("", mapiNoPidOut.header("x-row-limit"))

        val multipartBody = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart("file", "hw.txt", okhttp3.RequestBody.create(null, "test"))
            .build()
        val multipartReq = Request.Builder()
            .url("https://school.mos.ru/api/family/mobile/v1/homeworks/1/attachment")
            .post(multipartBody)
            .header("Authorization", "Bearer jwt-token")
            .header("Profile-Id", "123")
            .header("x-mes-subsystem", "familymp")
            .build()
        val multipartOut = MeshNetworkClient.applyRegionAndAuthHeaders(multipartReq, college, "32")
        assertNull(multipartOut.header("Content-Type"))

        val coreProfReq = Request.Builder()
            .url("https://school.mos.ru/api/ej/core/family/v1/periods_schedules")
            .header("Authorization", "Bearer jwt-token")
            .header("x-mes-subsystem", "familymp")
            .build()
        val coreProfOut = MeshNetworkClient.applyRegionAndAuthHeaders(coreProfReq, college, "32")
        assertEquals("/api/profeducation/core/family/v1/periods_schedules", coreProfOut.url.encodedPath)
        assertNull(coreProfOut.header("Auth-Token"))
        assertEquals("familypom", coreProfOut.header("X-Mes-Subsystem"))

        val gamifReq = Request.Builder()
            .url("https://school.mos.ru/api/gamification/v1/rewards/search")
            .header("Authorization", "Bearer jwt-token")
            .header("X-Mes-Subsystem", "familymp")
            .build()
        val gamifOut = MeshNetworkClient.applyRegionAndAuthHeaders(gamifReq, college, "2")
        assertNull(gamifOut.header("Auth-Token"))
        assertEquals("familypom", gamifOut.header("X-Mes-Subsystem"))
        assertEquals("2", gamifOut.header("X-Mes-RoleId"))

        val aclReq = Request.Builder()
            .url("https://school.mos.ru/api/ej/acl/v1/mod-acl/users/profile_info")
            .header("Authorization", "Bearer jwt-token")
            .header("x-mes-subsystem", "familymp")
            .build()
        val aclOut = MeshNetworkClient.applyRegionAndAuthHeaders(aclReq, college, "32")
        assertEquals("/api/profeducation/acl/v1/mod-acl/users/profile_info", aclOut.url.encodedPath)
        assertEquals("jwt-token", aclOut.header("Auth-Token"))
        assertEquals("familypom", aclOut.header("X-Mes-Subsystem"))
        assertNull(aclOut.header("X-Mes-RoleId"))

        val portfolioReq = Request.Builder()
            .url("https://school.mos.ru/api/portfolio/app/persons/abc/rewards/list")
            .header("Authorization", "Bearer jwt-token")
            .header("x-mes-subsystem", "familymp")
            .build()
        val portfolioOut = MeshNetworkClient.applyRegionAndAuthHeaders(portfolioReq, college, "32")
        assertNull(portfolioOut.header("Auth-Token"))
        assertEquals("aupd_current_role=4:2", portfolioOut.header("Cookie"))
        assertEquals("familypom", portfolioOut.header("X-Mes-Subsystem"))
        assertEquals("32", portfolioOut.header("X-Mes-RoleId"))

        val moscow = RegionRegistry.MOSCOW
        val moscowOut = MeshNetworkClient.applyRegionAndAuthHeaders(mapiReq, moscow, "32")
        assertNull(moscowOut.header("Auth-Token"))
        assertEquals("ru", moscowOut.header("Accept-Language"))
        assertEquals("1", moscowOut.header("X-Mes-RoleId"))
        assertEquals("application/json", moscowOut.header("Accept"))
        assertEquals("6", moscowOut.header("x-row-limit"))

        val mo = RegionRegistry.findById(50)
        val moOut = MeshNetworkClient.applyRegionAndAuthHeaders(mapiReq, mo, "32")
        assertEquals("authedu.mosreg.ru", moOut.url.host)
        assertNull(moOut.header("Auth-Token"))
        assertNull(moOut.header("X-Mes-RoleId"))

        val webReq = Request.Builder()
            .url("https://school.mos.ru/api/family/web/v1/profile")
            .header("Auth-Token", "jwt-token")
            .header("X-Mes-Subsystem", "familyweb")
            .header("X-Skip-Unauth-Notify", "1")
            .build()
        val collegeWebOut = MeshNetworkClient.applyRegionAndAuthHeaders(webReq, college, "32")
        assertEquals("familyweb", collegeWebOut.header("X-Mes-Subsystem"))
        assertNull(collegeWebOut.header("X-Mes-RoleId"))
        assertNull(collegeWebOut.header("X-Skip-Unauth-Notify"))

        // Пустой POST (как markHomeworkDone) не должен получать Content-Type: application/json
        val emptyPost = Request.Builder()
            .url("https://school.mos.ru/api/family/mobile/v1/homeworks/101/done")
            .post(okhttp3.RequestBody.create(null, ByteArray(0)))
            .header("Authorization", "Bearer jwt-token")
            .build()
        val emptyPostOut = MeshNetworkClient.applyRegionAndAuthHeaders(emptyPost, RegionRegistry.MOSCOW, "1")
        assertNull(emptyPostOut.header("Content-Type"))

        // Флаг X-Skip-Profeducation-Rewrite оставляет прямой /api/family/mobile/v1/ в колледже
        val directCollegeReq = Request.Builder()
            .url("https://school.mos.ru/api/family/mobile/v1/schedule/short")
            .header("Authorization", "Bearer jwt-token")
            .header("X-Skip-Profeducation-Rewrite", "1")
            .build()
        val directCollegeOut = MeshNetworkClient.applyRegionAndAuthHeaders(directCollegeReq, college, "32")
        assertEquals("/api/family/mobile/v1/schedule/short", directCollegeOut.url.encodedPath)
        assertNull(directCollegeOut.header("X-Skip-Profeducation-Rewrite"))
    }

    @Test
    fun `epgu role selector recovers parent account even when old STUDENT role was persisted`() {
        val today = java.time.LocalDate.of(2026, 12, 17)
        val parentAdultRecord = EpguStudentInfoDto(
            studentId = "ecfc4324-c319-4c6a-b845-d173a2daaaf0",
            birthDate = "1985-04-10",
            region = "48",
            regionActive = false,
            mdmId = null
        )
        val parentAdultActiveRegionNoMdm = parentAdultRecord.copy(regionActive = true)
        val linkedChild = EpguStudentInfoDto(
            studentId = "child-uuid-48",
            kidId = "kid-48",
            birthDate = "2014-05-01",
            region = "48",
            regionActive = true,
            mdmId = "mdm-48"
        )
        val childBeforeWelcome = EpguStudentInfoDto(
            studentId = "child-uuid-48",
            kidId = "kid-48",
            birthDate = "2014-05-01",
            region = "48",
            regionActive = false,
            mdmId = null
        )

        // Старый epguRole="STUDENT" без mdmId обязан проверять роль PARENT
        assertTrue(
            EpguStudentSelector.shouldProbeAlternateRole(
                primaryRole = "STUDENT",
                primarySuccess = true,
                primaryList = listOf(parentAdultRecord),
                hadSavedRole = "STUDENT",
                today = today
            )
        )
        // При наличии привязанного ребёнка в PARENT переключение обязательно (даже если у взрослого regionActive=true)
        assertTrue(
            EpguStudentSelector.shouldSwitchToAlternateRole(
                primaryRole = "STUDENT",
                primarySuccess = true,
                primaryList = listOf(parentAdultActiveRegionNoMdm),
                altSuccess = true,
                altList = listOf(linkedChild),
                today = today
            )
        )
        // Даже если ребёнок ещё без mdmId, взрослый 18+ без mdmId должен переключиться на PARENT
        assertTrue(
            EpguStudentSelector.shouldSwitchToAlternateRole(
                primaryRole = "STUDENT",
                primarySuccess = true,
                primaryList = listOf(parentAdultActiveRegionNoMdm),
                altSuccess = true,
                altList = listOf(childBeforeWelcome),
                today = today
            )
        )
        // Если у самого STUDENT уже есть mdmId, лишний запрос PARENT не делается
        assertFalse(
            EpguStudentSelector.shouldProbeAlternateRole(
                primaryRole = "STUDENT",
                primarySuccess = true,
                primaryList = listOf(linkedChild),
                hadSavedRole = "STUDENT",
                today = today
            )
        )
        // pickBestStudent предпочитает ребёнка с mdmId старому сохранённому ID без mdmId
        val picked = EpguStudentSelector.pickBestStudent(
            students = listOf(parentAdultRecord, linkedChild),
            savedStudentId = parentAdultRecord.studentId,
            today = today
        )
        assertEquals(linkedChild.studentId, picked?.studentId)
    }

    @Test
    fun `isDrawerTabSupported hides unsupported sections per region`() {
        RegionRegistry.applyCampusCardOverride(CampusCardKind.AUTO)
        // Москва (школа): школьные и геймификация доступны, колледж скрыт
        assertTrue(RegionRegistry.MOSCOW.isDrawerTabSupported("MOSKVENOK"))
        assertTrue(RegionRegistry.MOSCOW.isDrawerTabSupported("MEALS"))
        assertTrue(RegionRegistry.MOSCOW.isDrawerTabSupported("GIFTS"))
        assertTrue(RegionRegistry.MOSCOW.isDrawerTabSupported("RATING"))
        assertFalse(RegionRegistry.MOSCOW.isDrawerTabSupported("GRADEBOOK"))
        assertFalse(RegionRegistry.MOSCOW.isDrawerTabSupported("STUDENT_CARD"))

        // Колледж МЭШ: колледжские вкладки доступны, школьная геймификация/одноклассники/QR скрыты
        assertTrue(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("GRADEBOOK"))
        assertTrue(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("STUDENT_CARD"))
        assertTrue(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("MEALS"))
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("MOSKVENOK"))
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("GIFTS"))
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("TOURNAMENTS"))
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("RATING"))
        assertFalse(RegionRegistry.MOSCOW_COLLEGE.isDrawerTabSupported("CLASSMATES"))

        // Татарстан: Обркарта доступна
        val tatarstan = RegionRegistry.findById(RegionRegistry.REGION_TATARSTAN)
        assertTrue(tatarstan.isDrawerTabSupported("MOSKVENOK"))

        // Другой региональный ФГИС (МО): Москвёнок QR скрыт без ручного выбора Обркарты
        val mo = RegionRegistry.findById(50)
        assertFalse(mo.isDrawerTabSupported("MOSKVENOK"))
        assertTrue(mo.isDrawerTabSupported("MEALS"))

        // ЕПГУ Моя школа (Липецк rgn=48): недоступные разделы скрыты автоматически
        val lipetsk = RegionRegistry.findById(48)
        assertTrue(lipetsk.isDrawerTabSupported("DASHBOARD"))
        assertTrue(lipetsk.isDrawerTabSupported("PORTFOLIO"))
        assertFalse(lipetsk.isDrawerTabSupported("MEALS"))
        assertFalse(lipetsk.isDrawerTabSupported("MOSKVENOK"))
        assertFalse(lipetsk.isDrawerTabSupported("ATTENDANCE"))
        assertFalse(lipetsk.isDrawerTabSupported("CLASSMATES"))
        assertFalse(lipetsk.isDrawerTabSupported("CIRCLES"))
        assertFalse(lipetsk.isDrawerTabSupported("SOFT_SKILLS"))
        assertFalse(lipetsk.isDrawerTabSupported("WORKBOOK"))
        assertFalse(lipetsk.isDrawerTabSupported("EVENTS_FEED"))
        assertFalse(lipetsk.isDrawerTabSupported("GIFTS"))
        assertFalse(lipetsk.isDrawerTabSupported("TOURNAMENTS"))
        assertFalse(lipetsk.isDrawerTabSupported("RATING"))
        assertFalse(lipetsk.isDrawerTabSupported("GRADEBOOK"))
    }
}
