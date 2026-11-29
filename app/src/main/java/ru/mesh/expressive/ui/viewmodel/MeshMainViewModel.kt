package ru.mesh.expressive.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import java.util.Locale
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.*
import ru.mesh.expressive.data.remote.AttestationResponseDTO
import ru.mesh.expressive.data.remote.GitHubReleaseInfo
import ru.mesh.expressive.data.remote.GitHubUpdateManager
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.data.remote.StudentCardDTO
import ru.mesh.expressive.data.remote.StudentCardQrDTO
import ru.mesh.expressive.data.repository.AutoCompleteResult
import ru.mesh.expressive.data.repository.MeshRepository

enum class MainTab {
    DASHBOARD, SCHEDULE, HOMEWORK, MARKS, EXAMS, GIFTS, RATING, CLASSMATES, SOFT_SKILLS, ATTENDANCE, MEALS, PORTFOLIO, GRADEBOOK, STUDENT_CARD, SETTINGS, AUTH
}

enum class DashboardDay {
    TODAY, TOMORROW
}

enum class MarksViewMode {
    BY_SUBJECT, BY_DATE
}

enum class RatingPeriodMode(val title: String) {
    YEAR("За год"),
    SEMESTER("За полугодие"),
    MONTH("За месяц")
}

data class DockSearchResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: String,
    val targetTab: MainTab,
    val subjectKey: String? = null,
    val homeworkId: String? = null,
    val lessonSubject: String? = null,
    val settingsTabKey: String? = null
)

class MeshMainViewModel(
    val repository: MeshRepository,
    val sessionManager: SessionManager
) : ViewModel() {

    fun resolveStartTab(): MainTab {
        val saved = try { MainTab.valueOf(sessionManager.startTab) } catch (_: Exception) { MainTab.DASHBOARD }
        if (saved == MainTab.AUTH) return MainTab.DASHBOARD
        if (!RegionRegistry.currentRegion.isCollege && (saved == MainTab.GRADEBOOK || saved == MainTab.STUDENT_CARD)) {
            return MainTab.DASHBOARD
        }
        return saved
    }

    private val _currentTab = MutableStateFlow(
        if (sessionManager.isLoggedIn) resolveStartTab() else MainTab.AUTH
    )
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _dashboardDay = MutableStateFlow(DashboardDay.TODAY)
    val dashboardDay: StateFlow<DashboardDay> = _dashboardDay.asStateFlow()

    private val _isAutoCompleting = MutableStateFlow(false)
    val isAutoCompleting: StateFlow<Boolean> = _isAutoCompleting.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isCompactSchedule = MutableStateFlow(sessionManager.isCompactSchedule)
    val isCompactSchedule: StateFlow<Boolean> = _isCompactSchedule.asStateFlow()

    private val _hideExtraActivities = MutableStateFlow(sessionManager.hideExtraActivities)
    val hideExtraActivities: StateFlow<Boolean> = _hideExtraActivities.asStateFlow()

    private val _showWeightedGpa = MutableStateFlow(sessionManager.showWeightedGpa)
    val showWeightedGpa: StateFlow<Boolean> = _showWeightedGpa.asStateFlow()

    private val _hideCompletedQuests = MutableStateFlow(sessionManager.hideCompletedQuests)
    val hideCompletedQuests: StateFlow<Boolean> = _hideCompletedQuests.asStateFlow()

    private val _enableSpringPhysics = MutableStateFlow(sessionManager.enableSpringPhysics)
    val enableSpringPhysics: StateFlow<Boolean> = _enableSpringPhysics.asStateFlow()

    private val _hideEmptyScheduleDays = MutableStateFlow(sessionManager.hideEmptyScheduleDays)
    val hideEmptyScheduleDays: StateFlow<Boolean> = _hideEmptyScheduleDays.asStateFlow()

    private val _gpaTargetScore = MutableStateFlow(sessionManager.gpaTargetScore)
    val gpaTargetScore: StateFlow<Float> = _gpaTargetScore.asStateFlow()

    private val _autoRefreshMinutes = MutableStateFlow(sessionManager.autoRefreshIntervalMinutes)
    val autoRefreshMinutes: StateFlow<Int> = _autoRefreshMinutes.asStateFlow()

    private val _startTab = MutableStateFlow(sessionManager.startTab)
    val startTab: StateFlow<String> = _startTab.asStateFlow()

    private val _hapticFeedbackEnabled = MutableStateFlow(sessionManager.hapticFeedbackEnabled)
    val hapticFeedbackEnabled: StateFlow<Boolean> = _hapticFeedbackEnabled.asStateFlow()

    private val gitHubUpdateManager = GitHubUpdateManager()

    private val _isAutoUpdatesAndCounterEnabled = MutableStateFlow(sessionManager.isAutoUpdatesAndCounterEnabled)
    val isAutoUpdatesAndCounterEnabled: StateFlow<Boolean> = _isAutoUpdatesAndCounterEnabled.asStateFlow()

    private val _bypassVpnForNetwork = MutableStateFlow(sessionManager.bypassVpnForNetwork)
    val bypassVpnForNetwork: StateFlow<Boolean> = _bypassVpnForNetwork.asStateFlow()

    private val _availableUpdate = MutableStateFlow<GitHubReleaseInfo?>(null)
    val availableUpdate: StateFlow<GitHubReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _hideCompletedHomework = MutableStateFlow(sessionManager.hideCompletedHomework)
    val hideCompletedHomework: StateFlow<Boolean> = _hideCompletedHomework.asStateFlow()

    private val _themeMode = MutableStateFlow(sessionManager.themeMode)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _isAmoledDark = MutableStateFlow(sessionManager.isAmoledDark)
    val isAmoledDark: StateFlow<Boolean> = _isAmoledDark.asStateFlow()

    private val _dockStyle = MutableStateFlow(sessionManager.dockStyle)
    val dockStyle: StateFlow<String> = _dockStyle.asStateFlow()

    private val _dockRightAction = MutableStateFlow(sessionManager.dockRightAction)
    val dockRightAction: StateFlow<String> = _dockRightAction.asStateFlow()

    private val _searchPlacement = MutableStateFlow(sessionManager.searchPlacement)
    val searchPlacement: StateFlow<String> = _searchPlacement.asStateFlow()

    private val _accentPresetId = MutableStateFlow(sessionManager.accentPresetId)
    val accentPresetId: StateFlow<String> = _accentPresetId.asStateFlow()

    private val _customAccentArgb = MutableStateFlow(sessionManager.customAccentArgb)
    val customAccentArgb: StateFlow<Int> = _customAccentArgb.asStateFlow()

    private val _wallpaperAccentArgb = MutableStateFlow(sessionManager.wallpaperAccentArgb)
    val wallpaperAccentArgb: StateFlow<Int> = _wallpaperAccentArgb.asStateFlow()

    private val _wallpaperPath = MutableStateFlow(sessionManager.wallpaperPath)
    val wallpaperPath: StateFlow<String?> = _wallpaperPath.asStateFlow()

    private val _wallpaperDim = MutableStateFlow(sessionManager.wallpaperDim)
    val wallpaperDim: StateFlow<Float> = _wallpaperDim.asStateFlow()

    private val _wallpaperBlur = MutableStateFlow(sessionManager.wallpaperBlur)
    val wallpaperBlur: StateFlow<Float> = _wallpaperBlur.asStateFlow()

    private val _isTranslucentCards = MutableStateFlow(sessionManager.isTranslucentCards)
    val isTranslucentCards: StateFlow<Boolean> = _isTranslucentCards.asStateFlow()

    private val _cardOpacity = MutableStateFlow(sessionManager.cardOpacity)
    val cardOpacity: StateFlow<Float> = _cardOpacity.asStateFlow()

    val isCollegeRegion: StateFlow<Boolean> = RegionRegistry.activeRegionFlow
        .map { it.isCollege }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = RegionRegistry.currentRegion.isCollege
        )

    private val _rawDockTabs = MutableStateFlow(parseDockTabs(sessionManager.dockTabsOrder))
    val dockTabs: StateFlow<List<MainTab>> = combine(_rawDockTabs, isCollegeRegion) { tabs, isCollege ->
        val filtered = if (isCollege) tabs else tabs.filter { it != MainTab.GRADEBOOK && it != MainTab.STUDENT_CARD }
        if (filtered.size >= 2) filtered else DEFAULT_DOCK_TABS
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = parseDockTabs(sessionManager.dockTabsOrder).let { tabs ->
            if (RegionRegistry.currentRegion.isCollege) tabs
            else tabs.filter { it != MainTab.GRADEBOOK && it != MainTab.STUDENT_CARD }.takeIf { it.size >= 2 } ?: DEFAULT_DOCK_TABS
        }
    )

    private val _drawerVisibleTabs = MutableStateFlow(parseDrawerVisibleTabs(sessionManager.drawerVisibleTabs))
    val drawerVisibleTabs: StateFlow<Set<MainTab>> = _drawerVisibleTabs.asStateFlow()

    private val _pendingMarkSubjectScroll = MutableStateFlow<String?>(null)
    val pendingMarkSubjectScroll: StateFlow<String?> = _pendingMarkSubjectScroll.asStateFlow()

    private val _pendingHomeworkScrollId = MutableStateFlow<String?>(null)
    val pendingHomeworkScrollId: StateFlow<String?> = _pendingHomeworkScrollId.asStateFlow()

    private val _pendingScheduleSubjectScroll = MutableStateFlow<String?>(null)
    val pendingScheduleSubjectScroll: StateFlow<String?> = _pendingScheduleSubjectScroll.asStateFlow()

    private val _pendingSettingsTab = MutableStateFlow<String?>(null)
    val pendingSettingsTab: StateFlow<String?> = _pendingSettingsTab.asStateFlow()

    private val _pendingSettingsCardKey = MutableStateFlow<String?>(null)
    val pendingSettingsCardKey: StateFlow<String?> = _pendingSettingsCardKey.asStateFlow()

    private val _studyPeriodMode = MutableStateFlow(sessionManager.studyPeriodMode)
    val studyPeriodMode: StateFlow<String> = _studyPeriodMode.asStateFlow()

    private val _isSnowEnabled = MutableStateFlow(sessionManager.isSnowEnabled)
    val isSnowEnabled: StateFlow<Boolean> = _isSnowEnabled.asStateFlow()

    private val _snowMode = MutableStateFlow(sessionManager.snowMode)
    val snowMode: StateFlow<String> = _snowMode.asStateFlow()

    private val _snowOverCards = MutableStateFlow(sessionManager.snowOverCards)
    val snowOverCards: StateFlow<Boolean> = _snowOverCards.asStateFlow()

    private val _snowShape = MutableStateFlow(sessionManager.snowShape)
    val snowShape: StateFlow<String> = _snowShape.asStateFlow()

    private val _snowCustomCount = MutableStateFlow(sessionManager.snowCustomCount)
    val snowCustomCount: StateFlow<Int> = _snowCustomCount.asStateFlow()

    private val _snowCustomSpeed = MutableStateFlow(sessionManager.snowCustomSpeed)
    val snowCustomSpeed: StateFlow<Float> = _snowCustomSpeed.asStateFlow()

    private val _snowCustomWind = MutableStateFlow(sessionManager.snowCustomWind)
    val snowCustomWind: StateFlow<Float> = _snowCustomWind.asStateFlow()

    private val _snowCustomSize = MutableStateFlow(sessionManager.snowCustomSize)
    val snowCustomSize: StateFlow<Float> = _snowCustomSize.asStateFlow()

    data class MarksNotifyConfig(
        val enabled: Boolean,
        val notifyNew: Boolean,
        val notifyChanged: Boolean,
        val notifyPoint: Boolean,
        val notifyPointExpiring: Boolean,
        val notifyFinal: Boolean,
        val notifyBirthdays: Boolean,
        val notifyValues: Set<Int>,
        val showDetails: Boolean,
        val showGpaDelta: Boolean,
        val quietHours: Boolean,
        val intervalMin: Int
    )

    private fun readMarksNotifyConfig() = MarksNotifyConfig(
        enabled = sessionManager.marksNotifyEnabled,
        notifyNew = sessionManager.marksNotifyNew,
        notifyChanged = sessionManager.marksNotifyChanged,
        notifyPoint = sessionManager.marksNotifyPoint,
        notifyPointExpiring = sessionManager.marksNotifyPointExpiring,
        notifyFinal = sessionManager.marksNotifyFinal,
        notifyBirthdays = sessionManager.marksNotifyBirthdays,
        notifyValues = sessionManager.marksNotifyValues,
        showDetails = sessionManager.marksNotifyShowDetails,
        showGpaDelta = sessionManager.marksNotifyShowGpaDelta,
        quietHours = sessionManager.marksNotifyQuietHours,
        intervalMin = sessionManager.marksNotifyIntervalMin
    )

    private val _marksNotifyConfig = MutableStateFlow(readMarksNotifyConfig())
    val marksNotifyConfig: StateFlow<MarksNotifyConfig> = _marksNotifyConfig.asStateFlow()

    fun updateMarksNotifyConfig(
        context: android.content.Context,
        transform: (MarksNotifyConfig) -> MarksNotifyConfig
    ) {
        val next = transform(_marksNotifyConfig.value)
        sessionManager.marksNotifyEnabled = next.enabled
        sessionManager.marksNotifyNew = next.notifyNew
        sessionManager.marksNotifyChanged = next.notifyChanged
        sessionManager.marksNotifyPoint = next.notifyPoint
        sessionManager.marksNotifyPointExpiring = next.notifyPointExpiring
        sessionManager.marksNotifyFinal = next.notifyFinal
        sessionManager.marksNotifyBirthdays = next.notifyBirthdays
        sessionManager.marksNotifyValues = next.notifyValues
        sessionManager.marksNotifyShowDetails = next.showDetails
        sessionManager.marksNotifyShowGpaDelta = next.showGpaDelta
        sessionManager.marksNotifyQuietHours = next.quietHours
        sessionManager.marksNotifyIntervalMin = next.intervalMin
        _marksNotifyConfig.value = next
        if (next.enabled) {
            ru.mesh.expressive.util.MarksNotificationManager.ensureChannels(context)
            ru.mesh.expressive.util.MarksNotificationManager.schedulePeriodicSync(context, sessionManager)
        } else {
            ru.mesh.expressive.util.MarksNotificationManager.cancelPeriodicSync(context)
        }
    }

    fun sendTestMarksNotification(context: android.content.Context) {
        ru.mesh.expressive.util.MarksNotificationManager.sendTestNotification(context, sessionManager)
    }

    data class DailyCdzNotifyConfig(
        val enabled: Boolean,
        val hour: Int,
        val minute: Int,
        val notifyIfEmpty: Boolean
    )

    private fun readDailyCdzNotifyConfig() = DailyCdzNotifyConfig(
        enabled = sessionManager.dailyCdzNotifyEnabled,
        hour = sessionManager.dailyCdzNotifyHour,
        minute = sessionManager.dailyCdzNotifyMinute,
        notifyIfEmpty = sessionManager.dailyCdzNotifyIfEmpty
    )

    private val _dailyCdzNotifyConfig = MutableStateFlow(readDailyCdzNotifyConfig())
    val dailyCdzNotifyConfig: StateFlow<DailyCdzNotifyConfig> = _dailyCdzNotifyConfig.asStateFlow()

    fun updateDailyCdzNotifyConfig(
        context: android.content.Context,
        transform: (DailyCdzNotifyConfig) -> DailyCdzNotifyConfig
    ) {
        val next = transform(_dailyCdzNotifyConfig.value)
        sessionManager.dailyCdzNotifyEnabled = next.enabled
        sessionManager.dailyCdzNotifyHour = next.hour
        sessionManager.dailyCdzNotifyMinute = next.minute
        sessionManager.dailyCdzNotifyIfEmpty = next.notifyIfEmpty
        _dailyCdzNotifyConfig.value = next
        ru.mesh.expressive.util.StudyNotificationManager.ensureChannels(context)
        ru.mesh.expressive.util.StudyNotificationManager.scheduleDailyCdzAlarm(context, sessionManager)
    }

    fun sendTestDailyCdzNotification(context: android.content.Context) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            ru.mesh.expressive.util.StudyNotificationManager.deliverDailyCdzSummary(
                context = context,
                sessionManager = sessionManager,
                forceShowForTest = true
            )
        }
    }

    private val _lessonNotes = MutableStateFlow(sessionManager.lessonNotes)
    val lessonNotes: StateFlow<List<LessonNoteItem>> = _lessonNotes.asStateFlow()

    private val _customClubs = MutableStateFlow(sessionManager.customClubs)
    val customClubs: StateFlow<List<CustomClubItem>> = _customClubs.asStateFlow()

    fun saveLessonNote(context: android.content.Context, note: LessonNoteItem) {
        val normalized = note.copy(
            subject = note.subject.trim(),
            subjectKey = LessonNoteItem.normalizeSubjectKey(note.subject),
            text = note.text.trim()
        )
        if (normalized.text.isBlank() || normalized.subject.isBlank()) return
        val current = _lessonNotes.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == normalized.id }
        if (existingIdx >= 0) {
            current[existingIdx] = normalized
        } else {
            current.add(0, normalized)
        }
        sessionManager.lessonNotes = current
        _lessonNotes.value = current
        ru.mesh.expressive.util.StudyNotificationManager.ensureChannels(context)
        ru.mesh.expressive.util.StudyNotificationManager.rescheduleAllNoteReminders(context, sessionManager)
    }

    fun deleteLessonNote(context: android.content.Context, noteId: String) {
        val updated = _lessonNotes.value.filterNot { it.id == noteId }
        sessionManager.lessonNotes = updated
        _lessonNotes.value = updated
        ru.mesh.expressive.util.StudyNotificationManager.rescheduleAllNoteReminders(context, sessionManager)
    }

    fun refreshNoteReminders(context: android.content.Context) {
        ru.mesh.expressive.util.StudyNotificationManager.rescheduleAllNoteReminders(context, sessionManager)
    }

    fun saveCustomClub(club: CustomClubItem) {
        val cleaned = club.copy(
            title = club.title.trim(),
            startTime = club.startTime.trim().ifBlank { "16:50" },
            endTime = club.endTime.trim(),
            room = club.room.trim(),
            teacher = club.teacher.trim()
        )
        if (cleaned.title.isBlank() || cleaned.daysOfWeek.isEmpty()) return
        val current = _customClubs.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == cleaned.id }
        if (existingIdx >= 0) {
            current[existingIdx] = cleaned
        } else {
            current.add(cleaned)
        }
        sessionManager.customClubs = current
        _customClubs.value = current
    }

    fun deleteCustomClub(clubId: String) {
        val updated = _customClubs.value.filterNot { it.id == clubId }
        sessionManager.customClubs = updated
        _customClubs.value = updated
    }

    fun toggleCustomClubEnabled(clubId: String, enabled: Boolean) {
        val updated = _customClubs.value.map {
            if (it.id == clubId) it.copy(isEnabled = enabled) else it
        }
        sessionManager.customClubs = updated
        _customClubs.value = updated
    }

    fun isCollegeModeActive(): Boolean = isCollegeRegion.value || sessionManager.epguIsCollege

    private val _pendingScheduleDateScroll = MutableStateFlow<String?>(null)
    val pendingScheduleDateScroll: StateFlow<String?> = _pendingScheduleDateScroll.asStateFlow()

    fun navigateToScheduleLesson(dateStr: String?, subject: String?) {
        _pendingScheduleDateScroll.value = dateStr?.takeIf { it.isNotBlank() }
        _pendingScheduleSubjectScroll.value = subject?.takeIf { it.isNotBlank() }
        selectTab(MainTab.SCHEDULE)
    }

    fun clearPendingScheduleDateScroll() {
        _pendingScheduleDateScroll.value = null
    }

    private val _ratingPeriodMode = MutableStateFlow(RatingPeriodMode.YEAR)
    val ratingPeriodMode: StateFlow<RatingPeriodMode> = _ratingPeriodMode.asStateFlow()

    private val _semesterAcademicRanks = MutableStateFlow<List<AcademicClassRankItem>>(emptyList())
    val semesterAcademicRanks: StateFlow<List<AcademicClassRankItem>> = _semesterAcademicRanks.asStateFlow()

    val studentProfile: StateFlow<StudentProfile> = repository.studentProfile
    val weekSchedule: StateFlow<Map<String, List<LessonScheduleItem>>> = repository.weekSchedule
    val scheduleToday: StateFlow<List<LessonScheduleItem>> = repository.scheduleToday
    val scheduleTomorrow: StateFlow<List<LessonScheduleItem>> = repository.scheduleTomorrow
    val homeworkList: StateFlow<List<HomeworkItem>> = repository.homeworkList
    val subjectSummaries: StateFlow<List<SubjectSummary>> = repository.subjectSummaries
    val gamificationProfile: StateFlow<GamificationProfile> = repository.gamificationProfile
    val starLeaders: StateFlow<List<StarLeaderItem>> = repository.starLeaders
    val classmates: StateFlow<List<ClassmateItem>> = repository.classmates
    val isClassmatesLoading: StateFlow<Boolean> = repository.isClassmatesLoading
    val epguSyncError: StateFlow<String?> = repository.epguSyncError
    val rewards: StateFlow<List<RewardItem>> = repository.rewards
    val profileRewards: StateFlow<List<ProfileRewardItem>> = repository.profileRewards
    val works: StateFlow<List<WorkItem>> = repository.works
    val ratingInfo: StateFlow<RatingInfo> = repository.ratingInfo
    val academicClassRanks: StateFlow<List<AcademicClassRankItem>> = repository.academicClassRanks
    val mealsBalance: StateFlow<MealsBalance> = repository.mealsBalance
    val attendance: StateFlow<AttendanceSummary> = repository.attendance
    val periodsSchedules: StateFlow<List<PeriodScheduleItemDTO>> = repository.periodsSchedules
    val corePeriods: StateFlow<List<CorePeriodItemDTO>> = repository.corePeriods
    val vacationPeriods: StateFlow<List<VacationPeriodInfo>> = repository.vacationPeriods
    val upcomingVacation: StateFlow<VacationPeriodInfo?> = repository.upcomingVacation
    val portfolioAchievements: StateFlow<List<PortfolioAchievementItem>> = repository.portfolioAchievements
    val portfolioDiagnostics: StateFlow<List<PortfolioDiagnosticItem>> = repository.portfolioDiagnostics
    val govExams: StateFlow<List<GovExamItem>> = repository.govExams
    val egeOgeExams: StateFlow<List<EgeOgeExamDTO>> = repository.egeOgeExams
    val softSkillsState: StateFlow<SoftSkillsUiState> = repository.softSkillsState
    val isOffline: StateFlow<Boolean> = repository.isOffline

    val collegeStudentCard: StateFlow<StudentCardDTO?> = repository.collegeStudentCard
    val collegeStudentCardQr: StateFlow<StudentCardQrDTO?> = repository.collegeStudentCardQr
    val isCollegeStudentCardLoading: StateFlow<Boolean> = repository.isCollegeStudentCardLoading
    val collegeStudentCardNotFound: StateFlow<Boolean> = repository.collegeStudentCardNotFound
    val collegeStudentCardError: StateFlow<String?> = repository.collegeStudentCardError

    val collegeAttestations: StateFlow<Map<String, AttestationResponseDTO>> = repository.collegeAttestations
    val isCollegeAttestationLoading: StateFlow<Boolean> = repository.isCollegeAttestationLoading
    val collegeAttestationError: StateFlow<String?> = repository.collegeAttestationError

    private val _isAttestationPdfDownloading = MutableStateFlow(false)
    val isAttestationPdfDownloading: StateFlow<Boolean> = _isAttestationPdfDownloading.asStateFlow()

    init {
        viewModelScope.launch {
            isCollegeRegion.collect { isCollege ->
                if (!isCollege && (_currentTab.value == MainTab.GRADEBOOK || _currentTab.value == MainTab.STUDENT_CARD)) {
                    _currentTab.value = MainTab.DASHBOARD
                    updateCanNavigateBack()
                }
            }
        }
    }

    val activeGpa: StateFlow<Double> = combine(
        subjectSummaries,
        studentProfile
    ) { subjects, profile ->
        val avgs = subjects.map { it.averageMark }.filter { it > 0.0 }
        if (avgs.isNotEmpty()) {
            avgs.average()
        } else if (profile.gpa > 0.0) {
            profile.gpa
        } else {
            0.0
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = studentProfile.value.gpa
    )

    private val _selectedRatingSubjectId = MutableStateFlow<Long?>(null)
    val selectedRatingSubjectId: StateFlow<Long?> = _selectedRatingSubjectId.asStateFlow()

    private val _subjectAcademicRanks = MutableStateFlow<List<AcademicClassRankItem>>(emptyList())
    val subjectAcademicRanks: StateFlow<List<AcademicClassRankItem>> = _subjectAcademicRanks.asStateFlow()

    private val _isSubjectRankLoading = MutableStateFlow(false)
    val isSubjectRankLoading: StateFlow<Boolean> = _isSubjectRankLoading.asStateFlow()

    fun selectRatingPeriodMode(mode: RatingPeriodMode) {
        _ratingPeriodMode.value = mode
        if (mode == RatingPeriodMode.SEMESTER) {
            loadSemesterRanks()
        } else if (_selectedRatingSubjectId.value != null) {
            selectRatingSubject(_selectedRatingSubjectId.value)
        }
    }

    private fun resolveSemesterTargetDate(): String {
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
        val startYear = ru.mesh.expressive.util.DateUtils.getAcademicStartYear()
        val firstSemEnd = "$startYear-12-30"
        return if (today <= firstSemEnd) today else today
    }

    private fun loadSemesterRanks() {
        viewModelScope.launch {
            _isSubjectRankLoading.value = true
            try {
                val subjId = _selectedRatingSubjectId.value
                val subjName = subjId?.let { id -> subjectSummaries.value.find { it.subjectId == id }?.subject }
                val list = repository.fetchSubjectClassRank(subjId, subjName, resolveSemesterTargetDate())
                if (subjId != null) {
                    _subjectAcademicRanks.value = list
                } else {
                    _semesterAcademicRanks.value = list
                }
            } finally {
                _isSubjectRankLoading.value = false
            }
        }
    }

    fun selectRatingSubject(subjectId: Long?) {
        _selectedRatingSubjectId.value = subjectId
        if (subjectId == null) {
            _subjectAcademicRanks.value = emptyList()
            if (_ratingPeriodMode.value == RatingPeriodMode.SEMESTER && _semesterAcademicRanks.value.isEmpty()) {
                loadSemesterRanks()
            }
            return
        }
        viewModelScope.launch {
            _isSubjectRankLoading.value = true
            try {
                val subjName = subjectSummaries.value.find { it.subjectId == subjectId }?.subject
                val targetDate = if (_ratingPeriodMode.value == RatingPeriodMode.SEMESTER) resolveSemesterTargetDate() else null
                val list = repository.fetchSubjectClassRank(subjectId, subjName, targetDate)
                _subjectAcademicRanks.value = list
            } finally {
                _isSubjectRankLoading.value = false
            }
        }
    }

    private val _customFeedItems = MutableStateFlow<List<ProfileRewardItem>?>(null)
    val customFeedItems: StateFlow<List<ProfileRewardItem>?> = _customFeedItems.asStateFlow()

    private val _isFeedLoading = MutableStateFlow(false)
    val isFeedLoading: StateFlow<Boolean> = _isFeedLoading.asStateFlow()

    fun loadPersonalFeed() {
        viewModelScope.launch {
            _isFeedLoading.value = true
            try {
                val items = repository.fetchMyPersonalRewards()
                _customFeedItems.value = items
            } finally {
                _isFeedLoading.value = false
            }
        }
    }

    fun loadPersonFeedByPid(pid: Long) {
        viewModelScope.launch {
            _isFeedLoading.value = true
            try {
                val received = repository.fetchFeedRewards(targetProfileId = pid, from = "ALL", to = "ME")
                val sent = repository.fetchFeedRewards(targetProfileId = pid, from = "ME", to = "OTHERS")
                val combined = (received + sent).distinctBy { it.profileRewardId.takeIf { id -> id > 0 } ?: it.id }
                    .sortedByDescending { it.purchasedAt.orEmpty() }
                _customFeedItems.value = combined
            } finally {
                _isFeedLoading.value = false
            }
        }
    }

    fun clearCustomFeed() {
        _customFeedItems.value = null
    }

    private val _showOnboardingGuide = MutableStateFlow(!sessionManager.isOnboardingCompleted)
    val showOnboardingGuide: StateFlow<Boolean> = _showOnboardingGuide.asStateFlow()

    private val _marksViewMode = MutableStateFlow(
        if (sessionManager.marksViewMode == "BY_DATE") MarksViewMode.BY_DATE else MarksViewMode.BY_SUBJECT
    )
    val marksViewMode: StateFlow<MarksViewMode> = _marksViewMode.asStateFlow()

    fun setMarksViewMode(mode: MarksViewMode) {
        _marksViewMode.value = mode
        sessionManager.marksViewMode = mode.name
    }

    val oauthManager = ru.mesh.expressive.data.remote.OAuthManager(sessionManager)
    val gosuslugiAuthManager = ru.mesh.expressive.data.remote.GosuslugiAuthManager(sessionManager)

    private val _selectedRegion = MutableStateFlow(sessionManager.getActiveRegion())
    val selectedRegion: StateFlow<ru.mesh.expressive.data.remote.RegionConfig> = _selectedRegion.asStateFlow()

    fun selectRegion(rgn: Int, customUrl: String? = sessionManager.customRegionUrl) {
        val prevRgn = sessionManager.selectedRegionId
        if (customUrl != null) {
            sessionManager.customRegionUrl = customUrl
        }
        sessionManager.selectedRegionId = rgn
        _selectedRegion.value = sessionManager.getActiveRegion()
        if (prevRgn != rgn && sessionManager.isLoggedIn) {
            sessionManager.clearSessionIdentity(clearProfileId = true)
            sessionManager.clearCache()
            repository.loadCachedData()
        }
    }

    private val _isOAuthLoading = MutableStateFlow(false)
    val isOAuthLoading: StateFlow<Boolean> = _isOAuthLoading.asStateFlow()

    private val _oAuthError = MutableStateFlow<String?>(null)
    val oAuthError: StateFlow<String?> = _oAuthError.asStateFlow()

    private val _authWebViewUrl = MutableStateFlow<String?>(null)
    val authWebViewUrl: StateFlow<String?> = _authWebViewUrl.asStateFlow()

    fun prepareAuthWebViewUrl(useEsia: Boolean = true) {
        _isOAuthLoading.value = true
        _oAuthError.value = null
        _authWebViewUrl.value = null
        viewModelScope.launch {
            val res = if (selectedRegion.value.isGosuslugiProvider) {
                gosuslugiAuthManager.buildAuthUrl()
            } else {
                oauthManager.buildAuthUrl(useEsia = useEsia)
            }
            _isOAuthLoading.value = false
            res.onSuccess { uri ->
                _authWebViewUrl.value = uri.toString()
            }.onFailure { err ->
                _oAuthError.value = err.localizedMessage ?: "Не удалось подготовить страницу входа"
            }
        }
    }

    fun startOAuthLogin(context: android.content.Context, useEsia: Boolean = true) {
        _isOAuthLoading.value = true
        _oAuthError.value = null
        viewModelScope.launch {
            val res = if (selectedRegion.value.isGosuslugiProvider) {
                gosuslugiAuthManager.startAuthFlow(context)
            } else {
                oauthManager.startAuthFlow(context, useEsia = useEsia)
            }
            if (res.isFailure) {
                _isOAuthLoading.value = false
                _oAuthError.value = res.exceptionOrNull()?.localizedMessage ?: "Не удалось открыть браузер для авторизации"
            }
        }
    }

    fun handleAuthDeepLink(uri: android.net.Uri, onSuccess: () -> Unit = {}) {
        _isOAuthLoading.value = true
        _oAuthError.value = null
        viewModelScope.launch {
            val res = if (selectedRegion.value.isGosuslugiProvider || uri.scheme == "gosuslugi-school") {
                gosuslugiAuthManager.handleAuthRedirect(uri)
            } else {
                oauthManager.handleAuthRedirect(uri)
            }
            _isOAuthLoading.value = false
            res.onSuccess { token ->
                val safeToken = token?.takeIf { it.isNotBlank() }
                if (safeToken != null) {
                    saveAuthToken(safeToken)
                    onSuccess()
                } else {
                    _oAuthError.value = "Сервер не вернул токен МЭШ"
                }
            }.onFailure { err ->
                _oAuthError.value = err.localizedMessage ?: "Ошибка авторизации"
            }
        }
    }

    fun resetOAuthState() {
        _isOAuthLoading.value = false
        _oAuthError.value = null
        _authWebViewUrl.value = null
    }

    private val _isTokenRefreshing = MutableStateFlow(false)
    val isTokenRefreshing: StateFlow<Boolean> = _isTokenRefreshing.asStateFlow()

    private val _isTokenRefreshOverlayDismissed = MutableStateFlow(false)
    val isTokenRefreshOverlayDismissed: StateFlow<Boolean> = _isTokenRefreshOverlayDismissed.asStateFlow()

    private val _showReAuthDialog = MutableStateFlow(false)
    val showReAuthDialog: StateFlow<Boolean> = _showReAuthDialog.asStateFlow()

    @Volatile
    private var lastAutoRefreshSuccessMs: Long = 0L
    @Volatile
    private var consecutivePostRefresh401Count: Int = 0

    fun triggerTokenRefresh() {
        if (!sessionManager.isLoggedIn || _isTokenRefreshing.value) return
        _isTokenRefreshing.value = true
        _isTokenRefreshOverlayDismissed.value = false
        viewModelScope.launch {
            val res = if (selectedRegion.value.isGosuslugiProvider) {
                gosuslugiAuthManager.refreshSession()
            } else {
                oauthManager.refreshTokens()
            }
            res.onSuccess { newToken ->
                val safeToken = newToken?.takeIf { it.isNotBlank() }
                if (safeToken != null) {
                    onTokenRefreshSuccess(safeToken)
                } else {
                    onTokenRefreshFailed()
                }
            }.onFailure {
                onTokenRefreshFailed()
            }
        }
    }

    fun dismissTokenRefreshOverlay() {
        _isTokenRefreshing.value = false
        _isTokenRefreshOverlayDismissed.value = true
        _showReAuthDialog.value = false
        if (_currentTab.value == MainTab.AUTH) {
            _currentTab.value = resolveStartTab()
        }
        repository.loadCachedData()
    }

    fun onTokenRefreshSuccess(newToken: String) {
        lastAutoRefreshSuccessMs = System.currentTimeMillis()
        _isTokenRefreshing.value = false
        _isTokenRefreshOverlayDismissed.value = false
        sessionManager.authToken = newToken
        refreshData()
    }

    fun onTokenRefreshFailed() {
        _isTokenRefreshing.value = false
        _isTokenRefreshOverlayDismissed.value = false
        _showReAuthDialog.value = true
        repository.loadCachedData()
    }

    fun dismissReAuthDialog() {
        _showReAuthDialog.value = false
        if (_currentTab.value == MainTab.AUTH) {
            _currentTab.value = resolveStartTab()
        }
        repository.loadCachedData()
    }

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            ru.mesh.expressive.ui.theme.prewarmPresetSchemes()
        }
        viewModelScope.launch {
            repository.unauthorizedEvent.collect {
                val now = System.currentTimeMillis()
                if (now - lastAutoRefreshSuccessMs < 60_000L) {
                    consecutivePostRefresh401Count++
                } else {
                    consecutivePostRefresh401Count = 0
                }
                if (consecutivePostRefresh401Count >= 1) {
                    ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                        "AUTH_LOOP_GUARD",
                        "Suppressed repeated auto token refresh after 401 within 60s (count=$consecutivePostRefresh401Count)"
                    )
                    _isTokenRefreshing.value = false
                    _showReAuthDialog.value = true
                    return@collect
                }
                triggerTokenRefresh()
            }
        }
        viewModelScope.launch {
            scheduleToday.collect { lessons ->
                if (lessons.isNotEmpty()) {
                    _dashboardDay.value = computeSmartDefaultDay(lessons)
                }
            }
        }
        if (sessionManager.isLoggedIn) {
            refreshData()
        }
        if (sessionManager.isAutoUpdatesAndCounterEnabled) {
            triggerBackgroundUpdateAndCounterCheck()
        }
    }

    fun triggerBackgroundUpdateAndCounterCheck() {
        viewModelScope.launch {
            try {
                val release = gitHubUpdateManager.checkForUpdates()
                if (release != null && release.tagName != sessionManager.dismissedUpdateVersion) {
                    _availableUpdate.value = release
                }
            } catch (_: Exception) {}
        }
    }

    fun toggleAutoUpdatesAndCounter(enabled: Boolean) {
        sessionManager.isAutoUpdatesAndCounterEnabled = enabled
        _isAutoUpdatesAndCounterEnabled.value = enabled
        if (enabled) {
            triggerBackgroundUpdateAndCounterCheck()
        }
    }

    fun toggleBypassVpn(context: android.content.Context, enabled: Boolean) {
        sessionManager.bypassVpnForNetwork = enabled
        _bypassVpnForNetwork.value = enabled
        if (enabled) {
            ru.mesh.expressive.MeshApplication.bindPhysicalNetwork(context.applicationContext)
        } else {
            ru.mesh.expressive.MeshApplication.unbindPhysicalNetwork(context.applicationContext)
        }
    }

    fun checkForUpdatesManual(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        if (_isCheckingUpdate.value) return
        _isCheckingUpdate.value = true
        viewModelScope.launch {
            try {
                val release = gitHubUpdateManager.checkForUpdates()
                _isCheckingUpdate.value = false
                if (release != null) {
                    _availableUpdate.value = release
                    onResult(true, "Найдено обновление: ${release.tagName}")
                } else {
                    onResult(false, "У вас установлена последняя версия")
                }
            } catch (e: Exception) {
                _isCheckingUpdate.value = false
                onResult(false, "Ошибка проверки: ${e.localizedMessage ?: "нет сети"}")
            }
        }
    }

    fun dismissUpdateDialog(skipThisVersion: Boolean = false) {
        val current = _availableUpdate.value
        if (skipThisVersion && current != null) {
            sessionManager.dismissedUpdateVersion = current.tagName
        }
        _availableUpdate.value = null
    }

    fun completeOnboardingGuide() {
        sessionManager.isOnboardingCompleted = true
        _showOnboardingGuide.value = false
        if (sessionManager.isAutoUpdatesAndCounterEnabled) {
            triggerBackgroundUpdateAndCounterCheck()
        }
    }

    fun computeSmartDefaultDay(todayLessons: List<LessonScheduleItem>): DashboardDay {
        val cal = java.util.Calendar.getInstance()
        val currentHour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val currentMinute = cal.get(java.util.Calendar.MINUTE)
        val currentTimeMinutes = currentHour * 60 + currentMinute

        val lastLesson = todayLessons.maxByOrNull { it.lessonNumber }
        if (lastLesson != null && lastLesson.endTime.isNotBlank()) {
            val parts = lastLesson.endTime.split(":")
            if (parts.size >= 2) {
                val endHour = parts[0].toIntOrNull() ?: 15
                val endMinute = parts[1].toIntOrNull() ?: 0
                val lessonEndMinutes = endHour * 60 + endMinute
                return if (currentTimeMinutes >= lessonEndMinutes) DashboardDay.TOMORROW else DashboardDay.TODAY
            }
        }
        return if (currentTimeMinutes >= 15 * 60) DashboardDay.TOMORROW else DashboardDay.TODAY
    }

    val isLoggedIn: Boolean
        get() = sessionManager.isLoggedIn

    val currentAuthToken: String?
        get() = sessionManager.authToken

    fun restartOnboardingGuide() {
        _showOnboardingGuide.value = true
    }

    private val tabHistory = ArrayDeque<MainTab>()
    private val _canNavigateBack = MutableStateFlow(false)
    val canNavigateBack: StateFlow<Boolean> = _canNavigateBack.asStateFlow()

    private val _previousTab = MutableStateFlow<MainTab?>(null)
    val previousTab: StateFlow<MainTab?> = _previousTab.asStateFlow()

    private fun updateCanNavigateBack() {
        val cur = _currentTab.value
        val homeTab = resolveStartTab()
        val prev = tabHistory.lastOrNull() ?: if (cur != homeTab && cur != MainTab.AUTH) homeTab else null
        _previousTab.value = prev
        _canNavigateBack.value = prev != null
    }

    fun selectTab(tab: MainTab) {
        if (!isCollegeRegion.value && (tab == MainTab.GRADEBOOK || tab == MainTab.STUDENT_CARD)) {
            return
        }
        val cur = _currentTab.value
        if (tab != cur) {
            val homeTab = resolveStartTab()
            if (tab == homeTab) {
                tabHistory.clear()
            } else if (cur != MainTab.AUTH) {
                tabHistory.remove(tab)
                if (tabHistory.lastOrNull() != cur) {
                    tabHistory.addLast(cur)
                    if (tabHistory.size > 20) tabHistory.removeFirst()
                }
            }
            _currentTab.value = tab
            updateCanNavigateBack()
            if (tab == MainTab.SOFT_SKILLS && softSkillsState.value.periods.isEmpty() && !softSkillsState.value.isLoading) {
                loadSoftSkills()
            } else if (tab == MainTab.STUDENT_CARD && collegeStudentCard.value == null && !isCollegeStudentCardLoading.value) {
                loadCollegeStudentCard()
            }
        }
    }

    fun loadSoftSkills(academicYearId: Long? = null, periodId: Long? = null) {
        viewModelScope.launch {
            repository.fetchSoftSkills(
                requestedAcademicYearId = academicYearId,
                requestedPeriodId = periodId
            )
        }
    }

    fun selectSoftSkillsAcademicYear(academicYearId: Long) {
        viewModelScope.launch {
            repository.fetchSoftSkills(
                requestedAcademicYearId = academicYearId,
                requestedPeriodId = null
            )
        }
    }

    fun selectSoftSkillsPeriod(periodId: Long) {
        val currentAyId = softSkillsState.value.selectedAcademicYearId
        viewModelScope.launch {
            repository.fetchSoftSkills(
                requestedAcademicYearId = currentAyId,
                requestedPeriodId = periodId
            )
        }
    }

    fun selectSoftSkillsTeacher(staffId: Long?) {
        repository.selectSoftSkillsTeacher(staffId)
    }

    fun saveSoftSkillsSurvey(answers: Map<Long, Long>, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.saveSoftSkillsSurvey(answers)
            onDone(ok)
        }
    }

    fun deleteSoftSkillsSurvey(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.deleteSoftSkillsSurvey()
            onDone(ok)
        }
    }

    fun clearSoftSkillsActionMessage() {
        repository.clearSoftSkillsActionMessage()
    }

    fun navigateBack(): Boolean {
        if (tabHistory.isNotEmpty()) {
            _currentTab.value = tabHistory.removeLast()
            updateCanNavigateBack()
            return true
        }
        val cur = _currentTab.value
        val homeTab = resolveStartTab()
        if (cur != homeTab && cur != MainTab.AUTH) {
            _currentTab.value = homeTab
            updateCanNavigateBack()
            return true
        }
        return false
    }

    fun selectDashboardDay(day: DashboardDay) {
        _dashboardDay.value = day
    }

    fun toggleHomework(id: String) {
        repository.toggleHomework(id)
    }

    fun claimDailyGift(onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            val resultMessage = repository.claimDailyGift()
            onResult(resultMessage)
        }
    }

    fun toggleInfiniteStars(enabled: Boolean) {
        repository.setInfiniteStars(enabled)
    }

    fun toggleCompactSchedule(enabled: Boolean) {
        sessionManager.isCompactSchedule = enabled
        _isCompactSchedule.value = enabled
    }

    fun toggleHideExtraActivities(enabled: Boolean) {
        sessionManager.hideExtraActivities = enabled
        _hideExtraActivities.value = enabled
    }

    fun toggleShowWeightedGpa(enabled: Boolean) {
        sessionManager.showWeightedGpa = enabled
        _showWeightedGpa.value = enabled
        repository.refreshLiveGpaAndRating()
    }

    fun toggleHideCompletedQuests(enabled: Boolean) {
        sessionManager.hideCompletedQuests = enabled
        _hideCompletedQuests.value = enabled
    }

    fun toggleEnableSpringPhysics(enabled: Boolean) {
        sessionManager.enableSpringPhysics = enabled
        _enableSpringPhysics.value = enabled
    }

    fun toggleHideEmptyScheduleDays(enabled: Boolean) {
        sessionManager.hideEmptyScheduleDays = enabled
        _hideEmptyScheduleDays.value = enabled
    }

    fun setGpaTargetScore(target: Float) {
        sessionManager.gpaTargetScore = target
        _gpaTargetScore.value = target
    }

    fun setAutoRefreshMinutes(minutes: Int) {
        sessionManager.autoRefreshIntervalMinutes = minutes
        _autoRefreshMinutes.value = minutes
    }

    fun setStartTab(tabName: String) {
        sessionManager.startTab = tabName
        _startTab.value = tabName
    }

    fun toggleHapticFeedback(enabled: Boolean) {
        sessionManager.hapticFeedbackEnabled = enabled
        _hapticFeedbackEnabled.value = enabled
    }

    fun toggleHideCompletedHomework(enabled: Boolean) {
        sessionManager.hideCompletedHomework = enabled
        _hideCompletedHomework.value = enabled
    }

    fun setThemeMode(mode: String) {
        sessionManager.themeMode = mode
        _themeMode.value = mode
    }

    fun toggleAmoledDark(enabled: Boolean) {
        sessionManager.isAmoledDark = enabled
        _isAmoledDark.value = enabled
    }

    fun setDockStyle(style: String) {
        val normalized = if (style == "CAPSULE") "CAPSULE" else "CONNECTED"
        sessionManager.dockStyle = normalized
        _dockStyle.value = normalized
    }

    fun setDockRightAction(action: String) {
        val normalized = when (action) {
            "SETTINGS", "SEARCH", "DRAWER", "NONE" -> action
            else -> "SETTINGS"
        }
        sessionManager.dockRightAction = normalized
        _dockRightAction.value = normalized
        if (normalized == "SEARCH" && _searchPlacement.value != "DOCK") {
            sessionManager.searchPlacement = "DOCK"
            _searchPlacement.value = "DOCK"
        } else if (normalized != "SEARCH" && _dockStyle.value == "CAPSULE" && _searchPlacement.value == "DOCK") {
            sessionManager.searchPlacement = "HEADER_RIGHT"
            _searchPlacement.value = "HEADER_RIGHT"
        }
    }

    fun setSearchPlacement(placement: String) {
        val normalized = when (placement) {
            "DOCK", "HEADER_LEFT", "HEADER_RIGHT", "HIDDEN" -> placement
            else -> "DOCK"
        }
        sessionManager.searchPlacement = normalized
        _searchPlacement.value = normalized
        if (normalized == "DOCK" && _dockStyle.value == "CAPSULE" && _dockRightAction.value != "SEARCH") {
            sessionManager.dockRightAction = "SEARCH"
            _dockRightAction.value = "SEARCH"
        } else if (normalized != "DOCK" && _dockStyle.value == "CAPSULE" && _dockRightAction.value == "SEARCH") {
            sessionManager.dockRightAction = "SETTINGS"
            _dockRightAction.value = "SETTINGS"
        }
    }

    fun setAccentPreset(id: String, customArgb: Int? = null) {
        sessionManager.accentPresetId = id
        _accentPresetId.value = id
        sessionManager.isMonetEnabled = (id == "MONET")
        if (customArgb != null) {
            sessionManager.customAccentArgb = customArgb
            _customAccentArgb.value = customArgb
        }
    }

    fun setWallpaper(path: String?) {
        sessionManager.wallpaperPath = path
        _wallpaperPath.value = path
        if (!path.isNullOrBlank()) {
            val extracted = ru.mesh.expressive.ui.theme.extractWallpaperSeedColor(path)
            if (extracted != null) {
                val argb = android.graphics.Color.argb(
                    (extracted.alpha * 255f + 0.5f).toInt().coerceIn(0, 255),
                    (extracted.red * 255f + 0.5f).toInt().coerceIn(0, 255),
                    (extracted.green * 255f + 0.5f).toInt().coerceIn(0, 255),
                    (extracted.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
                )
                sessionManager.wallpaperAccentArgb = argb
                _wallpaperAccentArgb.value = argb
            }
        } else if (_accentPresetId.value == ru.mesh.expressive.ui.theme.ACCENT_WALLPAPER_ID) {
            setAccentPreset(ru.mesh.expressive.ui.theme.ACCENT_MONET_ID)
        }
    }

    fun setWallpaperDim(dim: Float) {
        val clamped = dim.coerceIn(0f, 0.9f)
        sessionManager.wallpaperDim = clamped
        _wallpaperDim.value = clamped
    }

    fun setWallpaperBlur(blur: Float) {
        val clamped = blur.coerceIn(0f, 50f)
        sessionManager.wallpaperBlur = clamped
        _wallpaperBlur.value = clamped
    }

    fun toggleTranslucentCards(enabled: Boolean) {
        sessionManager.isTranslucentCards = enabled
        _isTranslucentCards.value = enabled
    }

    fun setCardOpacity(alpha: Float) {
        val clamped = alpha.coerceIn(0.35f, 1f)
        sessionManager.cardOpacity = clamped
        _cardOpacity.value = clamped
    }

    fun setDockTabs(tabs: List<MainTab>) {
        val sanitized = tabs.filter { it != MainTab.AUTH }.distinct().take(5)
        if (sanitized.size < 2) return
        sessionManager.dockTabsOrder = sanitized.joinToString(",") { it.name }
        _rawDockTabs.value = sanitized
    }

    fun resetDockTabs() {
        val defaults = DEFAULT_DOCK_TABS
        sessionManager.dockTabsOrder = defaults.joinToString(",") { it.name }
        _rawDockTabs.value = defaults
    }

    fun toggleDrawerTabVisibility(tab: MainTab, visible: Boolean) {
        if (tab == MainTab.AUTH) return
        if (tab == MainTab.SETTINGS && !visible) return
        val updated = _drawerVisibleTabs.value.toMutableSet().apply {
            if (visible) add(tab) else remove(tab)
            add(MainTab.SETTINGS)
        }
        sessionManager.drawerVisibleTabs = updated.joinToString(",") { it.name }
        _drawerVisibleTabs.value = updated
    }

    fun clearPendingMarkSubjectScroll() { _pendingMarkSubjectScroll.value = null }
    fun clearPendingHomeworkScrollId() { _pendingHomeworkScrollId.value = null }
    fun clearPendingScheduleSubjectScroll() { _pendingScheduleSubjectScroll.value = null }
    fun clearPendingSettingsTab() { _pendingSettingsTab.value = null }
    fun clearPendingSettingsCardKey() { _pendingSettingsCardKey.value = null }

    fun navigateFromSearch(result: DockSearchResult) {
        when {
            result.subjectKey != null -> {
                setMarksViewMode(MarksViewMode.BY_SUBJECT)
                _pendingMarkSubjectScroll.value = result.subjectKey
                selectTab(MainTab.MARKS)
            }
            result.homeworkId != null -> {
                _pendingHomeworkScrollId.value = result.homeworkId
                selectTab(MainTab.HOMEWORK)
            }
            result.lessonSubject != null -> {
                _pendingScheduleSubjectScroll.value = result.lessonSubject
                selectTab(MainTab.SCHEDULE)
            }
            result.settingsTabKey != null -> {
                _pendingSettingsTab.value = result.settingsTabKey
                _pendingSettingsCardKey.value = result.id
                selectTab(MainTab.SETTINGS)
            }
            else -> selectTab(result.targetTab)
        }
    }

    private fun fixEnToRuLayout(input: String): String {
        val en = "qwertyuiop[]asdfghjkl;'zxcvbnm,."
        val ru = "йцукенгшщзхъфывапролджэячсмитьбю"
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = en.indexOf(ch)
            sb.append(if (idx >= 0) ru[idx] else ch)
        }
        return sb.toString()
    }

    private fun damerauLevenshtein(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        if (n == 0) return m
        if (m == 0) return n
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = minOf(v, dp[i - 2][j - 2] + cost)
                }
                dp[i][j] = v
            }
        }
        return dp[n][m]
    }

    /**
     * Returns match rank (lower is better; null = no match). Supports exact, prefix, substring,
     * QWERTY layout correction, and Damerau-Levenshtein distance up to 3 edits.
     */
    private fun fuzzyScore(rawQuery: String, vararg fields: String): Int? {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return null
        val qRu = fixEnToRuLayout(q)
        val queries = if (qRu != q) listOf(q, qRu) else listOf(q)
        var best: Int? = null

        for (field in fields) {
            val f = field.lowercase().trim()
            if (f.isEmpty()) continue
            val words = f.split(' ', ',', '.', ';', ':', '(', ')', '-', '—', '/')
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            for (variant in queries) {
                if (f == variant) return 0
                if (f.startsWith(variant) || words.any { it.startsWith(variant) }) {
                    best = minOf(best ?: Int.MAX_VALUE, 1)
                    continue
                }
                if (f.contains(variant)) {
                    best = minOf(best ?: Int.MAX_VALUE, 2)
                    continue
                }
                if (variant.length >= 2) {
                    val maxAllowed = when {
                        variant.length <= 3 -> 1
                        variant.length <= 5 -> 2
                        else -> 3
                    }
                    for (w in words) {
                        val candidateSlice = if (w.length > variant.length + 2) w.take(variant.length + 1) else w
                        val dFull = damerauLevenshtein(variant, w)
                        val dPref = damerauLevenshtein(variant, candidateSlice)
                        val d = minOf(dFull, dPref)
                        if (d <= maxAllowed) {
                            best = minOf(best ?: Int.MAX_VALUE, 3 + d)
                        }
                    }
                    if (f.length <= variant.length + 4) {
                        val dWhole = damerauLevenshtein(variant, f)
                        if (dWhole <= maxAllowed) {
                            best = minOf(best ?: Int.MAX_VALUE, 3 + dWhole)
                        }
                    }
                }
            }
        }
        return best
    }

    fun searchApp(query: String): List<DockSearchResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val scored = mutableListOf<Pair<Int, DockSearchResult>>()

        val tabEntries = listOf(
            Triple(MainTab.DASHBOARD, "Главная", "Дашборд, сводка, сегодня"),
            Triple(MainTab.SCHEDULE, "Расписание", "Уроки, звонки, кабинет"),
            Triple(MainTab.HOMEWORK, "Домашние задания", "ДЗ, задания, тесты"),
            Triple(MainTab.MARKS, "Оценки", "Успеваемость, средний балл, GPA"),
            Triple(MainTab.EXAMS, "Экзамены", "ЕГЭ, ОГЭ, подготовка"),
            Triple(MainTab.GIFTS, "Награды и подарки", "Звезды, квесты, магазин"),
            Triple(MainTab.RATING, "Рейтинг", "Класс, топ, лидеры"),
            Triple(MainTab.CLASSMATES, "Одноклассники", "Класс, ученики, дни рождения"),
            Triple(MainTab.SOFT_SKILLS, "Учебные навыки", "SoftSkills, самооценка, учитель, дисциплина, деанон"),
            Triple(MainTab.ATTENDANCE, "Посещаемость", "Пропуски, вход, школа"),
            Triple(MainTab.MEALS, "Питание", "Столовая, баланс, буфет"),
            Triple(MainTab.PORTFOLIO, "Портфолио", "Достижения, грамоты, олимпиады"),
            Triple(MainTab.SETTINGS, "Настройки", "Оформление, тема, профиль, обои")
        ).let { base ->
            if (isCollegeRegion.value) {
                base + listOf(
                    Triple(MainTab.GRADEBOOK, "Зачетная книжка", "Зачётка, экзамены, зачеты, курсовые, практика, ГИА"),
                    Triple(MainTab.STUDENT_CARD, "Студенческий билет", "Студенческий, QR-код, льготы, скидки")
                )
            } else {
                base
            }
        }
        val isGosuslugiProvider = ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.isGosuslugiProvider
        for ((tab, title, keywords) in tabEntries) {
            if (tab == MainTab.SOFT_SKILLS && isGosuslugiProvider) continue
            val score = fuzzyScore(q, title, keywords)
            if (score != null) {
                scored.add(
                    score * 10 to DockSearchResult(
                        id = "tab_${tab.name}",
                        title = title,
                        subtitle = keywords,
                        type = "TAB",
                        targetTab = tab
                    )
                )
            }
        }

        for (summary in subjectSummaries.value) {
            val score = fuzzyScore(q, summary.subject, "средний балл оценка ${summary.subject}")
            if (score != null) {
                val gpa = summary.getEffectiveAverage(_showWeightedGpa.value)
                val subtitle = if (gpa > 0.0) {
                    String.format(Locale.US, "Средний балл: %.2f", gpa)
                } else {
                    "Нет оценок"
                }
                scored.add(
                    (score * 10 + 1) to DockSearchResult(
                        id = "subj_${summary.subjectId}_${summary.subject}",
                        title = summary.subject,
                        subtitle = subtitle,
                        type = "SUBJECT",
                        targetTab = MainTab.MARKS,
                        subjectKey = summary.subject
                    )
                )
            }
        }

        val todayIso = java.time.LocalDate.now().toString()
        for (hw in homeworkList.value) {
            val rawTarget = hw.rawTargetDate.substringBefore("T").trim()
            val rawDue = hw.rawDueDate.substringBefore("T").trim()
            val effIso = rawTarget.ifBlank { rawDue }
            if (effIso.isNotBlank() && effIso < todayIso) continue
            val labelDate = (hw.targetDate + " " + hw.dueDate).lowercase()
            if (effIso.isBlank() && (labelDate.contains("вчера") || labelDate.contains("позавчера"))) continue

            val score = fuzzyScore(q, hw.subject, hw.description, "домашнее задание дз")
            if (score != null) {
                val desc = hw.description.trim().replace('\n', ' ')
                scored.add(
                    (score * 10 + 2) to DockSearchResult(
                        id = "hw_${hw.id}",
                        title = hw.subject.ifBlank { "Домашнее задание" },
                        subtitle = if (desc.length > 72) desc.take(72) + "..." else desc,
                        type = "HOMEWORK",
                        targetTab = MainTab.HOMEWORK,
                        homeworkId = hw.id
                    )
                )
            }
        }

        val uniqueLessons = (scheduleToday.value + scheduleTomorrow.value).distinctBy { it.subject }
        for (lesson in uniqueLessons) {
            val score = fuzzyScore(q, lesson.subject, lesson.room, lesson.teacherName)
            if (score != null) {
                val roomPart = if (lesson.room.isNotBlank()) " • каб. ${lesson.room}" else ""
                scored.add(
                    (score * 10 + 3) to DockSearchResult(
                        id = "lesson_${lesson.id}_${lesson.subject}",
                        title = "Урок: ${lesson.subject}",
                        subtitle = "${lesson.startTime}–${lesson.endTime}$roomPart",
                        type = "SCHEDULE",
                        targetTab = MainTab.SCHEDULE,
                        lessonSubject = lesson.subject
                    )
                )
            }
        }

        data class SettingEntry(val id: String, val title: String, val subtitle: String, val tabKey: String)
        val settingsEntries = listOf(
            SettingEntry("cfg_theme", "Тема и цвета", "Оформление, Monet, акцентная палитра", "APPEARANCE"),
            SettingEntry("cfg_wallpaper", "Обои и прозрачность", "Фон экрана, затемнение, размытие, плашки", "APPEARANCE"),
            SettingEntry("cfg_dock", "Нижняя панель (Dock)", "Стиль панели, вкладки, кнопка действия", "APPEARANCE"),
            SettingEntry("cfg_drawer", "Боковое меню", "Скрытие и показ разделов меню", "APPEARANCE"),
            SettingEntry("cfg_notify", "Уведомления об оценках", "Новые оценки, точки, дни рождения", "NOTIFICATIONS"),
            SettingEntry("cfg_gpa", "Средний балл и округление", "Пороги оценок, цель GPA, взвешенный балл", "STUDY"),
            SettingEntry("cfg_updates", "Обновления приложения", "Проверка новой версии на GitHub", "GENERAL")
        )
        for (entry in settingsEntries) {
            val score = fuzzyScore(q, entry.title, entry.subtitle)
            if (score != null) {
                scored.add(
                    (score * 10 + 4) to DockSearchResult(
                        id = entry.id,
                        title = entry.title,
                        subtitle = entry.subtitle,
                        type = "SETTINGS",
                        targetTab = MainTab.SETTINGS,
                        settingsTabKey = entry.tabKey
                    )
                )
            }
        }

        return scored
            .sortedBy { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(16)
    }

    private fun parseDockTabs(raw: String): List<MainTab> {
        val parsed = raw.split(",")
            .mapNotNull { name ->
                val trimmed = name.trim()
                if (trimmed.isEmpty()) null
                else runCatching { MainTab.valueOf(trimmed) }.getOrNull()
            }
            .filter { it != MainTab.AUTH }
            .distinct()
            .take(5)
        return if (parsed.size >= 2) parsed else DEFAULT_DOCK_TABS
    }

    private fun parseDrawerVisibleTabs(raw: String): Set<MainTab> {
        val parsed = raw.split(",")
            .mapNotNull { name ->
                val trimmed = name.trim()
                if (trimmed.isEmpty()) null
                else runCatching { MainTab.valueOf(trimmed) }.getOrNull()
            }
            .filter { it != MainTab.AUTH }
            .toMutableSet()
        if (parsed.isEmpty()) return DEFAULT_DRAWER_TABS
        if (!sessionManager.migratedSoftSkillsDrawerV1) {
            parsed.add(MainTab.SOFT_SKILLS)
            sessionManager.migratedSoftSkillsDrawerV1 = true
            sessionManager.drawerVisibleTabs = parsed.joinToString(",") { it.name }
        }
        if (!sessionManager.migratedCollegeDrawerV1) {
            parsed.add(MainTab.GRADEBOOK)
            parsed.add(MainTab.STUDENT_CARD)
            sessionManager.migratedCollegeDrawerV1 = true
            sessionManager.drawerVisibleTabs = parsed.joinToString(",") { it.name }
        }
        parsed.add(MainTab.SETTINGS)
        return parsed
    }

    companion object {
        private val DEFAULT_DOCK_TABS = listOf(
            MainTab.DASHBOARD,
            MainTab.SCHEDULE,
            MainTab.HOMEWORK,
            MainTab.MARKS
        )
        private val DEFAULT_DRAWER_TABS = setOf(
            MainTab.MEALS,
            MainTab.ATTENDANCE,
            MainTab.CLASSMATES,
            MainTab.SOFT_SKILLS,
            MainTab.PORTFOLIO,
            MainTab.GIFTS,
            MainTab.RATING,
            MainTab.GRADEBOOK,
            MainTab.STUDENT_CARD,
            MainTab.SETTINGS
        )
    }

    fun setStudyPeriodMode(mode: String) {
        sessionManager.studyPeriodMode = mode
        _studyPeriodMode.value = mode
    }

    fun toggleSnowEnabled(enabled: Boolean) {
        sessionManager.isSnowEnabled = enabled
        _isSnowEnabled.value = enabled
    }

    fun setSnowMode(mode: String) {
        sessionManager.snowMode = mode
        _snowMode.value = mode
    }

    fun toggleSnowOverCards(enabled: Boolean) {
        sessionManager.snowOverCards = enabled
        _snowOverCards.value = enabled
    }

    fun setSnowShape(shape: String) {
        sessionManager.snowShape = shape
        _snowShape.value = shape
    }

    fun setSnowCustomCount(count: Int, persist: Boolean = true) {
        _snowCustomCount.value = count
        if (persist) sessionManager.snowCustomCount = count
    }

    fun setSnowCustomSpeed(speed: Float, persist: Boolean = true) {
        _snowCustomSpeed.value = speed
        if (persist) sessionManager.snowCustomSpeed = speed
    }

    fun setSnowCustomWind(wind: Float, persist: Boolean = true) {
        _snowCustomWind.value = wind
        if (persist) sessionManager.snowCustomWind = wind
    }

    fun setSnowCustomSize(size: Float, persist: Boolean = true) {
        _snowCustomSize.value = size
        if (persist) sessionManager.snowCustomSize = size
    }

    fun persistSnowCustomSettings() {
        sessionManager.snowCustomCount = _snowCustomCount.value
        sessionManager.snowCustomSpeed = _snowCustomSpeed.value
        sessionManager.snowCustomWind = _snowCustomWind.value
        sessionManager.snowCustomSize = _snowCustomSize.value
    }

    fun unlockReward(id: String) {
        repository.unlockReward(id)
    }

    fun sendGift(
        rewardId: String,
        costStars: Int,
        gamificationId: String,
        comment: String,
        isAnonymous: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val (success, message) = repository.sendGift(
                rewardId = rewardId,
                costStars = costStars,
                gamificationId = gamificationId,
                comment = comment,
                isAnonymous = isAnonymous
            )
            onResult(success, message)
        }
    }

    fun saveAuthToken(token: String) {
        if (sessionManager.authToken != token) {
            sessionManager.clearSessionIdentity(clearProfileId = true)
        }
        sessionManager.authToken = token
        _currentTab.value = resolveStartTab()
        updateCanNavigateBack()
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.saveAuthToken(token)
            } catch (_: Exception) {
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun refreshData(force: Boolean = true) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.fetchRemoteData(forceRefresh = force)
                if (_currentTab.value == MainTab.SOFT_SKILLS || softSkillsState.value.periods.isNotEmpty()) {
                    repository.fetchSoftSkills(
                        requestedAcademicYearId = softSkillsState.value.selectedAcademicYearId,
                        requestedPeriodId = softSkillsState.value.selectedPeriodId
                    )
                }
            } catch (_: Exception) {
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            try {
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                android.webkit.CookieManager.getInstance().flush()
            } catch (_: Exception) {}
            repository.logout()
            sessionManager.clear()
            _currentTab.value = MainTab.AUTH
        }
    }

    fun logout() {
        try {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
            android.webkit.CookieManager.getInstance().flush()
        } catch (_: Exception) {}
        repository.logout()
        _currentTab.value = MainTab.AUTH
    }

    fun autoCompleteAllQuests(onCompleted: (AutoCompleteResult) -> Unit) {
        viewModelScope.launch {
            _isAutoCompleting.value = true
            val result = repository.autoCompleteAllQuests()
            _isAutoCompleting.value = false
            onCompleted(result)
        }
    }

    fun uploadAvatar(bytes: ByteArray, fileName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.uploadAvatar(bytes, fileName)
            onResult(success)
        }
    }

    fun deleteAvatar(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.deleteAvatar()
            onResult(success)
        }
    }

    private val _isGiftSendActive = MutableStateFlow(false)
    val isGiftSendActive: StateFlow<Boolean> = _isGiftSendActive.asStateFlow()

    private val _selectedGiftForSend = MutableStateFlow<RewardItem?>(null)
    val selectedGiftForSend: StateFlow<RewardItem?> = _selectedGiftForSend.asStateFlow()

    private val _targetRecipientGamifId = MutableStateFlow<String?>(null)
    val targetRecipientGamifId: StateFlow<String?> = _targetRecipientGamifId.asStateFlow()

    private val _schoolClasses = MutableStateFlow<List<SchoolClassSearchItem>>(emptyList())
    val schoolClasses: StateFlow<List<SchoolClassSearchItem>> = _schoolClasses.asStateFlow()

    private val _selectedSchoolClassUid = MutableStateFlow<String?>(null)
    val selectedSchoolClassUid: StateFlow<String?> = _selectedSchoolClassUid.asStateFlow()

    private val _schoolClassStudents = MutableStateFlow<List<ClassmateItem>>(emptyList())
    val schoolClassStudents: StateFlow<List<ClassmateItem>> = _schoolClassStudents.asStateFlow()

    private val _isSchoolStudentsLoading = MutableStateFlow(false)
    val isSchoolStudentsLoading: StateFlow<Boolean> = _isSchoolStudentsLoading.asStateFlow()

    fun loadSchoolClassesIfNeeded() {
        if (_schoolClasses.value.isNotEmpty()) return
        viewModelScope.launch {
            _isSchoolStudentsLoading.value = true
            try {
                val classes = repository.fetchSchoolClasses()
                _schoolClasses.value = classes
                val defaultClassUid = _selectedSchoolClassUid.value
                    ?: classes.firstOrNull { it.uid != studentProfile.value.classUid }?.uid
                    ?: classes.firstOrNull()?.uid
                if (!defaultClassUid.isNullOrBlank()) {
                    selectSchoolClass(defaultClassUid)
                }
            } finally {
                _isSchoolStudentsLoading.value = false
            }
        }
    }

    fun selectSchoolClass(classUid: String) {
        _selectedSchoolClassUid.value = classUid
        viewModelScope.launch {
            _isSchoolStudentsLoading.value = true
            try {
                _schoolClassStudents.value = repository.fetchClassStudents(classUid)
            } finally {
                _isSchoolStudentsLoading.value = false
            }
        }
    }

    fun openGiftSend(gift: RewardItem? = null, recipientGamifId: String? = null) {
        _selectedGiftForSend.value = gift
        _targetRecipientGamifId.value = recipientGamifId
        _isGiftSendActive.value = true
    }

    fun closeGiftSend() {
        _isGiftSendActive.value = false
        _selectedGiftForSend.value = null
        _targetRecipientGamifId.value = null
    }

    private val _roundingLimits = MutableStateFlow(repository.getCachedRoundingLimits())
    val roundingLimits: StateFlow<RoundingLimits> = _roundingLimits.asStateFlow()

    private val _calculatorSubject = MutableStateFlow<SubjectSummary?>(null)
    val calculatorSubject: StateFlow<SubjectSummary?> = _calculatorSubject.asStateFlow()

    fun openMarkCalculator(subject: SubjectSummary) {
        _calculatorSubject.value = subject
        viewModelScope.launch {
            _roundingLimits.value = repository.fetchRoundingLimits()
        }
    }

    fun closeMarkCalculator() {
        _calculatorSubject.value = null
    }

    fun updateManualRoundingLimits(three: Double, four: Double, five: Double) {
        sessionManager.manualRoundingLimit3 = three.toFloat()
        sessionManager.manualRoundingLimit4 = four.toFloat()
        sessionManager.manualRoundingLimit5 = five.toFloat()
        sessionManager.isManualRoundingOverride = true
        _roundingLimits.value = repository.getCachedRoundingLimits()
    }

    fun resetRoundingLimitsToServer() {
        sessionManager.isManualRoundingOverride = false
        _roundingLimits.value = repository.getCachedRoundingLimits()
        viewModelScope.launch {
            _roundingLimits.value = repository.fetchRoundingLimits()
        }
    }

    private val _selectedLessonForDetails = MutableStateFlow<LessonScheduleItem?>(null)
    val selectedLessonForDetails: StateFlow<LessonScheduleItem?> = _selectedLessonForDetails.asStateFlow()

    private val _isLessonDetailsLoading = MutableStateFlow(false)
    val isLessonDetailsLoading: StateFlow<Boolean> = _isLessonDetailsLoading.asStateFlow()

    private val _selectedMarkLesson = MutableStateFlow<LessonScheduleItem?>(null)
    val selectedMarkLesson: StateFlow<LessonScheduleItem?> = _selectedMarkLesson.asStateFlow()

    private val _selectedMarkDetailed = MutableStateFlow<DetailedMarkResponseDTO?>(null)
    val selectedMarkDetailed: StateFlow<DetailedMarkResponseDTO?> = _selectedMarkDetailed.asStateFlow()

    private val _isMarkDetailedLoading = MutableStateFlow(false)
    val isMarkDetailedLoading: StateFlow<Boolean> = _isMarkDetailedLoading.asStateFlow()

    private val _markSubjectRanks = MutableStateFlow<List<AcademicClassRankItem>>(emptyList())
    val markSubjectRanks: StateFlow<List<AcademicClassRankItem>> = _markSubjectRanks.asStateFlow()

    private val _isMarkSubjectRanksLoading = MutableStateFlow(false)
    val isMarkSubjectRanksLoading: StateFlow<Boolean> = _isMarkSubjectRanksLoading.asStateFlow()

    fun openLessonDetails(lesson: LessonScheduleItem) {
        _selectedLessonForDetails.value = lesson
        val lessonIdLong = lesson.id.replace("ev_", "").substringBefore("_").toLongOrNull()
        if (lessonIdLong != null && lessonIdLong > 0) {
            viewModelScope.launch {
                _isLessonDetailsLoading.value = true
                val detailed = repository.fetchLessonDetails(lessonIdLong)
                if (detailed != null) {
                    _selectedLessonForDetails.value = lesson.copy(
                        room = if (detailed.room.isNotBlank()) detailed.room else lesson.room,
                        teacherName = if (detailed.teacherName.isNotBlank() && detailed.teacherName != "Учитель") detailed.teacherName else lesson.teacherName,
                        homework = detailed.homework ?: lesson.homework,
                        topic = detailed.topic ?: lesson.topic,
                        mark = detailed.mark ?: lesson.mark,
                        rawMark = detailed.rawMark ?: lesson.rawMark,
                        isPoint = detailed.isPoint || lesson.isPoint,
                        pointDate = detailed.pointDate ?: lesson.pointDate,
                        markId = detailed.markId ?: lesson.markId,
                        markWeight = if (detailed.mark != null) detailed.markWeight else lesson.markWeight,
                        markComment = detailed.markComment ?: lesson.markComment,
                        markControlForm = detailed.markControlForm ?: lesson.markControlForm,
                        markCreatedAt = detailed.markCreatedAt ?: lesson.markCreatedAt,
                        testMaterials = detailed.testMaterials,
                        fileMaterials = detailed.fileMaterials,
                        materialsCount = detailed.fileMaterials.size + detailed.testMaterials.size
                    )
                }
                _isLessonDetailsLoading.value = false
            }
        }
    }

    fun closeLessonDetails() {
        _selectedLessonForDetails.value = null
    }

    fun openMarkDetails(lesson: LessonScheduleItem) {
        _selectedMarkLesson.value = lesson
        _selectedMarkDetailed.value = null
        val targetMarkId = lesson.markId ?: lesson.id.replace("ev_", "").substringBefore("_").toLongOrNull()
        viewModelScope.launch {
            _isMarkSubjectRanksLoading.value = true
            _isMarkDetailedLoading.value = true
            try {
                if (targetMarkId != null && targetMarkId > 0) {
                    val detailed = repository.fetchMarkDetails(targetMarkId)
                    _selectedMarkDetailed.value = detailed
                }
            } catch (_: Exception) {
            } finally {
                _isMarkDetailedLoading.value = false
            }

            val ranks = repository.fetchLessonClassRank(lesson)
            _markSubjectRanks.value = ranks
            _isMarkSubjectRanksLoading.value = false
        }
    }

    fun openMarkDetails(mark: ru.mesh.expressive.data.model.MarkItem) {
        val pseudoLesson = LessonScheduleItem(
            id = mark.id,
            subject = mark.subject,
            subjectId = mark.subjectId,
            date = mark.date,
            mark = if (mark.value in 2..5) mark.value else null,
            rawMark = mark.rawValue,
            isPoint = mark.isPoint,
            pointDate = mark.pointDate,
            markId = mark.id.toLongOrNull(),
            markWeight = mark.weight,
            markComment = mark.comment,
            markControlForm = mark.controlFormName,
            markCreatedAt = mark.createdAt,
            isPointCorrected = mark.isPointCorrected,
            hasCorrection = mark.hasCorrection
        )
        openMarkDetails(pseudoLesson)
    }

    fun closeMarkDetails() {
        _selectedMarkLesson.value = null
        _selectedMarkDetailed.value = null
        _markSubjectRanks.value = emptyList()
    }

    private val _downloadedFileNames = MutableStateFlow<Set<String>>(emptySet())
    val downloadedFileNames: StateFlow<Set<String>> = _downloadedFileNames.asStateFlow()

    private val _currentlyDownloadingUrl = MutableStateFlow<String?>(null)
    val currentlyDownloadingUrl: StateFlow<String?> = _currentlyDownloadingUrl.asStateFlow()

    fun refreshDownloadedFiles(context: android.content.Context) {
        _downloadedFileNames.value = ru.mesh.expressive.util.MeshFileDownloader.getDownloadedFileNames(context)
    }

    private val _selectedHomeworkForDetails = MutableStateFlow<ru.mesh.expressive.data.model.HomeworkItem?>(null)
    val selectedHomeworkForDetails: StateFlow<ru.mesh.expressive.data.model.HomeworkItem?> = _selectedHomeworkForDetails.asStateFlow()

    private val _isLoadingHomeworkMaterials = MutableStateFlow(false)
    val isLoadingHomeworkMaterials: StateFlow<Boolean> = _isLoadingHomeworkMaterials.asStateFlow()

    private fun findLessonIdInSchedule(homework: ru.mesh.expressive.data.model.HomeworkItem): Long? {
        val targetDate = homework.rawTargetDate.ifBlank { homework.rawDueDate }.substringBefore("T")
        val candidates = if (targetDate.isNotBlank()) weekSchedule.value[targetDate].orEmpty() else emptyList()
        val matched = candidates.firstOrNull {
            it.subject.equals(homework.subject, ignoreCase = true)
        } ?: weekSchedule.value.values.flatten().firstOrNull {
            it.subject.equals(homework.subject, ignoreCase = true) &&
                !it.homework.isNullOrBlank() &&
                it.homework.trim() == homework.description.trim()
        }
        return matched?.id?.toLongOrNull()
    }

    fun openHomeworkDetails(
        homework: ru.mesh.expressive.data.model.HomeworkItem,
        forceRefresh: Boolean = false
    ) {
        val (preFiles, preTests) = ru.mesh.expressive.data.repository.partitionTestAndFileMaterials(
            homework.teacherFiles,
            homework.testMaterials
        )
        val hasMisclassifiedTestInFiles = preFiles.size != homework.teacherFiles.size ||
            preTests.size != homework.testMaterials.size
        val normalizedHomework = if (hasMisclassifiedTestInFiles) {
            homework.copy(
                teacherFiles = preFiles,
                testMaterials = preTests,
                hasDigitalTest = homework.hasDigitalTest || preTests.isNotEmpty()
            )
        } else homework

        _selectedHomeworkForDetails.value = normalizedHomework
        val directLessonId = normalizedHomework.lessonId?.takeIf { it > 0L }
        val initialLessonId = directLessonId ?: findLessonIdInSchedule(normalizedHomework)
        val targetDate = normalizedHomework.rawTargetDate.ifBlank { normalizedHomework.rawDueDate }.substringBefore("T")

        val hasUnenrichedTestUrl = normalizedHomework.testMaterials.any { item ->
            val u = item.url.orEmpty()
            u.isBlank() ||
                (u.contains("/launcher/") && !u.contains("context=") && !u.contains("registration=")) ||
                (!u.contains("/launcher/") && u.contains("uchebnik.mos.ru/cms/materials/"))
        }
        val needsMaterialsFetch = forceRefresh ||
            hasMisclassifiedTestInFiles ||
            normalizedHomework.teacherFiles.isEmpty() ||
            normalizedHomework.testMaterials.isEmpty() ||
            hasUnenrichedTestUrl ||
            (normalizedHomework.hasDigitalTest && normalizedHomework.digitalTestUrl.isNullOrBlank())
        val hasMaterialRefs = !normalizedHomework.materialRefs.isNullOrEmpty() || normalizedHomework.hasDigitalTest
        val canLoadDateRange = initialLessonId == null && targetDate.length == 10 &&
            (normalizedHomework.hasDigitalTest || normalizedHomework.materialsCount > 0 || !normalizedHomework.materialRefs.isNullOrEmpty() || hasMisclassifiedTestInFiles)
        if (needsMaterialsFetch && ((initialLessonId != null && initialLessonId > 0) || hasMaterialRefs || canLoadDateRange || hasMisclassifiedTestInFiles)) {
            _isLoadingHomeworkMaterials.value = true
            viewModelScope.launch {
                try {
                    var lessonId = initialLessonId
                    if (lessonId == null && targetDate.length == 10) {
                        val loaded = repository.loadScheduleForDateRange(targetDate, targetDate)
                        if (loaded) {
                            lessonId = findLessonIdInSchedule(normalizedHomework)
                        }
                    }

                    var resolvedFiles = if (forceRefresh || hasMisclassifiedTestInFiles) emptyList() else normalizedHomework.teacherFiles
                    var resolvedTests = if (forceRefresh || hasUnenrichedTestUrl) emptyList() else normalizedHomework.testMaterials
                    var fetchedFromServer = false

                    if (lessonId != null && lessonId > 0) {
                        val detailed = repository.fetchLessonDetails(lessonId)
                        if (detailed != null) {
                            fetchedFromServer = true
                            resolvedFiles = detailed.fileMaterials
                            if (detailed.testMaterials.isNotEmpty()) resolvedTests = detailed.testMaterials
                        }
                    }

                    if (!normalizedHomework.materialRefs.isNullOrEmpty() &&
                        (resolvedTests.isEmpty() || forceRefresh || hasMisclassifiedTestInFiles || hasUnenrichedTestUrl)
                    ) {
                        val (hwFiles, hwTests) = repository.fetchHomeworkMaterials(normalizedHomework)
                        if (hwFiles.isNotEmpty() || hwTests.isNotEmpty()) {
                            fetchedFromServer = true
                        }
                        if (hwFiles.isNotEmpty()) {
                            resolvedFiles = (resolvedFiles + hwFiles).distinctBy { "${it.title}_${it.url}" }
                        }
                        if (hwTests.isNotEmpty()) {
                            resolvedTests = (hwTests + resolvedTests).distinctBy { "${it.title}_${it.url}" }
                        }
                    }

                    val (finalFiles, finalTests) = ru.mesh.expressive.data.repository.partitionTestAndFileMaterials(
                        resolvedFiles,
                        resolvedTests
                    )

                    if (fetchedFromServer || finalFiles.isNotEmpty() || finalTests.isNotEmpty() || hasMisclassifiedTestInFiles) {
                        val firstTestUrl = finalTests.firstOrNull { !it.url.isNullOrBlank() }?.url
                        repository.updateHomeworkWithMaterials(
                            homeworkId = normalizedHomework.id,
                            lessonId = lessonId,
                            fileMaterials = finalFiles,
                            testMaterials = finalTests,
                            digitalTestUrl = firstTestUrl,
                            replaceFiles = fetchedFromServer || hasMisclassifiedTestInFiles
                        )
                        val current = _selectedHomeworkForDetails.value
                        if (current?.id == normalizedHomework.id) {
                            val mergedTests = finalTests.ifEmpty { current.testMaterials }
                            val mergedFiles = if (fetchedFromServer || hasMisclassifiedTestInFiles) finalFiles else finalFiles.ifEmpty { current.teacherFiles }
                            val (safeFiles, safeTests) = ru.mesh.expressive.data.repository.partitionTestAndFileMaterials(mergedFiles, mergedTests)
                            _selectedHomeworkForDetails.value = current.copy(
                                lessonId = current.lessonId ?: lessonId,
                                teacherFiles = safeFiles,
                                testMaterials = safeTests,
                                hasDigitalTest = current.hasDigitalTest || safeTests.isNotEmpty(),
                                digitalTestUrl = firstTestUrl ?: safeTests.firstOrNull { !it.url.isNullOrBlank() }?.url ?: current.digitalTestUrl,
                                materialsCount = maxOf(current.materialsCount, safeFiles.size + safeTests.size)
                            )
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    _isLoadingHomeworkMaterials.value = false
                }
            }
        } else {
            _isLoadingHomeworkMaterials.value = false
        }
    }

    fun closeHomeworkDetails() {
        _isLoadingHomeworkMaterials.value = false
        _selectedHomeworkForDetails.value = null
    }

    fun openAttachment(context: android.content.Context, url: String, fileName: String) {
        refreshDownloadedFiles(context)
        if (ru.mesh.expressive.util.MeshFileDownloader.isDownloaded(context, fileName)) {
            val file = ru.mesh.expressive.util.MeshFileDownloader.getAttachmentFile(context, fileName)
            val uri = ru.mesh.expressive.util.MeshFileDownloader.getFileUri(context, file)
            val mime = ru.mesh.expressive.util.MeshFileDownloader.getMimeType(fileName)
            ru.mesh.expressive.util.MeshFileDownloader.openFile(context, uri, mime, fileName)
        } else {
            downloadAttachment(context, url, fileName, openAfterDownload = true)
        }
    }

    fun shareAttachment(context: android.content.Context, fileName: String) {
        ru.mesh.expressive.util.MeshFileDownloader.shareFile(context, fileName)
    }

    private val _isAttachmentUploading = MutableStateFlow(false)
    val isAttachmentUploading: StateFlow<Boolean> = _isAttachmentUploading.asStateFlow()

    fun uploadHomeworkAttachment(homeworkEntryStudentId: Long, fileUri: android.net.Uri, context: android.content.Context) {
        viewModelScope.launch {
            _isAttachmentUploading.value = true
            repository.uploadHomeworkAttachment(homeworkEntryStudentId, fileUri, context)
            _isAttachmentUploading.value = false
            _selectedHomeworkForDetails.value = homeworkList.value.find { it.homeworkEntryStudentId == homeworkEntryStudentId }
        }
    }

    fun deleteHomeworkAttachment(homeworkEntryStudentId: Long, fileId: Long) {
        viewModelScope.launch {
            repository.deleteHomeworkAttachment(homeworkEntryStudentId, fileId)
            _selectedHomeworkForDetails.value = homeworkList.value.find { it.homeworkEntryStudentId == homeworkEntryStudentId }
        }
    }

    private val _activeTestExecutionUrl = MutableStateFlow<String?>(null)
    val activeTestExecutionUrl: StateFlow<String?> = _activeTestExecutionUrl.asStateFlow()

    private val _activeTestExecutionTitle = MutableStateFlow<String?>(null)
    val activeTestExecutionTitle: StateFlow<String?> = _activeTestExecutionTitle.asStateFlow()

    private val _busyWorkId = MutableStateFlow<String?>(null)
    val busyWorkId: StateFlow<String?> = _busyWorkId.asStateFlow()

    private var isGamificationWorkWebView = false

    fun openTestExecution(url: String, title: String = "Тестовое задание") {
        isGamificationWorkWebView = false
        _activeTestExecutionTitle.value = title
        viewModelScope.launch {
            val resolvedUrl = repository.resolveTestLaunchUrl(url)
            _activeTestExecutionUrl.value = resolvedUrl
        }
    }

    fun startGamificationWork(work: WorkItem, onError: (String) -> Unit) {
        if (_busyWorkId.value != null) return
        viewModelScope.launch {
            _busyWorkId.value = work.id
            val result = repository.launchGamificationWork(work)
            _busyWorkId.value = null
            result.onSuccess { url ->
                isGamificationWorkWebView = true
                _activeTestExecutionTitle.value = work.title.ifBlank { "Задание за звезды" }
                _activeTestExecutionUrl.value = url
            }.onFailure { err ->
                onError(err.message ?: "Не удалось открыть задание. Попробуй позже")
            }
        }
    }

    fun claimGamificationWorkPoints(work: WorkItem, onResult: (Boolean, String) -> Unit) {
        if (_busyWorkId.value != null) return
        viewModelScope.launch {
            _busyWorkId.value = work.id
            val result = repository.claimWorkPoints(work)
            _busyWorkId.value = null
            result.onSuccess { stars ->
                onResult(true, "Звезды начислены (+$stars)")
            }.onFailure { err ->
                onResult(false, err.message ?: "Не удалось начислить звезды. Попробуй позже")
            }
        }
    }

    fun closeTestExecution() {
        val shouldRefreshWorks = isGamificationWorkWebView
        isGamificationWorkWebView = false
        _activeTestExecutionUrl.value = null
        _activeTestExecutionTitle.value = null
        if (shouldRefreshWorks) {
            viewModelScope.launch {
                repository.refreshGamificationWorks()
            }
        }
    }

    private val _isDownloadingFile = MutableStateFlow(false)
    val isDownloadingFile: StateFlow<Boolean> = _isDownloadingFile.asStateFlow()

    private val _downloadStatusMessage = MutableStateFlow<String?>(null)
    val downloadStatusMessage: StateFlow<String?> = _downloadStatusMessage.asStateFlow()

    fun clearDownloadStatus() {
        _downloadStatusMessage.value = null
    }

    fun downloadAttachment(context: android.content.Context, url: String, fileName: String, openAfterDownload: Boolean = false) {
        viewModelScope.launch {
            _isDownloadingFile.value = true
            _currentlyDownloadingUrl.value = url
            val result = ru.mesh.expressive.util.MeshFileDownloader.downloadFile(
                context = context,
                url = url,
                suggestedFileName = fileName,
                sessionManager = repository.sessionManager
            )
            _isDownloadingFile.value = false
            _currentlyDownloadingUrl.value = null
            when (result) {
                is ru.mesh.expressive.util.DownloadResult.Success -> {
                    _downloadedFileNames.value = _downloadedFileNames.value + result.fileName
                    _downloadStatusMessage.value = "Файл сохранен: ${result.fileName}"
                    if (openAfterDownload) {
                        ru.mesh.expressive.util.MeshFileDownloader.openFile(context, result.uri, result.mimeType, result.fileName)
                    } else {
                        android.widget.Toast.makeText(context, "Файл сохранен: ${result.fileName}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                is ru.mesh.expressive.util.DownloadResult.Error -> {
                    _downloadStatusMessage.value = "Ошибка: ${result.message}"
                    android.widget.Toast.makeText(context, "Ошибка: ${result.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private val _isUploadingWorkPhoto = MutableStateFlow(false)
    val isUploadingWorkPhoto: StateFlow<Boolean> = _isUploadingWorkPhoto.asStateFlow()

    private val _uploadedWorkPhotos = MutableStateFlow<Map<Long, List<String>>>(emptyMap())
    val uploadedWorkPhotos: StateFlow<Map<Long, List<String>>> = _uploadedWorkPhotos.asStateFlow()

    private val _workPhotoUploadError = MutableStateFlow<String?>(null)
    val workPhotoUploadError: StateFlow<String?> = _workPhotoUploadError.asStateFlow()

    fun clearWorkPhotoError() {
        _workPhotoUploadError.value = null
    }

    fun uploadLessonWorkPhoto(lessonId: Long, uri: android.net.Uri, context: android.content.Context) {
        viewModelScope.launch {
            _isUploadingWorkPhoto.value = true
            _workPhotoUploadError.value = null
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "image/jpeg"
                val fileName = run {
                    var name = "work_${System.currentTimeMillis()}.jpg"
                    resolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && cursor.moveToFirst()) {
                            name = cursor.getString(idx) ?: name
                        }
                    }
                    name
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Не удалось прочитать файл")

                val res = repository.uploadStudentWorkPhoto(
                    lessonScheduleItemId = lessonId,
                    fileName = fileName,
                    bytes = bytes,
                    mimeType = mimeType
                )
                res.onSuccess { uploadedName ->
                    val current = _uploadedWorkPhotos.value.toMutableMap()
                    val list = (current[lessonId] ?: emptyList()) + uploadedName
                    current[lessonId] = list
                    _uploadedWorkPhotos.value = current
                }.onFailure { err ->
                    _workPhotoUploadError.value = err.localizedMessage ?: "Ошибка загрузки фото"
                }
            } catch (e: Exception) {
                _workPhotoUploadError.value = e.localizedMessage ?: "Ошибка чтения файла"
            } finally {
                _isUploadingWorkPhoto.value = false
            }
        }
    }

    fun loadScheduleForDates(beginDate: String, endDate: String) {
        viewModelScope.launch {
            try {
                repository.loadScheduleForDateRange(beginDate, endDate)
            } catch (_: Exception) {}
        }
    }

    private val _isExamsLoading = MutableStateFlow(false)
    val isExamsLoading: StateFlow<Boolean> = _isExamsLoading.asStateFlow()

    private val _selectedPrepExamDetail = MutableStateFlow<EgeOgeSubjectDetailDTO?>(null)
    val selectedPrepExamDetail: StateFlow<EgeOgeSubjectDetailDTO?> = _selectedPrepExamDetail.asStateFlow()

    private val _isPrepDetailLoading = MutableStateFlow(false)
    val isPrepDetailLoading: StateFlow<Boolean> = _isPrepDetailLoading.asStateFlow()

    private val _selectedTaskMaterials = MutableStateFlow<EgeOgeTaskMaterialsDTO?>(null)
    val selectedTaskMaterials: StateFlow<EgeOgeTaskMaterialsDTO?> = _selectedTaskMaterials.asStateFlow()

    private val _isTaskMaterialsLoading = MutableStateFlow(false)
    val isTaskMaterialsLoading: StateFlow<Boolean> = _isTaskMaterialsLoading.asStateFlow()

    fun refreshExams() {
        viewModelScope.launch {
            refreshExamsSuspend()
        }
    }

    suspend fun refreshExamsSuspend() {
        _isExamsLoading.value = true
        try {
            repository.refreshExams()
        } finally {
            _isExamsLoading.value = false
        }
    }

    fun loadPrepExamTasks(examId: Long) {
        viewModelScope.launch {
            _isPrepDetailLoading.value = true
            _selectedPrepExamDetail.value = null
            try {
                _selectedPrepExamDetail.value = repository.fetchExamTasks(examId)
            } finally {
                _isPrepDetailLoading.value = false
            }
        }
    }

    fun clearPrepExamDetail() {
        _selectedPrepExamDetail.value = null
        _selectedTaskMaterials.value = null
    }

    fun loadPrepTaskMaterials(examId: Long, taskId: Long) {
        viewModelScope.launch {
            _isTaskMaterialsLoading.value = true
            _selectedTaskMaterials.value = null
            try {
                _selectedTaskMaterials.value = repository.fetchTaskMaterials(examId, taskId)
            } finally {
                _isTaskMaterialsLoading.value = false
            }
        }
    }

    fun clearPrepTaskMaterials() {
        _selectedTaskMaterials.value = null
    }

    suspend fun resolveExamMaterialUrl(materialType: String, materialId: Long): String? {
        return repository.resolveExamMaterialUrl(materialType, materialId)
    }

    private val _selectedPortfolioDetail = MutableStateFlow<PortfolioItemDetailDTO?>(null)
    val selectedPortfolioDetail: StateFlow<PortfolioItemDetailDTO?> = _selectedPortfolioDetail.asStateFlow()

    private val _isPortfolioDetailLoading = MutableStateFlow(false)
    val isPortfolioDetailLoading: StateFlow<Boolean> = _isPortfolioDetailLoading.asStateFlow()

    suspend fun refreshPortfolioSuspend() {
        repository.refreshPortfolio()
        repository.refreshExams()
    }

    fun loadPortfolioItemDetail(entityType: String, id: Long) {
        viewModelScope.launch {
            _isPortfolioDetailLoading.value = true
            _selectedPortfolioDetail.value = null
            try {
                _selectedPortfolioDetail.value = repository.fetchPortfolioItemDetail(entityType, id)
            } finally {
                _isPortfolioDetailLoading.value = false
            }
        }
    }

    fun clearPortfolioItemDetail() {
        _selectedPortfolioDetail.value = null
    }

    fun loadCollegeStudentCard(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            repository.fetchCollegeStudentCard(forceRefresh = forceRefresh)
        }
    }

    fun refreshCollegeStudentCardQr() {
        viewModelScope.launch {
            repository.createCollegeStudentCardQr()
        }
    }

    fun loadCollegeAttestation(
        cacheKey: String,
        attestationForms: List<String>,
        academicYearId: Int? = null,
        isCurrentYear: Boolean? = null,
        forceRefresh: Boolean = true
    ) {
        viewModelScope.launch {
            repository.fetchCollegeAttestation(
                cacheKey = cacheKey,
                attestationForms = attestationForms,
                academicYearId = academicYearId,
                isCurrentYear = isCurrentYear,
                forceRefresh = forceRefresh
            )
        }
    }

    fun downloadAttestationPdf(context: android.content.Context) {
        if (_isAttestationPdfDownloading.value) return
        viewModelScope.launch {
            _isAttestationPdfDownloading.value = true
            try {
                when (val result = repository.downloadCollegeAttestationPdf(context)) {
                    is ru.mesh.expressive.util.DownloadResult.Success -> {
                        android.widget.Toast.makeText(context, "Файл скачан: ${result.fileName}", android.widget.Toast.LENGTH_SHORT).show()
                        ru.mesh.expressive.util.MeshFileDownloader.openFile(context, result.uri, result.mimeType, result.fileName)
                    }
                    is ru.mesh.expressive.util.DownloadResult.Error -> {
                        android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                _isAttestationPdfDownloading.value = false
            }
        }
    }

    class Factory(
        private val repository: MeshRepository,
        private val sessionManager: SessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MeshMainViewModel::class.java)) {
                return MeshMainViewModel(repository, sessionManager) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
