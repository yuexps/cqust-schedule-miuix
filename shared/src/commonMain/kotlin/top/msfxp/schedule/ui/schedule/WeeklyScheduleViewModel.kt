package top.msfxp.schedule.ui.schedule

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import top.msfxp.schedule.data.api.AppRelease
import top.msfxp.schedule.data.api.CqustSyncManager
import top.msfxp.schedule.data.api.LocalCrypto
import top.msfxp.schedule.data.api.UpdateCheckService
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseAdjustmentWithMeta
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.model.DefaultTimeSlots
import top.msfxp.schedule.data.model.ExamGridBlock
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.ScheduleGridCell
import top.msfxp.schedule.data.model.Semester
import top.msfxp.schedule.data.model.ScheduleGridDensity
import top.msfxp.schedule.data.model.SemesterDateHelper
import top.msfxp.schedule.data.model.TimeSlot
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.parseCoursePaletteJson
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.domain.EffectiveScheduleResolver
import top.msfxp.schedule.domain.SemesterScheduleSnapshot
import top.msfxp.schedule.platform.PlatformConfig
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.platform.PlatformReleaseInstaller
import top.msfxp.schedule.platform.PlatformStringProvider
import top.msfxp.schedule.util.ioDispatcher
import top.msfxp.schedule.util.todayLocalDate

// 周课表主界面状态
@Immutable
data class WeeklyScheduleUiState(
    val isReady: Boolean = false,
    val isLoggedIn: Boolean = false,
    val semesterStartDate: LocalDate? = SemesterDateHelper.calculateDefaultStartDate(),
    val totalWeeks: Int = 20,
    val currentWeekNumber: Int = SemesterDateHelper.calculateWeekNumber(),
    val currentSemesterId: String = "",
    val isSemesterSet: Boolean = false,
    val isVacation: Boolean = false,
    val timeSlots: List<TimeSlot> = DefaultTimeSlots,
    val weekCellsMap: Map<Int, List<ScheduleGridCell>> = emptyMap(),
    val weekExamBlocksMap: Map<Int, List<ExamGridBlock>> = emptyMap(),
    val weekUnarrangedMap: Map<Int, List<CourseEventWithMeta>> = emptyMap(),
    val weekCourseCountMap: Map<Int, Int> = emptyMap(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
    val hasCustomWallpaper: Boolean = false,
    val scheduleGridDensity: ScheduleGridDensity = ScheduleGridDensity.STANDARD,
    val showGridLines: Boolean = true,
    val wallpaperMaskDim: Float = 0.15f,
    val courseCardAlpha: Float = 0.95f,
    val courseColors: List<CourseColor> = DefaultCourseColors,
    val courseColorIndexMap: Map<String, Int> = emptyMap()
)

// 周课表业务视图模型
class WeeklyScheduleViewModel(
    private val strings: PlatformStringProvider,
    private val releaseInstaller: PlatformReleaseInstaller,
    private val scheduleRepository: ScheduleRepository,
    private val settingsRepository: SettingsRepository,
    private val examRepository: ExamRepository,
    private val cqustSyncManager: CqustSyncManager
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _syncMessage = MutableStateFlow<String?>(null)

    private val _updateRelease = MutableStateFlow<AppRelease?>(null)
    val updateRelease: StateFlow<AppRelease?> = _updateRelease.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isForceUpdate = MutableStateFlow(false)
    val isForceUpdate: StateFlow<Boolean> = _isForceUpdate.asStateFlow()

    init {
        // 启动时确保默认课表存在、补全学期开学日期并后台静默同步课表
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.getOrCreateDefaultTableId()
            val currentSemester = scheduleRepository.getCurrentSemesterOnce()
            if (currentSemester != null && currentSemester.startDate.isBlank()) {
                scheduleRepository.updateSemesterStartDate(currentSemester.id, currentSemester.effectiveStartDate.toString())
            }
            cqustSyncManager.silentSyncIfNeeded(cooldownHours = 12L)
        }

        // 与教务同步解耦并行执行静默更新检查；缓存命中强更时立即阻断并跳过冷却复核
        viewModelScope.launch(ioDispatcher) {
            val cachedRelease = UpdateCheckService.decodeReleaseCache(
                settingsRepository.getAppSettingsOnce().latestReleaseJson
            )
            val cachedForce = cachedRelease != null &&
                UpdateCheckService.isForceUpdateRequired(cachedRelease, PlatformConfig.appVersionName)
            if (cachedForce) {
                _updateRelease.value = cachedRelease
                _isForceUpdate.value = true
                _showUpdateDialog.value = true

                val fresh = UpdateCheckService.fetchLatestRelease().getOrNull() ?: return@launch
                settingsRepository.updateLastUpdateCheckTime(top.msfxp.schedule.util.currentEpochMillis())
                if (UpdateCheckService.isNewerVersion(fresh.tagName, PlatformConfig.appVersionName)) {
                    val cachedUrl = if (PlatformConfig.capabilities.supportsInAppApkUpdate) {
                        UpdateCheckService.resolveApkDownloadUrl(fresh)
                    } else {
                        fresh.htmlUrl
                    }
                    settingsRepository.saveLatestReleaseInfo(
                        tag = fresh.tagName,
                        downloadUrl = cachedUrl,
                        body = fresh.body.orEmpty(),
                        releaseJson = UpdateCheckService.encodeReleaseCache(fresh)
                    )
                    _updateRelease.value = fresh
                    _isForceUpdate.value = UpdateCheckService.isForceUpdateRequired(fresh, PlatformConfig.appVersionName)
                    _showUpdateDialog.value = true
                } else {
                    settingsRepository.clearLatestReleaseInfo()
                    _isForceUpdate.value = false
                    _showUpdateDialog.value = false
                }
                return@launch
            }

            val newRelease = UpdateCheckService.silentCheckUpdateIfNeeded(
                settingsRepository = settingsRepository,
                localVersionName = PlatformConfig.appVersionName,
                cooldownHours = 24L
            )
            if (newRelease != null) {
                _updateRelease.value = newRelease
                _isForceUpdate.value = UpdateCheckService.isForceUpdateRequired(newRelease, PlatformConfig.appVersionName)
                _showUpdateDialog.value = true
            }
        }
    }

    private val syncStateFlow = combine(_isSyncing, _syncMessage) { syncing, msg ->
        Pair(syncing, msg)
    }

    // 随当前学期动态切换的调课 Flow
    private val adjustmentsFlow = scheduleRepository.currentAdjustmentsFlow

    // 后台线程聚合全学期课表快照
    private data class ResolvedScheduleBundle(
        val semester: Semester?,
        val totalWeeks: Int,
        val parsedStart: LocalDate,
        val currentWeek: Int,
        val isVacation: Boolean,
        val snapshot: SemesterScheduleSnapshot
    )

    private val resolvedScheduleFlow: Flow<ResolvedScheduleBundle> = combine(
        scheduleRepository.currentSemesterFlow,
        scheduleRepository.allCoursesFlow,
        adjustmentsFlow,
        examRepository.currentSemesterExamsFlow
    ) { currentSemester, allCourses, adjustments, exams ->
        val today = todayLocalDate()
        val totalWeeks = currentSemester?.totalWeeks ?: 20
        val parsedStart = currentSemester.effectiveStartDate
        val rawWeek = SemesterDateHelper.calculateRawWeekNumber(
            startDate = parsedStart,
            targetDate = today,
            totalWeeks = totalWeeks
        )
        val vacation = rawWeek == null

        val snapshot = EffectiveScheduleResolver.buildSemesterScheduleSnapshot(
            allCourses = allCourses,
            adjustments = adjustments,
            exams = exams,
            semesterStart = parsedStart,
            totalWeeks = totalWeeks
        )
        // 已结课的历史学期或未开学的假期默认落到首个有课周，避免被钳制到空荡的第 20 周
        val currWeek = rawWeek ?: snapshot.weekCourseCountMap.entries
            .filter { (_, count) -> count > 0 }
            .minByOrNull { (week, _) -> week }
            ?.key
            ?.coerceIn(1, totalWeeks)
            ?: 1

        ResolvedScheduleBundle(
            semester = currentSemester,
            totalWeeks = totalWeeks,
            parsedStart = parsedStart,
            currentWeek = currWeek,
            isVacation = vacation,
            snapshot = snapshot
        )
    }.flowOn(Dispatchers.Default)

    // 仅订阅课表渲染所需的偏好子集，避免无关设置变更触发调色板反序列化与 UI 重组
    private data class ScheduleSettingsSlice(
        val isLoggedIn: Boolean,
        val hasCustomWallpaper: Boolean,
        val scheduleGridDensity: ScheduleGridDensity,
        val showGridLines: Boolean,
        val wallpaperMaskDim: Float,
        val courseCardAlpha: Float,
        val customCourseColorsJson: String
    )

    private val scheduleSettingsFlow = settingsRepository.appSettingsFlow
        .map { settings ->
            ScheduleSettingsSlice(
                isLoggedIn = settings.isLoggedIn && settings.studentId.isNotBlank(),
                hasCustomWallpaper = settings.hasCustomWallpaper,
                scheduleGridDensity = settings.scheduleGridDensity,
                showGridLines = settings.showGridLines,
                wallpaperMaskDim = settings.wallpaperMaskDim,
                courseCardAlpha = settings.courseCardAlpha,
                customCourseColorsJson = settings.customCourseColorsJson
            )
        }
        .distinctUntilChanged()

    val uiState: StateFlow<WeeklyScheduleUiState> = combine(
        resolvedScheduleFlow,
        scheduleSettingsFlow,
        syncStateFlow
    ) { bundle, settings, (syncing, syncMsg) ->
        val palette = parseCoursePaletteJson(settings.customCourseColorsJson)

        WeeklyScheduleUiState(
            isReady = true,
            isLoggedIn = settings.isLoggedIn,
            semesterStartDate = bundle.parsedStart,
            totalWeeks = bundle.totalWeeks,
            currentWeekNumber = bundle.currentWeek,
            isSemesterSet = true,
            isVacation = bundle.isVacation,
            timeSlots = DefaultTimeSlots,
            currentSemesterId = bundle.semester?.id.orEmpty(),
            weekCellsMap = bundle.snapshot.weekCellsMap,
            weekExamBlocksMap = bundle.snapshot.weekExamBlocksMap,
            weekUnarrangedMap = bundle.snapshot.weekUnarrangedMap,
            weekCourseCountMap = bundle.snapshot.weekCourseCountMap,
            isSyncing = syncing,
            syncMessage = syncMsg,
            hasCustomWallpaper = settings.hasCustomWallpaper,
            scheduleGridDensity = settings.scheduleGridDensity,
            showGridLines = settings.showGridLines,
            wallpaperMaskDim = settings.wallpaperMaskDim,
            courseCardAlpha = settings.courseCardAlpha,
            courseColors = palette,
            courseColorIndexMap = bundle.snapshot.courseColorIndexMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = run {
            val initialSettings = settingsRepository.currentSettings
            WeeklyScheduleUiState(
                hasCustomWallpaper = initialSettings.hasCustomWallpaper,
                scheduleGridDensity = initialSettings.scheduleGridDensity,
                showGridLines = initialSettings.showGridLines,
                wallpaperMaskDim = initialSettings.wallpaperMaskDim,
                courseCardAlpha = initialSettings.courseCardAlpha,
                courseColors = parseCoursePaletteJson(initialSettings.customCourseColorsJson)
            )
        }
    )

    val wallpaperBitmapFlow: StateFlow<androidx.compose.ui.graphics.ImageBitmap?> = settingsRepository.wallpaperBitmapFlow

    // 同步课表或触发登录回调
    fun onImportOrSyncClicked(onNeedLogin: () -> Unit) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettingsOnce()
            if (!settings.isLoggedIn || settings.studentId.isBlank() || settings.passwordEncrypted.isBlank()) {
                onNeedLogin()
                return@launch
            }

            if (_isSyncing.value) return@launch
            _isSyncing.value = true
            try {
                val rawPassword = LocalCrypto.decrypt(settings.passwordEncrypted)
                val currentSemester = scheduleRepository.getCurrentSemesterOnce()
                val result = cqustSyncManager.syncCourses(
                    studentId = settings.studentId,
                    passwordRaw = rawPassword,
                    targetSemesterId = currentSemester?.id
                )
                if (result.isSuccess) {
                    val summary = result.getOrNull()
                    _syncMessage.value = strings.syncSuccess(
                        summary?.regularCount ?: 0,
                        summary?.practicalCount ?: 0
                    )
                } else {
                    _syncMessage.value = result.exceptionOrNull()?.message ?: strings.syncFailedDefault()
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // 清除同步提示信息
    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    // 更新当前学期开学日期
    fun setSemesterStartDate(date: LocalDate) {
        viewModelScope.launch {
            val current = scheduleRepository.getCurrentSemesterOnce()
            if (current != null) {
                scheduleRepository.updateSemesterStartDate(current.id, date.toString())
            }
        }
    }

    // 更新课程配色槽位
    fun updateCourseColor(courseId: String, newColorIndex: Int) {
        viewModelScope.launch(ioDispatcher) {
            val tableId = scheduleRepository.getOrCreateDefaultTableId()
            scheduleRepository.updateCourseColor(tableId, courseId, newColorIndex)
        }
    }

    // 随当前学期自动切换的全部调课记录流
    val adjustmentsListFlow: StateFlow<List<CourseAdjustmentWithMeta>> =
        scheduleRepository.currentAdjustmentsWithMetaFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 一键清除当前学期全部调课记录
    fun clearAllAdjustments() {
        viewModelScope.launch(ioDispatcher) {
            val tableId = scheduleRepository.getOrCreateDefaultTableId()
            val semId = scheduleRepository.getCurrentSemesterOnce()?.id.orEmpty()
            if (semId.isNotBlank()) {
                scheduleRepository.clearAdjustmentsBySemester(tableId, semId)
            }
        }
    }

    // 移动课程到空目标坐标
    fun moveCourse(adjustment: CourseAdjustment) {
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.moveCourse(adjustment)
        }
    }

    // 调换两门课程时段与教室
    fun swapCourses(adjA: CourseAdjustment, adjB: CourseAdjustment) {
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.swapCourses(adjA, adjB)
        }
    }

    // 标记本周课程停课
    fun markCourseDeleted(adjustment: CourseAdjustment) {
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.markCourseDeleted(adjustment)
        }
    }

    // 保存调课通用入口
    fun saveAdjustment(adjustment: CourseAdjustment) {
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.saveAdjustment(adjustment)
        }
    }

    // 删除调课记录并恢复原课
    fun deleteAdjustment(id: Long) {
        viewModelScope.launch(ioDispatcher) {
            scheduleRepository.deleteAdjustment(id)
        }
    }

    // 恢复原课冲突类型
    sealed interface RestoreConflict {
        data class Course(val name: String) : RestoreConflict
        data class Exam(val name: String) : RestoreConflict
    }

    // 精准查找事件关联调课记录，优先按 adjustmentId 命中
    suspend fun getAdjustmentForEvent(event: CourseEventWithMeta, week: Int): CourseAdjustment? {
        event.adjustmentId?.let { adjId ->
            scheduleRepository.getAdjustmentById(adjId)?.let { return it }
        }
        val tableId = event.tableId.ifBlank { scheduleRepository.getOrCreateDefaultTableId() }
        val semId = uiState.value.currentSemesterId.ifBlank {
            scheduleRepository.getCurrentSemesterOnce()?.id.orEmpty()
        }
        if (semId.isBlank()) return null
        return scheduleRepository.findAdjustmentForSlot(
            tableId = tableId,
            semesterId = semId,
            courseId = event.courseId,
            eventType = event.courseType,
            week = week,
            day = event.day,
            startSection = event.startSection
        )
    }

    // 检索目标时段内除源课程自身外的全部逻辑冲突课程
    fun getCoursesAtSlot(
        week: Int,
        day: Int,
        startSection: Int,
        endSection: Int,
        sourceEvent: CourseEventWithMeta,
        sourceWeek: Int
    ): List<CourseEventWithMeta> {
        val cells = uiState.value.weekCellsMap[week] ?: return emptyList()
        return EffectiveScheduleResolver.findConflictingCoursesAtSlot(
            weekCells = cells,
            targetWeek = week,
            targetDay = day,
            targetStart = startSection,
            targetEnd = endSection,
            sourceEvent = sourceEvent,
            sourceWeek = sourceWeek
        )
    }

    // 统计指定时段经实践占位归一化后的逻辑课程数量
    fun getLogicalCourseCountAtSlot(
        week: Int,
        day: Int,
        startSection: Int,
        endSection: Int
    ): Int {
        val cells = uiState.value.weekCellsMap[week] ?: return 0
        return EffectiveScheduleResolver.countLogicalCoursesAtSlot(cells, day, startSection, endSection)
    }

    // 检查单条恢复默认排课时原时段是否已被其他课程或考试占用
    fun checkRestoreConflict(adjustment: CourseAdjustment): RestoreConflict? {
        val exam = getExamAtSlot(
            week = adjustment.originalWeek,
            day = adjustment.originalDay,
            startSection = adjustment.originalStartSection,
            endSection = adjustment.originalEndSection
        )
        if (exam != null) return RestoreConflict.Exam(exam.courseName)

        val cells = uiState.value.weekCellsMap[adjustment.originalWeek].orEmpty()
        val overlapping = cells
            .filter { it.day == adjustment.originalDay }
            .flatMap { it.courses }
            .filter {
                maxOf(adjustment.originalStartSection, it.startSection) <=
                    minOf(adjustment.originalEndSection, it.endSection)
            }
        val normalized = EffectiveScheduleResolver.collapseCoLocatedTheoryPlaceholders(overlapping)
        val conflictCourse = normalized.firstOrNull { ev ->
            ev.adjustmentId != adjustment.id &&
                !(ev.courseId == adjustment.courseId &&
                    ev.courseType == adjustment.eventType &&
                    ev.day == adjustment.originalDay &&
                    ev.startSection == adjustment.originalStartSection)
        }
        return conflictCourse?.let { RestoreConflict.Course(it.inlineTitle) }
    }

    // 检索指定周次与节次上的考试安排
    fun getExamAtSlot(
        week: Int,
        day: Int,
        startSection: Int,
        endSection: Int
    ): ExamRecord? {
        val blocks = uiState.value.weekExamBlocksMap[week] ?: return null
        return blocks.firstOrNull { block ->
            block.day == day &&
                maxOf(startSection, block.startSection) <= minOf(endSection, block.endSection)
        }?.exam
    }

    // 关闭更新弹窗，强更模式下禁止关闭
    fun dismissUpdateDialog() {
        if (_isForceUpdate.value) return
        _showUpdateDialog.value = false
    }

    // 执行安装包下载操作，强更态下走系统 Toast 避免被遮罩挡住
    fun executeDownload(
        onNotify: (String) -> Unit
    ) {
        val release = _updateRelease.value ?: return
        if (!_isForceUpdate.value) {
            dismissUpdateDialog()
        }
        releaseInstaller.processReleaseDownload(release) { message ->
            if (_isForceUpdate.value) {
                PlatformExternalActions.showToast(message)
            } else {
                onNotify(message)
            }
        }
    }
}
