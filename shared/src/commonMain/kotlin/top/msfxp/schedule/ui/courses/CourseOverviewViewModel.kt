package top.msfxp.schedule.ui.courses

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import top.msfxp.schedule.data.api.CaptchaRequiredException
import top.msfxp.schedule.data.api.CqustSyncManager
import top.msfxp.schedule.data.api.LocalCrypto
import top.msfxp.schedule.data.model.CompressedCourseSlot
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.SemesterGpaSummary
import top.msfxp.schedule.data.model.calculateSemesterGpa
import top.msfxp.schedule.data.model.parseCoursePaletteJson
import top.msfxp.schedule.data.model.sectionTimeKey
import top.msfxp.schedule.data.model.toCompressedSlots
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.GradeRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.platform.PlatformStringProvider

// 课程概览分组项数据模型
@Immutable
data class CourseGroupItem(
    val courseId: String,
    val courseCode: String,
    val name: String,
    val credit: String,
    val category: String,
    val theoryTeacher: String = "",
    val practicalTeacher: String = "",
    val colorIndex: Int,
    val theorySlots: List<CompressedCourseSlot> = emptyList(),
    val practicalSlots: List<CompressedCourseSlot> = emptyList(),
    val isPracticalOnly: Boolean = false,
    val projectCount: Int = 0,
    val exams: List<ExamRecord> = emptyList(),
    val grade: CourseGradeRecord? = null
) {
    val hasTheory: Boolean get() = theorySlots.isNotEmpty()
    val hasPractical: Boolean get() = practicalSlots.isNotEmpty()
    val hasExam: Boolean get() = exams.isNotEmpty()
    val hasGrade: Boolean get() = grade != null
    val primaryTeacher: String get() = theoryTeacher.ifBlank { practicalTeacher }
}

// 课程概览界面状态
@Immutable
data class CourseOverviewUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val syncMessage: String? = null,
    val courses: List<CourseGroupItem> = emptyList(),
    val unmatchedExams: List<ExamRecord> = emptyList(),
    val unmatchedGrades: List<CourseGradeRecord> = emptyList(),
    val gradeSummary: SemesterGpaSummary? = null,
    val theoryCount: Int = 0,
    val practicalCount: Int = 0,
    val totalCredits: Double = 0.0,
    val courseColors: List<CourseColor> = DefaultCourseColors
)

// 课程概览视图模型
class CourseOverviewViewModel(
    private val scheduleRepository: ScheduleRepository,
    private val settingsRepository: SettingsRepository,
    examRepository: ExamRepository,
    gradeRepository: GradeRepository,
    private val cqustSyncManager: CqustSyncManager,
    private val strings: PlatformStringProvider
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    private val _syncMessage = MutableStateFlow<String?>(null)
    private val refreshStateFlow = combine(_isRefreshing, _syncMessage) { refreshing, msg ->
        refreshing to msg
    }

    // 响应式聚合课程、考试与成绩概览状态
    val uiState: StateFlow<CourseOverviewUiState> = combine(
        scheduleRepository.allCoursesFlow,
        settingsRepository.appSettingsFlow,
        examRepository.currentSemesterExamsFlow,
        gradeRepository.currentSemesterGradesFlow,
        refreshStateFlow
    ) { allCourses, settings, exams, grades, (isRefreshing, syncMessage) ->
        val palette = parseCoursePaletteJson(settings.customCourseColorsJson)
        val examsByCourseId = exams.filter { !it.courseId.isNullOrBlank() }.groupBy { it.courseId }
        val gradeByCourseId = grades
            .filter { !it.courseId.isNullOrBlank() }
            .associateBy { it.courseId }

        val groups = allCourses.map { relation ->
            val course = relation.course
            val theoryEvents = relation.events.filter { !it.isPractical }
            val practicalEvents = relation.events.filter { it.isPractical }

            val theorySlots = theoryEvents.toCompressedSlots()
                .sortedWith(compareBy({ it.day }, { sectionTimeKey(it.startSection) }, { it.weeks.minOrNull() ?: 0 }))
            val practicalSlots = practicalEvents.toCompressedSlots()
                .sortedWith(compareBy({ it.weeks.minOrNull() ?: 0 }, { it.day }, { sectionTimeKey(it.startSection) }))

            val theoryTeacher = theoryEvents
                .map { it.teacher }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("/")

            val practicalTeacher = practicalEvents
                .map { it.teacher }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("/")

            val projectCount = practicalEvents
                .map { it.projectName }
                .filter { it.isNotBlank() }
                .distinct()
                .size

            CourseGroupItem(
                courseId = course.id,
                courseCode = course.courseCode,
                name = course.name,
                credit = course.credit,
                category = course.category,
                theoryTeacher = theoryTeacher,
                practicalTeacher = practicalTeacher,
                colorIndex = course.colorIndex,
                theorySlots = theorySlots,
                practicalSlots = practicalSlots,
                isPracticalOnly = theoryEvents.isEmpty() && practicalEvents.isNotEmpty(),
                projectCount = projectCount,
                exams = examsByCourseId[course.id].orEmpty().distinctBy { it.id },
                grade = gradeByCourseId[course.id]
            )
        }.sortedBy { it.name }

        val courseIds = groups.map { it.courseId }.toSet()
        CourseOverviewUiState(
            isLoading = false,
            isRefreshing = isRefreshing,
            syncMessage = syncMessage,
            courses = groups,
            unmatchedExams = exams.filter { it.courseId.isNullOrBlank() || it.courseId !in courseIds },
            unmatchedGrades = grades.filter { it.courseId.isNullOrBlank() || it.courseId !in courseIds },
            gradeSummary = calculateSemesterGpa(grades),
            theoryCount = groups.count { it.hasTheory },
            practicalCount = groups.count { it.hasPractical },
            totalCredits = groups.sumOf { it.credit.toDoubleOrNull() ?: 0.0 },
            courseColors = palette
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CourseOverviewUiState()
    )

    // 下拉刷新当前学期课程、考试与成绩
    fun refreshData(onNeedLogin: () -> Unit) {
        if (_isRefreshing.value) return
        val cachedSettings = settingsRepository.currentSettings
        if (!cachedSettings.isLoggedIn || cachedSettings.studentId.isBlank() || cachedSettings.passwordEncrypted.isBlank()) {
            onNeedLogin()
            return
        }
        // 同步置位以符合 PullToRefresh 的 isRefreshing 契约
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                val settings = settingsRepository.getAppSettingsOnce()
                if (!settings.isLoggedIn || settings.studentId.isBlank() || settings.passwordEncrypted.isBlank()) {
                    onNeedLogin()
                    return@launch
                }
                val rawPassword = LocalCrypto.decrypt(settings.passwordEncrypted)
                val currentSemester = scheduleRepository.getCurrentSemesterOnce()
                val result = cqustSyncManager.syncCourses(
                    studentId = settings.studentId,
                    passwordRaw = rawPassword,
                    targetSemesterId = currentSemester?.id,
                    syncSource = "pull_refresh"
                )
                if (result.isSuccess) {
                    val summary = result.getOrNull()
                    _syncMessage.value = strings.syncSuccess(
                        summary?.regularCount ?: 0,
                        summary?.practicalCount ?: 0
                    )
                } else {
                    val err = result.exceptionOrNull()
                    if (err is CaptchaRequiredException) {
                        onNeedLogin()
                    } else {
                        _syncMessage.value = err?.message ?: strings.syncFailedDefault()
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    // 清除同步提示消息
    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
