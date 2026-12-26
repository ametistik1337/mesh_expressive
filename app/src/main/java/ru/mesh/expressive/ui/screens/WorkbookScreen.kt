package ru.mesh.expressive.ui.screens

import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import ru.mesh.expressive.ui.components.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import ru.mesh.expressive.ui.components.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import ru.mesh.expressive.data.model.StudentWorkAttachmentInfo
import ru.mesh.expressive.data.model.WorkbookActiveLessonItem
import ru.mesh.expressive.data.model.WorkbookFileItem
import ru.mesh.expressive.data.model.WorkbookLatestWorkItem
import ru.mesh.expressive.data.model.WorkbookMarkItem
import ru.mesh.expressive.data.model.WorkbookMarkValueItem
import ru.mesh.expressive.data.model.WorkbookPeriodItem
import ru.mesh.expressive.data.model.WorkbookSubjectItem
import ru.mesh.expressive.data.model.WorkbookSubjectWorkItem
import ru.mesh.expressive.data.model.WorkbookTimeUtils
import ru.mesh.expressive.data.model.WorkbookTimerStatus
import ru.mesh.expressive.data.model.WorkbookUiState
import ru.mesh.expressive.data.model.WorkbookWorkDetail
import ru.mesh.expressive.data.model.WorkbookWorkType
import ru.mesh.expressive.ui.components.ExpressiveEmptyState
import ru.mesh.expressive.ui.components.ExpressiveIconButton
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.components.M3ExpandingIconToolbar
import ru.mesh.expressive.ui.components.M3SplitFilterButton
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.components.M3WavyProgressIndicator
import ru.mesh.expressive.ui.components.formatMarkBadgeText
import ru.mesh.expressive.ui.components.getMarkPlaqueColors
import ru.mesh.expressive.ui.theme.ExpressiveBottomSheetShape
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.ExpressiveHeroShape
import ru.mesh.expressive.ui.theme.ExpressiveSheetCardShape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreGreenLight
import ru.mesh.expressive.ui.theme.ScoreOrangeDark
import ru.mesh.expressive.ui.theme.ScoreOrangeLight
import ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import ru.mesh.expressive.util.DateUtils
import ru.mesh.expressive.util.MeshFileDownloader
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class WorkbookViewMode(val label: String) {
    LATEST("Последние"),
    BY_SUBJECT("По предметам")
}

internal data class WorkbookOpenRequest(
    val lessonScheduleItemId: Long,
    val workType: WorkbookWorkType,
    val subjectName: String,
    val lessonDate: String
)

private data class WorkbookPhotoPreviewTarget(
    val title: String,
    val url: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkbookScreen(viewModel: MeshMainViewModel) {
    val state by viewModel.workbookState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val downloadedFiles by viewModel.downloadedFileNames.collectAsState()
    val downloadingUrl by viewModel.currentlyDownloadingUrl.collectAsState()
    val periodsSchedules by viewModel.periodsSchedules.collectAsState()
    val corePeriods by viewModel.corePeriods.collectAsState()
    val subjectSummaries by viewModel.subjectSummaries.collectAsState()
    val studyPeriodMode by viewModel.studyPeriodMode.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()
    val context = LocalContext.current

    val resolvedPeriods = remember(
        periodsSchedules,
        corePeriods,
        subjectSummaries,
        studyPeriodMode,
        studentProfile.className,
        state.periods
    ) {
        val study = ru.mesh.expressive.util.DateUtils.resolveStudyPeriods(
            periodsSchedules = periodsSchedules,
            subjectSummaries = subjectSummaries,
            periodMode = studyPeriodMode,
            className = studentProfile.className,
            corePeriods = corePeriods
        )
        if (study.isNotEmpty()) {
            study.map {
                WorkbookPeriodItem(
                    id = it.id,
                    name = it.title,
                    startDate = it.startDate,
                    endDate = it.endDate
                )
            }
        } else {
            state.periods
        }
    }

    var viewMode by remember { mutableStateOf(WorkbookViewMode.LATEST) }
    var selectedPeriodId by remember { mutableStateOf<String?>(null) }
    var selectedSubjectId by remember { mutableStateOf<Long?>(null) }
    var pendingDetailRequest by remember { mutableStateOf<WorkbookOpenRequest?>(null) }
    var activeUploadLessonId by remember { mutableStateOf<Long?>(null) }
    var pendingCameraUriStr by remember { mutableStateOf<String?>(null) }
    var replaceTarget by remember { mutableStateOf<Pair<WorkbookActiveLessonItem, StudentWorkAttachmentInfo>?>(null) }
    var editingFileTarget by remember { mutableStateOf<Pair<WorkbookActiveLessonItem, StudentWorkAttachmentInfo>?>(null) }
    var pendingReplaceCameraUriStr by remember { mutableStateOf<String?>(null) }
    var fullscreenPhoto by remember { mutableStateOf<WorkbookPhotoPreviewTarget?>(null) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.activeLessons) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(WorkbookTimeUtils.MAX_IMAGES_AMOUNT)
    ) { uris ->
        val targetLessonId = activeUploadLessonId ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val activeLesson = state.activeLessons.firstOrNull { it.lessonScheduleItemId == targetLessonId }
        val availableSlots = (WorkbookTimeUtils.MAX_IMAGES_AMOUNT - (activeLesson?.files?.size ?: 0)).coerceAtLeast(0)
        if (availableSlots == 0) {
            Toast.makeText(context, "Достигнут лимит в 10 файлов", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        viewModel.uploadWorkbookPhotos(
            lessonId = targetLessonId,
            uris = uris.take(availableSlots),
            context = context,
            variant = activeLesson?.variant
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val targetLessonId = activeUploadLessonId
        val uriStr = pendingCameraUriStr
        pendingCameraUriStr = null
        if (success && targetLessonId != null && !uriStr.isNullOrBlank()) {
            val activeLesson = state.activeLessons.firstOrNull { it.lessonScheduleItemId == targetLessonId }
            viewModel.uploadWorkbookPhoto(targetLessonId, Uri.parse(uriStr), context, activeLesson?.variant)
        }
    }

    val replaceGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = replaceTarget
        replaceTarget = null
        if (uri != null && target != null) {
            val (lesson, file) = target
            val swId = lesson.studentWorkId ?: return@rememberLauncherForActivityResult
            viewModel.replaceWorkbookFile(
                lessonId = lesson.lessonScheduleItemId,
                studentWorkId = swId,
                oldFileUuid = file.id,
                oldOrderNumber = file.ordinal,
                uri = uri,
                context = context
            )
        }
    }

    val replaceCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val target = replaceTarget
        val uriStr = pendingReplaceCameraUriStr
        replaceTarget = null
        pendingReplaceCameraUriStr = null
        if (success && target != null && !uriStr.isNullOrBlank()) {
            val (lesson, file) = target
            val swId = lesson.studentWorkId ?: return@rememberLauncherForActivityResult
            viewModel.replaceWorkbookFile(
                lessonId = lesson.lessonScheduleItemId,
                studentWorkId = swId,
                oldFileUuid = file.id,
                oldOrderNumber = file.ordinal,
                uri = Uri.parse(uriStr),
                context = context
            )
        }
    }

    LaunchedEffect(Unit) {
        if (state.subjects.isEmpty() && state.latestWorks.isEmpty() && !state.isLoading) {
            viewModel.loadWorkbookOverview()
        } else {
            viewModel.refreshActiveWorkbookLessons()
        }
    }

    LaunchedEffect(state.uploadError) {
        val msg = state.uploadError
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearWorkbookUploadError()
        }
    }

    LaunchedEffect(resolvedPeriods) {
        if (resolvedPeriods.isNotEmpty() && (selectedPeriodId == null || resolvedPeriods.none { it.id == selectedPeriodId })) {
            selectedPeriodId = pickCurrentWorkbookPeriod(resolvedPeriods)?.id ?: resolvedPeriods.first().id
        }
    }

    LaunchedEffect(state.subjects) {
        if (selectedSubjectId == null && state.subjects.isNotEmpty()) {
            selectedSubjectId = state.subjects.first().id
        }
    }

    LaunchedEffect(viewMode, selectedSubjectId, selectedPeriodId, resolvedPeriods) {
        if (viewMode == WorkbookViewMode.BY_SUBJECT) {
            val subjectId = selectedSubjectId ?: return@LaunchedEffect
            val period = resolvedPeriods.firstOrNull { it.id == selectedPeriodId } ?: resolvedPeriods.firstOrNull()
            val (startDate, endDate) = resolveWorkbookDateRange(period)
            viewModel.loadWorkbookSubjectWorks(subjectId, startDate, endDate)
        }
    }

    WorkbookScreenContent(
        state = state.copy(periods = resolvedPeriods),
        nowMs = nowMs,
        isRefreshing = isRefreshing,
        viewMode = viewMode,
        selectedPeriodId = selectedPeriodId,
        selectedSubjectId = selectedSubjectId,
        onViewModeChange = { viewMode = it },
        onSelectPeriod = { selectedPeriodId = it },
        onSelectSubject = { selectedSubjectId = it },
        onRefresh = {
            viewModel.loadWorkbookOverview(forceRefresh = true)
            if (viewMode == WorkbookViewMode.BY_SUBJECT && selectedSubjectId != null) {
                val period = resolvedPeriods.firstOrNull { it.id == selectedPeriodId } ?: resolvedPeriods.firstOrNull()
                val (startDate, endDate) = resolveWorkbookDateRange(period)
                viewModel.loadWorkbookSubjectWorks(selectedSubjectId!!, startDate, endDate)
            }
        },
        onAttachGallery = { lesson ->
            activeUploadLessonId = lesson.lessonScheduleItemId
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onAttachCamera = { lesson ->
            activeUploadLessonId = lesson.lessonScheduleItemId
            val tempFile = File(context.cacheDir, "WORK_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            pendingCameraUriStr = uri.toString()
            cameraLauncher.launch(uri)
        },
        onSelectVariant = { lesson, variant ->
            viewModel.updateWorkbookVariant(lesson.lessonScheduleItemId, lesson.studentWorkId, variant)
        },
        onDeleteFile = { lesson, file ->
            val swId = lesson.studentWorkId ?: return@WorkbookScreenContent
            viewModel.deleteWorkbookFile(lesson.lessonScheduleItemId, swId, file.id)
        },
        onEditFile = { lesson, file ->
            editingFileTarget = lesson to file
        },
        onPreviewAttachment = { att ->
            if (att.isImage && att.fileUrl.isNotBlank()) {
                fullscreenPhoto = WorkbookPhotoPreviewTarget(att.fileName, att.fileUrl)
            } else if (att.fileUrl.isNotBlank()) {
                viewModel.openAttachment(context, att.fileUrl, att.fileName)
            }
        },
        onOpenWork = { req ->
            pendingDetailRequest = req
            viewModel.loadWorkbookWorkDetail(req.lessonScheduleItemId, req.workType)
        }
    )

    val activeRequest = pendingDetailRequest
    if (activeRequest != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val matchingActiveLesson = state.activeLessons.firstOrNull {
            it.lessonScheduleItemId == activeRequest.lessonScheduleItemId
        }
        ModalBottomSheet(
            onDismissRequest = {
                pendingDetailRequest = null
                viewModel.clearWorkbookDetail()
            },
            sheetState = sheetState,
            windowInsets = WindowInsets(0, 0, 0, 0),
            shape = ExpressiveBottomSheetShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
        ) {
            WorkbookWorkDetailContent(
                subjectHint = activeRequest.subjectName,
                dateHint = activeRequest.lessonDate,
                workTypeHint = activeRequest.workType,
                isLoading = state.isLoadingDetail,
                isNotFound = state.isWorkNotFound,
                error = state.error,
                detail = state.selectedWorkDetail,
                downloadedFiles = downloadedFiles,
                downloadingUrl = downloadingUrl,
                isFileDownloaded = { fileName ->
                    downloadedFiles.contains(fileName) || MeshFileDownloader.isDownloaded(context, fileName)
                },
                activeLesson = matchingActiveLesson,
                nowMs = nowMs,
                isUploading = matchingActiveLesson != null && state.uploadingLessonId == matchingActiveLesson.lessonScheduleItemId,
                onSelectVariant = { variant ->
                    matchingActiveLesson?.let {
                        viewModel.updateWorkbookVariant(it.lessonScheduleItemId, it.studentWorkId, variant)
                    }
                },
                onAttachGallery = {
                    matchingActiveLesson?.let { lesson ->
                        activeUploadLessonId = lesson.lessonScheduleItemId
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                onAttachCamera = {
                    matchingActiveLesson?.let { lesson ->
                        activeUploadLessonId = lesson.lessonScheduleItemId
                        val tempFile = File(context.cacheDir, "WORK_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                        pendingCameraUriStr = uri.toString()
                        cameraLauncher.launch(uri)
                    }
                },
                onEditFile = { file ->
                    matchingActiveLesson?.let { lesson ->
                        editingFileTarget = lesson to file
                    }
                },
                onDeleteFile = { file ->
                    matchingActiveLesson?.let { lesson ->
                        val swId = lesson.studentWorkId ?: return@let
                        viewModel.deleteWorkbookFile(lesson.lessonScheduleItemId, swId, file.id)
                    }
                },
                onRetry = {
                    viewModel.loadWorkbookWorkDetail(activeRequest.lessonScheduleItemId, activeRequest.workType)
                },
                onPreviewImage = { file ->
                    if (file.fileLink.isNotBlank()) {
                        fullscreenPhoto = WorkbookPhotoPreviewTarget(file.fileName, file.fileLink)
                    }
                },
                onOpenFile = { file ->
                    viewModel.openAttachment(context, file.fileLink, file.fileName)
                },
                onDownloadFile = { file ->
                    viewModel.downloadAttachment(context, file.fileLink, file.fileName, openAfterDownload = false)
                }
            )
        }
    }

    val editTarget = editingFileTarget
    if (editTarget != null) {
        val (editLesson, editFile) = editTarget
        val currentLesson = state.activeLessons.firstOrNull {
            it.lessonScheduleItemId == editLesson.lessonScheduleItemId
        } ?: editLesson
        val removableFiles = currentLesson.files.filter { it.isRemovable }
        val fileIndex = removableFiles.indexOfFirst { it.id == editFile.id }
        val editSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingFileTarget = null },
            sheetState = editSheetState,
            windowInsets = WindowInsets(0, 0, 0, 0),
            shape = ExpressiveBottomSheetShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
        ) {
            WorkbookFileEditSheetContent(
                file = editFile,
                canMoveLeft = fileIndex > 0,
                canMoveRight = fileIndex >= 0 && fileIndex < removableFiles.lastIndex,
                onReplaceGallery = {
                    editingFileTarget = null
                    replaceTarget = currentLesson to editFile
                    replaceGalleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onReplaceCamera = {
                    editingFileTarget = null
                    replaceTarget = currentLesson to editFile
                    val tempFile = File(context.cacheDir, "WORK_REPLACE_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                    pendingReplaceCameraUriStr = uri.toString()
                    replaceCameraLauncher.launch(uri)
                },
                onMoveLeft = {
                    if (fileIndex > 0) {
                        val swId = currentLesson.studentWorkId ?: return@WorkbookFileEditSheetContent
                        val reordered = removableFiles.toMutableList()
                        val item = reordered.removeAt(fileIndex)
                        reordered.add(fileIndex - 1, item)
                        editingFileTarget = null
                        viewModel.reorderWorkbookFiles(
                            currentLesson.lessonScheduleItemId,
                            swId,
                            reordered.map { it.id }
                        )
                    }
                },
                onMoveRight = {
                    if (fileIndex >= 0 && fileIndex < removableFiles.lastIndex) {
                        val swId = currentLesson.studentWorkId ?: return@WorkbookFileEditSheetContent
                        val reordered = removableFiles.toMutableList()
                        val item = reordered.removeAt(fileIndex)
                        reordered.add(fileIndex + 1, item)
                        editingFileTarget = null
                        viewModel.reorderWorkbookFiles(
                            currentLesson.lessonScheduleItemId,
                            swId,
                            reordered.map { it.id }
                        )
                    }
                },
                onDelete = {
                    editingFileTarget = null
                    val swId = currentLesson.studentWorkId ?: return@WorkbookFileEditSheetContent
                    viewModel.deleteWorkbookFile(currentLesson.lessonScheduleItemId, swId, editFile.id)
                }
            )
        }
    }

    val photoTarget = fullscreenPhoto
    if (photoTarget != null) {
        WorkbookPhotoViewerDialog(
            title = photoTarget.title,
            imageUrl = photoTarget.url,
            onDownload = {
                viewModel.downloadAttachment(context, photoTarget.url, photoTarget.title, openAfterDownload = false)
            },
            onDismiss = { fullscreenPhoto = null }
        )
    }
}

@Composable
internal fun WorkbookScreenContent(
    state: WorkbookUiState,
    nowMs: Long,
    isRefreshing: Boolean,
    viewMode: WorkbookViewMode,
    selectedPeriodId: String?,
    selectedSubjectId: Long?,
    onViewModeChange: (WorkbookViewMode) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSelectSubject: (Long) -> Unit,
    onRefresh: () -> Unit,
    onAttachGallery: (WorkbookActiveLessonItem) -> Unit = {},
    onAttachCamera: (WorkbookActiveLessonItem) -> Unit = {},
    onSelectVariant: (WorkbookActiveLessonItem, Int?) -> Unit = { _, _ -> },
    onDeleteFile: (WorkbookActiveLessonItem, StudentWorkAttachmentInfo) -> Unit = { _, _ -> },
    onEditFile: (WorkbookActiveLessonItem, StudentWorkAttachmentInfo) -> Unit = { _, _ -> },
    onPreviewAttachment: (StudentWorkAttachmentInfo) -> Unit = {},
    onOpenWork: (WorkbookOpenRequest) -> Unit
) {
    val selectedSubjectName = remember(state.subjects, selectedSubjectId) {
        state.subjects.firstOrNull { it.id == selectedSubjectId }?.name.orEmpty()
    }

    val visibleActiveLessons = remember(state.activeLessons, nowMs) {
        state.activeLessons.filter { nowMs >= it.beginMs && nowMs < it.deadlineMs }
    }

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing || state.isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .animateContentSize(animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 120.dp)
        ) {
            item(key = "workbook_hero") {
                WorkbookHeroCard(
                    subjectsCount = state.subjects.size,
                    latestCount = state.latestWorks.size,
                    activeCount = visibleActiveLessons.size
                )
            }

            if (state.isUnsupportedRegion) {
                item(key = "workbook_unsupported") {
                    ExpressiveEmptyState(
                        title = "Раздел недоступен",
                        subtitle = "Электронная тетрадь работает в профилях МЭШ, региональных ФГИС и Колледжа МЭШ.",
                        icon = Icons.Rounded.AutoStories
                    )
                }
                return@LazyColumn
            }

            if (visibleActiveLessons.isNotEmpty()) {
                item(key = "workbook_active_header") {
                    WorkbookSectionLabel(
                        title = "СЕЙЧАС МОЖНО ПРИКРЕПИТЬ",
                        count = visibleActiveLessons.size
                    )
                }
                items(
                    items = visibleActiveLessons,
                    key = { "active_${it.lessonScheduleItemId}" }
                ) { activeLesson ->
                    WorkbookActiveLessonCard(
                        lesson = activeLesson,
                        nowMs = nowMs,
                        isUploading = state.uploadingLessonId == activeLesson.lessonScheduleItemId,
                        onAttachGallery = { onAttachGallery(activeLesson) },
                        onAttachCamera = { onAttachCamera(activeLesson) },
                        onSelectVariant = { variant -> onSelectVariant(activeLesson, variant) },
                        onDeleteFile = { file -> onDeleteFile(activeLesson, file) },
                        onEditFile = { file -> onEditFile(activeLesson, file) },
                        onPreviewFile = onPreviewAttachment
                    )
                }
            }

            item(key = "workbook_mode_switcher") {
                M3ExpandingIconToolbar(
                    items = WorkbookViewMode.entries,
                    selectedItem = viewMode,
                    onItemSelected = onViewModeChange,
                    label = { it.label },
                    icon = { mode ->
                        when (mode) {
                            WorkbookViewMode.LATEST -> Icons.Rounded.TaskAlt
                            WorkbookViewMode.BY_SUBJECT -> Icons.Rounded.MenuBook
                        }
                    },
                    expandAllIfFits = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (visibleActiveLessons.isNotEmpty()) 10.dp else 0.dp, bottom = 12.dp)
                )
            }

            if (state.isLoading && state.latestWorks.isEmpty() && state.subjects.isEmpty()) {
                item(key = "workbook_initial_loading") {
                    WorkbookLoadingCard(text = "Загружаем электронную тетрадь...")
                }
                return@LazyColumn
            }

            if (state.error != null && state.latestWorks.isEmpty() && state.subjects.isEmpty()) {
                item(key = "workbook_error") {
                    WorkbookErrorCard(
                        message = state.error,
                        onRetry = onRefresh
                    )
                }
                return@LazyColumn
            }

            when (viewMode) {
                WorkbookViewMode.LATEST -> {
                    if (state.latestWorks.isEmpty()) {
                        item(key = "workbook_latest_empty") {
                            ExpressiveEmptyState(
                                title = "Пока нет работ",
                                subtitle = "Последние проверочные и самостоятельные работы появятся здесь после проверки учителем.",
                                icon = Icons.Rounded.AutoStories
                            )
                        }
                    } else {
                        item(key = "workbook_latest_header") {
                            WorkbookSectionLabel(
                                title = "ПОСЛЕДНИЕ РАБОТЫ",
                                count = state.latestWorks.size
                            )
                        }
                        itemsIndexed(
                            items = state.latestWorks,
                            key = { _, w -> "latest_${w.studentWorkId}_${w.lessonScheduleItemId}" }
                        ) { index, work ->
                            WorkbookLatestWorkRow(
                                work = work,
                                shape = expressiveSheetSegmentShape(index, state.latestWorks.size),
                                onClick = {
                                    onOpenWork(
                                        WorkbookOpenRequest(
                                            lessonScheduleItemId = work.lessonScheduleItemId,
                                            workType = work.workType,
                                            subjectName = work.subjectName,
                                            lessonDate = work.lessonDate
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                WorkbookViewMode.BY_SUBJECT -> {
                    if (state.periods.isNotEmpty()) {
                        item(key = "workbook_periods") {
                            val activePeriod = state.periods.firstOrNull { it.id == selectedPeriodId }
                                ?: state.periods.first()
                            Column(modifier = Modifier.padding(bottom = 12.dp)) {
                                WorkbookSectionLabel(title = "УЧЕБНЫЙ ПЕРИОД")
                                M3SplitFilterButton(
                                    items = state.periods,
                                    selectedItem = activePeriod,
                                    onItemSelected = { onSelectPeriod(it.id) },
                                    label = { it.name },
                                    leadingIcon = Icons.Rounded.CalendarMonth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (state.subjects.isEmpty()) {
                        item(key = "workbook_subjects_empty") {
                            ExpressiveEmptyState(
                                title = "Пока нет электронных тетрадей",
                                subtitle = "Ни по одному предмету ещё не найдено проверочных работ.",
                                icon = Icons.Rounded.MenuBook
                            )
                        }
                    } else {
                        item(key = "workbook_subjects_picker") {
                            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                                WorkbookSectionLabel(
                                    title = "ПРЕДМЕТ",
                                    count = state.subjects.size
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = state.subjects,
                                        key = { "subj_${it.id}" }
                                    ) { subject ->
                                        val isSelected = subject.id == selectedSubjectId
                                        WorkbookSubjectChip(
                                            subject = subject,
                                            selected = isSelected,
                                            onClick = { onSelectSubject(subject.id) }
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isLoadingWorks) {
                            item(key = "workbook_subject_works_loading") {
                                WorkbookLoadingCard(text = "Загружаем работы по предмету...")
                            }
                        } else if (state.error != null && state.subjectWorks.isEmpty()) {
                            item(key = "workbook_subject_works_error") {
                                WorkbookErrorCard(
                                    message = state.error,
                                    onRetry = onRefresh
                                )
                            }
                        } else if (state.subjectWorks.isEmpty()) {
                            item(key = "workbook_subject_works_empty") {
                                ExpressiveEmptyState(
                                    title = "Работ за период нет",
                                    subtitle = "За выбранный учебный период нет электронных тетрадей, выберите другой период или предмет.",
                                    icon = Icons.Rounded.MenuBook
                                )
                            }
                        } else {
                            item(key = "workbook_subject_works_header") {
                                WorkbookSectionLabel(
                                    title = if (selectedSubjectName.isNotBlank()) {
                                        "РАБОТЫ: ${selectedSubjectName.uppercase()}"
                                    } else {
                                        "РАБОТЫ ПО ПРЕДМЕТУ"
                                    },
                                    count = state.subjectWorks.size
                                )
                            }
                            itemsIndexed(
                                items = state.subjectWorks,
                                key = { _, w -> "sub_${w.studentWorkId}_${w.lessonScheduleItemId}" }
                            ) { index, work ->
                                WorkbookSubjectWorkRow(
                                    work = work,
                                    shape = expressiveSheetSegmentShape(index, state.subjectWorks.size),
                                    onClick = {
                                        onOpenWork(
                                            WorkbookOpenRequest(
                                                lessonScheduleItemId = work.lessonScheduleItemId,
                                                workType = work.workType,
                                                subjectName = selectedSubjectName.ifBlank { "Электронная тетрадь" },
                                                lessonDate = work.lessonDate
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbookActiveLessonCard(
    lesson: WorkbookActiveLessonItem,
    nowMs: Long,
    isUploading: Boolean,
    onAttachGallery: () -> Unit,
    onAttachCamera: () -> Unit,
    onSelectVariant: (Int?) -> Unit,
    onDeleteFile: (StudentWorkAttachmentInfo) -> Unit,
    onEditFile: (StudentWorkAttachmentInfo) -> Unit = {},
    onPreviewFile: (StudentWorkAttachmentInfo) -> Unit
) {
    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
    val status = lesson.timerStatus(nowMs)
    val remainingMs = lesson.remainingMs(nowMs)
    val timerText = WorkbookTimeUtils.formatRemainingTimer(remainingMs)
    val canAttach = status != WorkbookTimerStatus.EXPIRED &&
        lesson.files.size < WorkbookTimeUtils.MAX_IMAGES_AMOUNT &&
        !isUploading

    val (statusLabel, badgeBg, badgeFg) = when (status) {
        WorkbookTimerStatus.IN_PROGRESS -> Triple(
            "Идёт урок · $timerText",
            if (isDark) ScoreGreenDark.copy(alpha = 0.2f) else ScoreGreenLight.copy(alpha = 0.14f),
            if (isDark) ScoreGreenDark else ScoreGreenLight
        )
        WorkbookTimerStatus.GRACE_PERIOD -> Triple(
            "После урока · $timerText",
            if (isDark) ScoreOrangeDark.copy(alpha = 0.22f) else ScoreOrangeLight.copy(alpha = 0.14f),
            if (isDark) ScoreOrangeDark else ScoreOrangeLight
        )
        WorkbookTimerStatus.EXPIRED -> Triple(
            "Время вышло",
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = lesson.subjectName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        "${lesson.startTime}–${lesson.endTime}".takeIf { lesson.startTime.isNotBlank() && lesson.endTime.isNotBlank() },
                        lesson.room.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = PillShape,
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            WorkbookLinearProgressBar(
                progress = lesson.remainingProgress(nowMs),
                color = badgeFg,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Загрузить или изменить работу можно во время урока и 5 минут после окончания (${lesson.files.size}/${WorkbookTimeUtils.MAX_IMAGES_AMOUNT})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            WorkbookVariantSelectorSection(
                selectedVariant = lesson.variant,
                enabled = status != WorkbookTimerStatus.EXPIRED && !isUploading,
                onSelectVariant = onSelectVariant
            )

            if (lesson.files.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                WorkbookPhotoPreviewGrid(
                    items = lesson.files.map { f ->
                        val canEdit = f.isRemovable && status != WorkbookTimerStatus.EXPIRED && !isUploading
                        WorkbookPreviewGridItem(
                            id = f.id,
                            title = f.fileName,
                            url = f.fileUrl,
                            extension = f.extension,
                            isImage = f.isImage,
                            badgeText = if (!f.isRemovable) "Учитель" else null,
                            canDelete = canEdit,
                            canEdit = canEdit,
                            onClick = { onPreviewFile(f) },
                            onEdit = { onEditFile(f) },
                            onDelete = { onDeleteFile(f) }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onAttachGallery,
                    enabled = canAttach,
                    shape = PillShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isUploading -> "Загрузка..."
                            lesson.files.isNotEmpty() -> "Добавить ещё фото"
                            else -> "Прикрепить фото"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ExpressiveIconButton(
                    tooltipText = "Сфотографировать",
                    onClick = onAttachCamera,
                    enabled = canAttach,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Сфотографировать",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkbookVariantSelectorSection(
    selectedVariant: Int?,
    enabled: Boolean,
    onSelectVariant: (Int?) -> Unit
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    val variantLabel = if (selectedVariant != null && selectedVariant > 0) {
        "ВАРИАНТ · №$selectedVariant"
    } else {
        "ВАРИАНТ · Не выбран"
    }
    Text(
        text = variantLabel,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item(key = "var_none") {
            WorkbookVariantChip(
                label = "Не выбран",
                selected = selectedVariant == null,
                enabled = enabled,
                onClick = { onSelectVariant(null) }
            )
        }
        items(
            count = WorkbookTimeUtils.VARIANTS_COUNT,
            key = { idx -> "var_${idx + 1}" }
        ) { idx ->
            val num = idx + 1
            WorkbookVariantChip(
                label = "$num",
                selected = selectedVariant == num,
                enabled = enabled,
                onClick = { onSelectVariant(num) }
            )
        }
        if (selectedVariant != null && selectedVariant > WorkbookTimeUtils.VARIANTS_COUNT) {
            item(key = "var_custom_$selectedVariant") {
                WorkbookVariantChip(
                    label = "$selectedVariant",
                    selected = true,
                    enabled = enabled,
                    onClick = { showCustomDialog = true }
                )
            }
        }
        item(key = "var_other") {
            WorkbookVariantChip(
                label = "Другой",
                selected = false,
                enabled = enabled,
                onClick = { showCustomDialog = true }
            )
        }
    }

    if (showCustomDialog) {
        WorkbookCustomVariantDialog(
            initialVariant = selectedVariant,
            onConfirm = { custom ->
                showCustomDialog = false
                onSelectVariant(custom)
            },
            onDismiss = { showCustomDialog = false }
        )
    }
}

@Composable
private fun WorkbookCustomVariantDialog(
    initialVariant: Int?,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialVariant?.toString().orEmpty()) }
    val parsed = text.trim().toIntOrNull()
    val isValid = text.isBlank() || (parsed != null && parsed in 1..WorkbookTimeUtils.MAX_VARIANT_NUMBER)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
        title = {
            Text(
                text = "Номер варианта",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Введите номер варианта от 1 до ${WorkbookTimeUtils.MAX_VARIANT_NUMBER} или оставьте пустым.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        if (input.length <= 2 && input.all { it.isDigit() }) {
                            text = input
                        }
                    },
                    label = { Text("Вариант") },
                    singleLine = true,
                    isError = !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    val value = text.trim().toIntOrNull()?.takeIf { it in 1..WorkbookTimeUtils.MAX_VARIANT_NUMBER }
                    onConfirm(value)
                },
                enabled = isValid
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun WorkbookVariantChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (enabled) onClick() },
        shape = PillShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

private data class WorkbookPreviewGridItem(
    val id: String,
    val title: String,
    val url: String,
    val extension: String,
    val isImage: Boolean,
    val badgeText: String? = null,
    val canDelete: Boolean = false,
    val canEdit: Boolean = false,
    val onClick: () -> Unit,
    val onEdit: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null
)

@Composable
private fun WorkbookPhotoPreviewGrid(
    items: List<WorkbookPreviewGridItem>
) {
    val rows = remember(items) { items.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { item ->
                    WorkbookPreviewTile(
                        item = item,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WorkbookPreviewTile(
    item: WorkbookPreviewGridItem,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val (fallbackIcon, fallbackTint) = workbookFileVisuals(item.extension)

    Surface(
        modifier = modifier
            .height(116.dp)
            .clip(shape)
            .clickable(onClick = item.onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (item.isImage && item.url.isNotBlank()) {
                AsyncImage(
                    model = item.url,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = fallbackTint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.extension.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (!item.badgeText.isNullOrBlank()) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = item.badgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (item.canEdit && item.onEdit != null || item.canDelete && item.onDelete != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.canEdit && item.onEdit != null) {
                        Surface(
                            onClick = item.onEdit,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Изменить",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    if (item.canDelete && item.onDelete != null) {
                        Surface(
                            onClick = item.onDelete,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Удалить",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbookPhotoViewerDialog(
    title: String,
    imageUrl: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 64.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = onDownload,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Скачать",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkbookHeroCard(
    subjectsCount: Int,
    latestCount: Int,
    activeCount: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .cardBackdropBlur(ExpressiveHeroShape),
        shape = ExpressiveHeroShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Электронная тетрадь",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Прикрепление фото на уроке, оценки по критериям и архив работ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (activeCount > 0) {
                    WorkbookHeroPill(
                        icon = Icons.Rounded.AddAPhoto,
                        iconTint = MaterialTheme.colorScheme.primary,
                        text = "Активных уроков: $activeCount"
                    )
                }
                WorkbookHeroPill(
                    icon = Icons.Rounded.MenuBook,
                    iconTint = MaterialTheme.colorScheme.primary,
                    text = "Предметов: $subjectsCount"
                )
                WorkbookHeroPill(
                    icon = Icons.Rounded.Assignment,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    text = "Недавних: $latestCount"
                )
            }
        }
    }
}

@Composable
private fun WorkbookHeroPill(
    icon: ImageVector,
    iconTint: Color,
    text: String
) {
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun WorkbookSectionLabel(
    title: String,
    count: Int? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = "$count",
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WorkbookSubjectChip(
    subject: WorkbookSubjectItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val chipInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val (chipShape, chipPress) = ru.mesh.expressive.ui.components.rememberM3PressMorphShape(chipInteraction, PillShape)
    Surface(
        onClick = onClick,
        interactionSource = chipInteraction,
        modifier = (if (!selected) Modifier.cardBackdropBlur(chipShape) else Modifier)
            .graphicsLayer {
                val s = 1f - 0.03f * chipPress.value.coerceIn(0f, 1.15f)
                scaleX = s
                scaleY = s
            },
        shape = chipShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = subject.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WorkbookLatestWorkRow(
    work: WorkbookLatestWorkItem,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val dateLabel = remember(work.lessonDate) { DateUtils.formatRelativeDate(work.lessonDate) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = work.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$dateLabel · ${work.workType.displayTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (work.marks.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                WorkbookMarkBadgesRow(marks = work.marks.take(2))
            }

            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WorkbookSubjectWorkRow(
    work: WorkbookSubjectWorkItem,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val dateLabel = remember(work.lessonDate) { DateUtils.formatRelativeDate(work.lessonDate) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = work.lessonTopic ?: work.workType.displayTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (work.marks.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                WorkbookMarkBadgesRow(marks = work.marks.take(2))
            }

            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WorkbookMarkBadgesRow(marks: List<WorkbookMarkItem>) {
    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        marks.forEach { mark ->
            val primaryOrigin = mark.values.firstOrNull()?.gradeOrigin
            val numeric = primaryOrigin?.toIntOrNull()
            val text = formatMarkBadgeText(
                rawValue = primaryOrigin,
                numericValue = numeric,
                isPoint = mark.isPoint,
                isExpired = false
            )
            val (bg, fg, border) = getMarkPlaqueColors(
                rawValue = primaryOrigin,
                numericValue = numeric,
                isPoint = mark.isPoint,
                isExpired = false,
                isDark = isDark
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg,
                border = border?.let { BorderStroke(1.dp, it) },
                modifier = Modifier.defaultMinSize(minWidth = 30.dp, minHeight = 30.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkbookLoadingCard(text: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            M3WavyProgressIndicator(progress = 0.65f)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Flat Material 3 Expressive linear progress bar (4dp rounded track, 4dp gap, stop dot)
 */
@Composable
private fun WorkbookLinearProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 400f),
        label = "workbookLinearProgress"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val trackH = 4.dp.toPx()
        val y = (size.height - trackH) / 2f
        val r = CornerRadius(trackH / 2f, trackH / 2f)
        val gap = 4.dp.toPx()
        val activeW = (size.width * animatedProgress).coerceIn(0f, size.width)

        // Active segment
        if (activeW > 0.5f) {
            val drawW = activeW.coerceAtLeast(trackH).coerceAtMost(size.width)
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, y),
                size = Size(drawW, trackH),
                cornerRadius = r
            )
        }

        // Remaining track with M3 gap + stop indicator dot
        val trackStart = if (activeW > 0.5f) (activeW.coerceAtLeast(trackH) + gap) else 0f
        if (trackStart < size.width - trackH) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(trackStart, y),
                size = Size(size.width - trackStart, trackH),
                cornerRadius = r
            )
            drawCircle(
                color = color,
                radius = trackH / 2f,
                center = Offset(size.width - trackH / 2f, size.height / 2f)
            )
        }
    }
}

@Composable
private fun WorkbookErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onRetry,
                shape = PillShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Повторить")
            }
        }
    }
}

@Composable
internal fun WorkbookWorkDetailContent(
    subjectHint: String,
    dateHint: String,
    workTypeHint: WorkbookWorkType,
    isLoading: Boolean,
    isNotFound: Boolean,
    error: String?,
    detail: WorkbookWorkDetail?,
    downloadedFiles: Set<String> = emptySet(),
    downloadingUrl: String? = null,
    isFileDownloaded: (String) -> Boolean = { it in downloadedFiles },
    activeLesson: WorkbookActiveLessonItem? = null,
    nowMs: Long = 0L,
    isUploading: Boolean = false,
    onSelectVariant: (Int?) -> Unit = {},
    onAttachGallery: () -> Unit = {},
    onAttachCamera: () -> Unit = {},
    onEditFile: (StudentWorkAttachmentInfo) -> Unit = {},
    onDeleteFile: (StudentWorkAttachmentInfo) -> Unit = {},
    onRetry: () -> Unit = {},
    onPreviewImage: (WorkbookFileItem) -> Unit = {},
    onOpenFile: (WorkbookFileItem) -> Unit = {},
    onDownloadFile: (WorkbookFileItem) -> Unit = {}
) {
    val displaySubject = detail?.subjectName?.takeIf { it.isNotBlank() } ?: subjectHint
    val displayDate = DateUtils.formatRelativeDate(detail?.lessonDate?.takeIf { it.isNotBlank() } ?: dateHint)
    val displayWorkType = (detail?.workType ?: workTypeHint).displayTitle

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 28.dp)
    ) {
        Text(
            text = displaySubject,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$displayDate · $displayWorkType",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val topic = detail?.lessonTopic
        if (!topic.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ExpressiveSheetCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "ТЕМА УРОКА",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = topic,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when {
            isLoading -> {
                WorkbookLoadingCard(text = "Загружаем материалы работы...")
            }
            isNotFound -> {
                ExpressiveEmptyState(
                    title = "Работа не найдена",
                    subtitle = "Учитель ещё не загрузил материалы по этой работе или она была удалена.",
                    icon = Icons.Rounded.FolderOpen
                )
            }
            error != null && detail == null -> {
                WorkbookErrorCard(message = error, onRetry = onRetry)
            }
            detail != null -> {
                if (detail.marks.isNotEmpty()) {
                    WorkbookDetailMarksSection(marks = detail.marks)
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (detail.isArchived) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ExpressiveSheetCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Файлы в архиве",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Материалы работы архивированы на сервере и временно недоступны.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    if (detail.taskFiles.isNotEmpty()) {
                        WorkbookFilesSection(
                            title = "ЗАДАНИЕ",
                            files = detail.taskFiles,
                            downloadingUrl = downloadingUrl,
                            isFileDownloaded = isFileDownloaded,
                            onPreviewImage = onPreviewImage,
                            onOpenFile = onOpenFile,
                            onDownloadFile = onDownloadFile
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                    if (detail.workFiles.isNotEmpty()) {
                        WorkbookFilesSection(
                            title = "РАБОТА УЧЕНИКА",
                            files = detail.workFiles,
                            downloadingUrl = downloadingUrl,
                            isFileDownloaded = isFileDownloaded,
                            onPreviewImage = onPreviewImage,
                            onOpenFile = onOpenFile,
                            onDownloadFile = onDownloadFile
                        )
                    }
                    if (detail.taskFiles.isEmpty() && detail.workFiles.isEmpty()) {
                        ExpressiveEmptyState(
                            title = "Файлов нет",
                            subtitle = "К этой работе не прикреплены задания или фотографии.",
                            icon = Icons.Rounded.FolderOpen
                        )
                    }
                }
            }
        }

        if (activeLesson != null && activeLesson.timerStatus(nowMs) != WorkbookTimerStatus.EXPIRED) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ExpressiveSheetCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "РЕДАКТИРОВАНИЕ РАБОТЫ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WorkbookVariantSelectorSection(
                        selectedVariant = activeLesson.variant,
                        enabled = !isUploading,
                        onSelectVariant = onSelectVariant
                    )
                    if (activeLesson.files.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        WorkbookPhotoPreviewGrid(
                            items = activeLesson.files.map { f ->
                                WorkbookPreviewGridItem(
                                    id = f.id,
                                    title = f.fileName,
                                    url = f.fileUrl,
                                    extension = f.extension,
                                    isImage = f.isImage,
                                    badgeText = if (!f.isRemovable) "Учитель" else null,
                                    canDelete = f.isRemovable && !isUploading,
                                    canEdit = f.isRemovable && !isUploading,
                                    onClick = {
                                        if (f.fileUrl.isNotBlank()) {
                                            onPreviewImage(
                                                WorkbookFileItem(
                                                    fileUuid = f.id,
                                                    fileName = f.fileName,
                                                    size = f.size,
                                                    extension = f.extension,
                                                    orderNumber = f.ordinal,
                                                    fileLink = f.fileUrl,
                                                    createdAt = "",
                                                    isArchived = false
                                                )
                                            )
                                        }
                                    },
                                    onEdit = { onEditFile(f) },
                                    onDelete = { onDeleteFile(f) }
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val canAttach = activeLesson.files.size < WorkbookTimeUtils.MAX_IMAGES_AMOUNT && !isUploading
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onAttachGallery,
                            enabled = canAttach,
                            shape = PillShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isUploading -> "Загрузка..."
                                    activeLesson.files.isNotEmpty() -> "Добавить ещё фото"
                                    else -> "Прикрепить фото"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ExpressiveIconButton(
                            tooltipText = "Сфотографировать",
                            onClick = onAttachCamera,
                            enabled = canAttach,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Сфотографировать",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbookFileEditSheetContent(
    file: StudentWorkAttachmentInfo,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onReplaceGallery: () -> Unit,
    onReplaceCamera: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Изменить прикреплённый файл",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = file.fileName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))

        WorkbookEditActionRow(
            icon = Icons.Rounded.PhotoLibrary,
            title = "Заменить из галереи",
            subtitle = "Выбрать новое фото вместо текущего",
            onClick = onReplaceGallery
        )
        WorkbookEditActionRow(
            icon = Icons.Rounded.CameraAlt,
            title = "Переснять на камеру",
            subtitle = "Сделать новый снимок вместо текущего",
            onClick = onReplaceCamera
        )
        if (canMoveLeft || canMoveRight) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onMoveLeft,
                    enabled = canMoveLeft,
                    shape = PillShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Раньше")
                }
                FilledTonalButton(
                    onClick = onMoveRight,
                    enabled = canMoveRight,
                    shape = PillShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Позже")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
        WorkbookEditActionRow(
            icon = Icons.Rounded.DeleteOutline,
            title = "Удалить файл",
            subtitle = "Убрать вложение из работы",
            isDestructive = true,
            onClick = onDelete
        )
    }
}

@Composable
private fun WorkbookEditActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val containerColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 1f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
    }
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = ExpressiveSheetCardShape,
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun WorkbookDetailMarksSection(marks: List<WorkbookMarkItem>) {
    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
    WorkbookSectionLabel(title = "ОЦЕНКИ", count = marks.size)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        marks.forEachIndexed { idx, mark ->
            val segShape = expressiveSheetSegmentShape(idx, marks.size)
            val primaryOrigin = mark.values.firstOrNull()?.gradeOrigin
            val numeric = primaryOrigin?.toIntOrNull()
            val badgeText = formatMarkBadgeText(
                rawValue = primaryOrigin,
                numericValue = numeric,
                isPoint = mark.isPoint,
                isExpired = false
            )
            val (bg, fg, border) = getMarkPlaqueColors(
                rawValue = primaryOrigin,
                numericValue = numeric,
                isPoint = mark.isPoint,
                isExpired = false,
                isDark = isDark
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = segShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = border?.let { BorderStroke(1.dp, it) },
                        modifier = Modifier.defaultMinSize(minWidth = 38.dp, minHeight = 38.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = fg
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        val criteria = mark.values.filter { !it.criterionName.isNullOrBlank() }
                        val mainTitle = when {
                            mark.isPoint -> "Точка (обязательная отметка)"
                            criteria.isNotEmpty() -> "Оценка по критериям"
                            else -> "Выставленная оценка"
                        }
                        Text(
                            text = mainTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (criteria.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            criteria.forEach { v ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 1.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = v.criterionName.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = v.gradeOrigin,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (mark.isPoint && !mark.pointDate.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Срок исправления: до ${DateUtils.formatPointDate(mark.pointDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbookFilesSection(
    title: String,
    files: List<WorkbookFileItem>,
    downloadingUrl: String?,
    isFileDownloaded: (String) -> Boolean,
    onPreviewImage: (WorkbookFileItem) -> Unit,
    onOpenFile: (WorkbookFileItem) -> Unit,
    onDownloadFile: (WorkbookFileItem) -> Unit
) {
    val imageFiles = remember(files) { files.filter { it.isImage } }
    val otherFiles = remember(files) { files.filterNot { it.isImage } }

    Column(modifier = Modifier.fillMaxWidth()) {
        WorkbookSectionLabel(title = title, count = files.size)

        if (imageFiles.isNotEmpty()) {
            WorkbookPhotoPreviewGrid(
                items = imageFiles.map { f ->
                    WorkbookPreviewGridItem(
                        id = f.fileUuid,
                        title = f.fileName,
                        url = f.fileLink,
                        extension = f.extension,
                        isImage = true,
                        onClick = { onPreviewImage(f) }
                    )
                }
            )
            if (otherFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (otherFiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                otherFiles.forEachIndexed { idx, file ->
                    val segShape = expressiveSheetSegmentShape(idx, otherFiles.size)
                    val (icon, tintColor) = workbookFileVisuals(file.extension)
                    val downloaded = isFileDownloaded(file.fileName)
                    val isDownloading = downloadingUrl == file.fileLink && file.fileLink.isNotBlank()

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(segShape)
                            .clickable {
                                if (file.fileLink.isNotBlank()) onOpenFile(file)
                            },
                        shape = segShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(tintColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tintColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${file.extension.uppercase()} · ${formatWorkbookFileSize(file.size)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (downloaded) {
                                FilledTonalButton(
                                    onClick = { onOpenFile(file) },
                                    shape = PillShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Открыть", style = MaterialTheme.typography.labelSmall)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onDownloadFile(file) },
                                    shape = PillShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Скачать", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun workbookFileVisuals(extension: String): Pair<ImageVector, Color> {
    return when (extension.lowercase()) {
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE53935)
        "odt", "doc", "docx" -> Icons.Rounded.Description to Color(0xFF1E88E5)
        "xls", "xlsx", "csv" -> Icons.Rounded.TableChart to Color(0xFF43A047)
        "ppt", "pptx" -> Icons.Rounded.Slideshow to Color(0xFFFB8C00)
        "zip", "rar", "7z", "tar", "gz" -> Icons.Rounded.FolderZip to Color(0xFF8E24AA)
        "png", "jpg", "jpeg", "webp", "gif", "heic", "heif" -> Icons.Rounded.Image to Color(0xFF00ACC1)
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile to Color(0xFF5C6BC0)
    }
}

private fun formatWorkbookFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f КБ", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f МБ", mb)
}

private fun pickCurrentWorkbookPeriod(periods: List<WorkbookPeriodItem>): WorkbookPeriodItem? {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    return periods.firstOrNull { p ->
        p.startDate.isNotBlank() && p.endDate.isNotBlank() && today >= p.startDate && today <= p.endDate
    } ?: periods.lastOrNull { it.startDate.isNotBlank() && today >= it.startDate }
}

private fun resolveWorkbookDateRange(period: WorkbookPeriodItem?): Pair<String, String> {
    if (period != null && period.startDate.isNotBlank() && period.endDate.isNotBlank()) {
        return period.startDate to period.endDate
    }
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val startYear = if (month >= Calendar.SEPTEMBER) year else year - 1
    return "$startYear-09-01" to "${startYear + 1}-06-30"
}

private const val PREVIEW_NOW_MS = 1_796_152_000_000L

private fun previewWorkbookSampleState(): WorkbookUiState {
    val subjects = listOf(
        WorkbookSubjectItem(1L, "Алгебра"),
        WorkbookSubjectItem(2L, "Физика"),
        WorkbookSubjectItem(3L, "Русский язык"),
        WorkbookSubjectItem(4L, "История")
    )
    val periods = listOf(
        WorkbookPeriodItem("PERIOD_1", "I четверть", "2026-09-01", "2026-10-25"),
        WorkbookPeriodItem("PERIOD_2", "II четверть", "2026-11-05", "2026-12-28"),
        WorkbookPeriodItem("PERIOD_3", "III четверть", "2027-01-11", "2027-03-21")
    )
    val activeLessons = listOf(
        WorkbookActiveLessonItem(
            lessonScheduleItemId = 9001L,
            subjectName = "Алгебра",
            date = "2026-12-01",
            startTime = "10:15",
            endTime = "11:00",
            beginMs = PREVIEW_NOW_MS - 1_500_000L,
            endMs = PREVIEW_NOW_MS + 900_000L,
            deadlineMs = PREVIEW_NOW_MS + 1_200_000L,
            room = "Каб. 304",
            studentWorkId = 55L,
            variant = 2,
            files = listOf(
                StudentWorkAttachmentInfo(
                    id = "f1",
                    fileName = "Лист_1.jpg",
                    fileUrl = "",
                    extension = "jpg",
                    ordinal = 1,
                    size = 450_000L,
                    uploadedBy = "student"
                ),
                StudentWorkAttachmentInfo(
                    id = "f2",
                    fileName = "Задание.jpg",
                    fileUrl = "",
                    extension = "jpg",
                    ordinal = 2,
                    size = 320_000L,
                    uploadedBy = "teacher"
                )
            )
        ),
        WorkbookActiveLessonItem(
            lessonScheduleItemId = 9000L,
            subjectName = "Физика",
            date = "2026-12-01",
            startTime = "09:20",
            endTime = "10:05",
            beginMs = PREVIEW_NOW_MS - 3_000_000L,
            endMs = PREVIEW_NOW_MS - 60_000L,
            deadlineMs = PREVIEW_NOW_MS + 240_000L,
            room = "Каб. 211",
            studentWorkId = null,
            variant = null,
            files = emptyList()
        )
    )
    val latestWorks = listOf(
        WorkbookLatestWorkItem(
            studentWorkId = 101L,
            lessonScheduleItemId = 2001L,
            lessonDate = "2026-12-01",
            subjectId = 1L,
            subjectName = "Алгебра",
            workType = WorkbookWorkType.INDEPENDENT_WORK,
            marks = listOf(
                WorkbookMarkItem(1L, "five_point", false, null, listOf(WorkbookMarkValueItem("5")))
            )
        ),
        WorkbookLatestWorkItem(
            studentWorkId = 102L,
            lessonScheduleItemId = 2002L,
            lessonDate = "2026-11-29",
            subjectId = 2L,
            subjectName = "Физика",
            workType = WorkbookWorkType.CONTROL_WORK,
            marks = listOf(
                WorkbookMarkItem(2L, "five_point", false, null, listOf(WorkbookMarkValueItem("4")))
            )
        )
    )
    val subjectWorks = listOf(
        WorkbookSubjectWorkItem(
            studentWorkId = 101L,
            lessonScheduleItemId = 2001L,
            lessonDate = "2026-12-01",
            lessonTopic = "Квадратные неравенства и метод интервалов",
            workType = WorkbookWorkType.INDEPENDENT_WORK,
            marks = listOf(
                WorkbookMarkItem(1L, "five_point", false, null, listOf(WorkbookMarkValueItem("5")))
            )
        ),
        WorkbookSubjectWorkItem(
            studentWorkId = 104L,
            lessonScheduleItemId = 2004L,
            lessonDate = "2026-11-18",
            lessonTopic = "График квадратичной функции",
            workType = WorkbookWorkType.INDEPENDENT_WORK,
            marks = listOf(
                WorkbookMarkItem(4L, "five_point", false, null, listOf(WorkbookMarkValueItem("4")))
            )
        )
    )
    return WorkbookUiState(
        activeLessons = activeLessons,
        periods = periods,
        subjects = subjects,
        latestWorks = latestWorks,
        subjectWorks = subjectWorks
    )
}

private fun previewWorkbookSampleDetail(): WorkbookWorkDetail {
    return WorkbookWorkDetail(
        studentWorkId = 101L,
        lessonScheduleItemId = 2001L,
        lessonDate = "2026-12-01",
        lessonTopic = "Квадратные неравенства и метод интервалов",
        subjectName = "Алгебра",
        workType = WorkbookWorkType.INDEPENDENT_WORK,
        isArchived = false,
        marks = listOf(
            WorkbookMarkItem(
                id = 1L,
                gradeSystemType = "five_point",
                isPoint = false,
                values = listOf(
                    WorkbookMarkValueItem("5", "Точность вычислений"),
                    WorkbookMarkValueItem("5", "Оформление решения")
                )
            )
        ),
        taskFiles = listOf(
            WorkbookFileItem(
                fileUuid = "t1",
                fileName = "Вариант_2_задания.pdf",
                size = 482_300L,
                extension = "pdf",
                orderNumber = 1,
                fileLink = "https://school.mos.ru/file/1",
                createdAt = "2026-12-01T09:00:00.000",
                isArchived = false
            )
        ),
        workFiles = listOf(
            WorkbookFileItem(
                fileUuid = "w1",
                fileName = "Фото_тетради_стр_1.jpg",
                size = 1_450_000L,
                extension = "jpg",
                orderNumber = 1,
                fileLink = "",
                createdAt = "2026-12-01T09:35:00.000",
                isArchived = false
            ),
            WorkbookFileItem(
                fileUuid = "w2",
                fileName = "Фото_тетради_стр_2.jpg",
                size = 1_120_000L,
                extension = "jpg",
                orderNumber = 2,
                fileLink = "",
                createdAt = "2026-12-01T09:36:00.000",
                isArchived = false
            )
        )
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF121318, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun WorkbookScreenDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            WorkbookScreenContent(
                state = previewWorkbookSampleState(),
                nowMs = PREVIEW_NOW_MS,
                isRefreshing = false,
                viewMode = WorkbookViewMode.LATEST,
                selectedPeriodId = "PERIOD_2",
                selectedSubjectId = 1L,
                onViewModeChange = {},
                onSelectPeriod = {},
                onSelectSubject = {},
                onRefresh = {},
                onOpenWork = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
fun WorkbookScreenLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            WorkbookScreenContent(
                state = previewWorkbookSampleState(),
                nowMs = PREVIEW_NOW_MS,
                isRefreshing = false,
                viewMode = WorkbookViewMode.BY_SUBJECT,
                selectedPeriodId = "PERIOD_2",
                selectedSubjectId = 1L,
                onViewModeChange = {},
                onSelectPeriod = {},
                onSelectSubject = {},
                onRefresh = {},
                onOpenWork = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121318, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun WorkbookDetailDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            WorkbookWorkDetailContent(
                subjectHint = "Алгебра",
                dateHint = "2026-12-01",
                workTypeHint = WorkbookWorkType.INDEPENDENT_WORK,
                isLoading = false,
                isNotFound = false,
                error = null,
                detail = previewWorkbookSampleDetail(),
                downloadedFiles = setOf("Вариант_2_задания.pdf")
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
fun WorkbookDetailLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            WorkbookWorkDetailContent(
                subjectHint = "Алгебра",
                dateHint = "2026-12-01",
                workTypeHint = WorkbookWorkType.INDEPENDENT_WORK,
                isLoading = false,
                isNotFound = false,
                error = null,
                detail = previewWorkbookSampleDetail(),
                downloadedFiles = setOf("Вариант_2_задания.pdf")
            )
        }
    }
}
