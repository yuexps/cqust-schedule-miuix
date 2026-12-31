package top.msfxp.schedule.data.api

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import top.msfxp.schedule.data.db.ScheduleDatabase
import top.msfxp.schedule.data.model.COURSE_TYPE_PRACTICAL
import top.msfxp.schedule.data.model.Course
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.EXAM_TYPE_DEFAULT
import top.msfxp.schedule.data.model.ExamFetchResult
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.GradeFetchResult
import top.msfxp.schedule.data.model.Semester
import top.msfxp.schedule.data.model.StudentProfile
import top.msfxp.schedule.data.model.buildCourseId
import top.msfxp.schedule.data.model.buildExamRecordId
import top.msfxp.schedule.data.model.buildGradeRecordId
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.extractBaseCourseCode
import top.msfxp.schedule.data.model.requireBaseCourseCode
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.GradeRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.currentEpochMillis
import top.msfxp.schedule.util.ioDispatcher
import top.msfxp.schedule.util.minusDays
import top.msfxp.schedule.util.previousOrSameMonday
import top.msfxp.schedule.util.todayLocalDate

// 需要用户输入图形验证码时抛出的携带会话挑战异常
class CaptchaRequiredException(
    message: String,
    val challenge: CasCaptchaChallenge
) : Exception(message)

// 同步结果统计数据模型
data class SyncResultSummary(
    val regularCount: Int,
    val practicalCount: Int,
    val examCount: Int = 0,
    val gradeCount: Int = 0
) {
    val totalCount: Int get() = regularCount + practicalCount
}

// 课表、考试与成绩抓取结果
private data class ScheduleFetchBundle(
    val eamsResult: EamsFetchResult,
    val practicalItems: List<RawPracticalItem>,
    val practicalError: String? = null,
    val practicalFetched: Boolean = false,
    val practicalYearTerm: String? = null,
    val practicalDefaultTerm: String? = null,
    val practicalCurrentWeek: Int? = null,
    val examResult: ExamFetchResult? = null,
    val gradeResult: GradeFetchResult? = null
)

// 课表数据同步服务协调器
class CqustSyncManager(
    private val database: ScheduleDatabase,
    private val settingsRepository: SettingsRepository,
    private val scheduleRepository: ScheduleRepository,
    private val examRepository: ExamRepository,
    private val gradeRepository: GradeRepository
) {

    // 登录教务并同步课表到本地数据库
    suspend fun syncCourses(
        studentId: String,
        passwordRaw: String,
        targetSemesterId: String? = null,
        allowEmpty: Boolean = true,
        captchaChallenge: CasCaptchaChallenge? = null,
        captchaInput: String = "",
        syncSource: String = "manual",
        onProgress: ((String) -> Unit)? = null
    ): Result<SyncResultSummary> = withContext(ioDispatcher) {
        val sid = studentId.trim()
        val pwd = passwordRaw

        if (sid.isEmpty()) return@withContext Result.failure(IllegalArgumentException("学号不能为空"))
        if (pwd.isEmpty()) return@withContext Result.failure(IllegalArgumentException("密码不能为空"))

        // 1. 统一身份认证登录获取 WebVPN 会话
        val syncStartMs = currentEpochMillis()
        AppLogger.i("SyncManager", "Start sync (source=$syncSource, hasTargetSemester=${!targetSemesterId.isNullOrBlank()}, withCaptcha=${captchaChallenge != null})")
        onProgress?.invoke("正在登录")
        val casResult = CqustCasAuthClient.login(
            studentId = sid,
            passwordRaw = pwd,
            captchaChallenge = captchaChallenge,
            captchaInput = captchaInput
        )
        if (!casResult.success || casResult.session == null) {
            val errMsg = casResult.errorMessage ?: "登录失败，请检查账号或网络"
            val challenge = casResult.captchaChallenge
            if (casResult.isNeedCaptcha && challenge != null) {
                AppLogger.w("SyncManager", "Captcha required")
                return@withContext Result.failure(CaptchaRequiredException(errMsg, challenge))
            }
            AppLogger.e("SyncManager", "CAS login failed: $errMsg")
            return@withContext Result.failure(Exception(errMsg))
        }
        val session = casResult.session
        val casElapsedMs = currentEpochMillis() - syncStartMs

        // 2. 预查本地学期映射，避免实践分支等待教务系统
        val localPracticalTerm = targetSemesterId?.takeIf { it.isNotBlank() }?.let { semId ->
            scheduleRepository.getSemesterById(semId)?.let { "${it.schoolYear}-${it.name}" }
        }

        // 3. 并行接入教务系统与实践系统并抓取全量数据
        onProgress?.invoke("正在接入系统")
        val fetchStartMs = currentEpochMillis()
        val fetchBundle = fetchScheduleData(
            session = session,
            studentId = sid,
            targetSemesterId = targetSemesterId,
            localPracticalTerm = localPracticalTerm,
            onProgress = onProgress
        )
        val fetchElapsedMs = currentEpochMillis() - fetchStartMs
        val eamsResult = fetchBundle.eamsResult

        if (!eamsResult.success) {
            val errMsg = eamsResult.errorMessage ?: "教务课表解析失败"
            AppLogger.e("SyncManager", "EAMS fetch failed: $errMsg")
            return@withContext Result.failure(Exception(errMsg))
        }
        if (fetchBundle.practicalError != null) {
            AppLogger.e("SyncManager", "Practical fetch failed, abort sync: ${fetchBundle.practicalError}")
            return@withContext Result.failure(Exception(fetchBundle.practicalError))
        }
        val gradeRes = fetchBundle.gradeResult
        if (gradeRes != null && !gradeRes.success) {
            AppLogger.w("SyncManager", "Grade fetch failed, keep local grades: ${gradeRes.errorMessage ?: "unknown"}")
        }
        val examRes = fetchBundle.examResult
        if (examRes != null && !examRes.success && examRes.errorMessage?.contains("缺少课程代码") == true) {
            AppLogger.e("SyncManager", "Exam validation failed, abort sync: ${examRes.errorMessage}")
            return@withContext Result.failure(Exception(examRes.errorMessage))
        }
        if (examRes != null && !examRes.success) {
            AppLogger.w("SyncManager", "Exam fetch failed, keep local exams: ${examRes.errorMessage ?: "unknown"}")
        }
        if (!allowEmpty && eamsResult.courses.isEmpty()) {
            return@withContext Result.failure(Exception("返回课程数为 0，不覆盖本地课表"))
        }

        val semesterId = eamsResult.semesterId?.ifBlank { null }
            ?: eamsResult.semesters.firstOrNull()?.id.orEmpty()
        if (semesterId.isBlank()) {
            return@withContext Result.failure(Exception("未能识别当前学期，已取消同步"))
        }

        // 3. 构建时空原子矩阵并继承已有课程配色
        val tableId = scheduleRepository.getOrCreateDefaultTableId()
        val practicalItems = if (fetchBundle.practicalFetched) {
            fetchBundle.practicalItems
        } else {
            AppLogger.w("SyncManager", "Practical fetch failed, keep local practical courses")
            loadExistingPracticalItems(tableId, semesterId)
        }
        val existingColorMap = scheduleRepository.getCourseColorMap(tableId, semesterId)
        val buildResult = ScheduleMatrixBuilder.build(
            tableId = tableId,
            semesterId = semesterId,
            eamsCourses = eamsResult.courses,
            practicalItems = practicalItems,
            existingColorMap = existingColorMap
        )

        // 4. 单事务原子持久化
        try {
            val calibratedStartDate = if (
                fetchBundle.practicalCurrentWeek != null &&
                !fetchBundle.practicalYearTerm.isNullOrBlank() &&
                fetchBundle.practicalYearTerm == fetchBundle.practicalDefaultTerm
            ) {
                inferSemesterStartDateFromWeek(todayLocalDate(), fetchBundle.practicalCurrentWeek)
            } else {
                null
            }
            val semesterEntities = buildSemesterEntities(eamsResult, semesterId, calibratedStartDate)
            val examRecords = buildExamRecords(
                result = fetchBundle.examResult,
                tableId = tableId,
                semesterId = semesterId,
                courses = buildResult.courses
            )
            val gradeRecords = buildGradeRecords(
                result = fetchBundle.gradeResult,
                tableId = tableId,
                semesterId = semesterId,
                courses = buildResult.courses
            )

            database.useWriterConnection { transactor ->
                transactor.immediateTransaction {
                    scheduleRepository.saveSemesterSchedule(
                        tableId = tableId,
                        semesterId = semesterId,
                        courses = buildResult.courses,
                        events = buildResult.events
                    )
                    // 清理原排课已失效的调课记录
                    val validOriginKeys = buildResult.events.map {
                        "${it.courseId}|${it.eventType}|${it.week}|${it.day}|${it.startSection}"
                    }.toSet()
                    val staleIds = scheduleRepository.getAdjustmentsOnce(tableId, semesterId)
                        .filter { adj ->
                            "${adj.courseId}|${adj.eventType}|${adj.originalWeek}|${adj.originalDay}|${adj.originalStartSection}" !in validOriginKeys
                        }
                        .map { it.id }
                    if (staleIds.isNotEmpty()) {
                        scheduleRepository.deleteAdjustmentsByIds(staleIds)
                        AppLogger.i("SyncManager", "Pruned ${staleIds.size} stale adjustments")
                    }
                    if (semesterEntities.isNotEmpty()) {
                        scheduleRepository.replaceSemesters(semesterEntities, semesterId)
                    } else {
                        scheduleRepository.setActiveSemester(semesterId)
                    }
                    if (examRecords != null) {
                        examRepository.replaceSemesterExams(tableId, semesterId, examRecords)
                    }
                    if (gradeRecords != null) {
                        gradeRepository.replaceSemesterGrades(tableId, semesterId, gradeRecords)
                    }
                }
            }
            persistProfileAndCredentials(sid, pwd, eamsResult.profile)

            val summary = SyncResultSummary(
                regularCount = buildResult.theoryCourseCount,
                practicalCount = buildResult.practicalCourseCount,
                examCount = examRecords?.size ?: 0,
                gradeCount = gradeRecords?.size ?: 0
            )
            val elapsedMs = currentEpochMillis() - syncStartMs
            AppLogger.i(
                "SyncManager",
                "Sync completed in ${elapsedMs}ms (cas=${casElapsedMs}ms, fetch=${fetchElapsedMs}ms): regular=${summary.regularCount}, practical=${summary.practicalCount}, exam=${summary.examCount}, grade=${summary.gradeCount}"
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("SyncManager", "Save schedule failed", e)
            Result.failure(Exception("课表保存失败，请重试", e))
        }
    }

    // 先串行完成教务单点登录，再并行抓取实践与教务数据，避免两个 SSO 争用同一网关会话
    private suspend fun fetchScheduleData(
        session: CqustWebVpnSession,
        studentId: String,
        targetSemesterId: String?,
        localPracticalTerm: String?,
        onProgress: ((String) -> Unit)?
    ): ScheduleFetchBundle = coroutineScope {
        val eamsConn = CqustCasAuthClient.connectEams(session)
        if (eamsConn.isFailure) {
            val errMsg = eamsConn.exceptionOrNull()?.message ?: "教务系统单点登录失败"
            return@coroutineScope ScheduleFetchBundle(
                eamsResult = EamsFetchResult(success = false, errorMessage = errMsg),
                practicalItems = emptyList()
            )
        }

        val semCalendarDeferred = CompletableDeferred<Pair<List<Semester>, String>>()

        val practicalDeferred = async {
            val initResult = CqustPracticalParser.initSession(session)
            if (initResult.isFailure) {
                return@async PracticalFetchResult(
                    success = false,
                    errorMessage = initResult.exceptionOrNull()?.message ?: "实践课表初始化失败"
                )
            }
            val context = initResult.getOrThrow()
            val resolvedTerm = when {
                targetSemesterId.isNullOrBlank() -> null
                !localPracticalTerm.isNullOrBlank() -> localPracticalTerm
                else -> {
                    val (semesters, activeId) = semCalendarDeferred.await()
                    val matched = semesters.find { it.id == activeId } ?: semesters.firstOrNull()
                    matched?.let { "${it.schoolYear}-${it.name}" }
                }
            }
            CqustPracticalParser.fetchPages(context, session, resolvedTerm)
        }

        val eamsDeferred = async {
            CqustEamsParser.fetchAllWithExtras(
                session = session,
                studentId = studentId,
                targetSemesterId = targetSemesterId,
                onSemesterCalendarReady = { semesters, resolvedId ->
                    if (!semCalendarDeferred.isCompleted) {
                        semCalendarDeferred.complete(semesters to resolvedId)
                    }
                },
                onProgress = onProgress
            ).also {
                if (!semCalendarDeferred.isCompleted) {
                    semCalendarDeferred.complete(it.eamsResult.semesters to it.eamsResult.semesterId.orEmpty())
                }
            }
        }

        val eamsBundle = eamsDeferred.await()
        val practicalResult = practicalDeferred.await()

        val practicalItems = if (practicalResult.success) practicalResult.items else emptyList()
        val practicalError = if (!practicalResult.success && practicalResult.errorMessage?.contains("缺少课程代码") == true) {
            practicalResult.errorMessage
        } else {
            null
        }

        ScheduleFetchBundle(
            eamsResult = eamsBundle.eamsResult,
            practicalItems = practicalItems,
            practicalError = practicalError,
            practicalFetched = practicalResult.success,
            practicalYearTerm = practicalResult.yearTerm,
            practicalDefaultTerm = practicalResult.defaultYearTerm,
            practicalCurrentWeek = practicalResult.currentWeek,
            examResult = eamsBundle.examResult,
            gradeResult = eamsBundle.gradeResult
        )
    }

    // 实践抓取失败时从本地重建，保留已有实践排课
    private suspend fun loadExistingPracticalItems(
        tableId: String,
        semesterId: String
    ): List<RawPracticalItem> {
        val practicalEvents = scheduleRepository.getAllEventsForSemester(tableId, semesterId)
            .filter { it.courseType == COURSE_TYPE_PRACTICAL }
        if (practicalEvents.isEmpty()) return emptyList()

        return practicalEvents.groupBy { event ->
            listOf(
                event.courseId, event.projectName, event.day, event.startSection, event.endSection,
                event.location, event.teacher, event.studentCount
            )
        }.map { (_, group) ->
            val first = group.first()
            RawPracticalItem(
                courseCode = first.courseCode,
                name = first.courseName,
                projectName = first.projectName,
                day = first.day,
                startSection = first.startSection,
                endSection = first.endSection,
                weeks = group.map { it.week }.distinct().sorted(),
                location = first.location,
                teacher = first.teacher,
                studentCount = first.studentCount
            )
        }
    }

    // 构建课程成绩实体并绑定唯一课程主键
    private fun buildGradeRecords(
        result: GradeFetchResult?,
        tableId: String,
        semesterId: String,
        courses: List<Course>
    ): List<CourseGradeRecord>? {
        if (result == null || !result.success || semesterId.isBlank()) return null
        val now = currentEpochMillis()
        val courseIds = courses.map { it.id }.toSet()
        return result.items.map { item ->
            val baseCode = extractBaseCourseCode(item.lessonNo.ifBlank { item.courseCode })
            val candidateCourseId = if (baseCode.isNotBlank()) buildCourseId(tableId, semesterId, baseCode) else null
            CourseGradeRecord(
                id = buildGradeRecordId(tableId, semesterId, item),
                tableId = tableId,
                semesterId = semesterId,
                courseId = if (candidateCourseId != null && candidateCourseId in courseIds) candidateCourseId else null,
                remoteGradeId = item.remoteGradeId,
                courseCode = item.courseCode,
                lessonNo = item.lessonNo,
                courseName = item.courseName,
                category = item.category,
                credit = item.credit,
                usualScore = item.usualScore,
                finalExamScore = item.finalExamScore,
                overallScore = item.overallScore,
                makeupScore = item.makeupScore,
                finalScore = item.finalScore,
                gpa = item.gpa,
                updatedAt = now
            )
        }
    }

    // 构建考试记录实体并绑定唯一课程主键
    private fun buildExamRecords(
        result: ExamFetchResult?,
        tableId: String,
        semesterId: String,
        courses: List<Course>
    ): List<ExamRecord>? {
        if (result == null || !result.success || semesterId.isBlank()) return null
        val now = currentEpochMillis()
        val courseIds = courses.map { it.id }.toSet()
        return result.items.map { item ->
            val baseCode = requireBaseCourseCode(item.courseCode, "考试:${item.courseName}")
            val candidateCourseId = buildCourseId(tableId, semesterId, baseCode)
            ExamRecord(
                id = buildExamRecordId(tableId, semesterId, item),
                tableId = tableId,
                semesterId = semesterId,
                courseId = if (candidateCourseId in courseIds) candidateCourseId else null,
                examType = item.examType.ifBlank { EXAM_TYPE_DEFAULT },
                sequence = item.sequence,
                courseCode = item.courseCode,
                courseName = item.courseName,
                examDate = item.examDate,
                week = item.week,
                weekday = item.weekday,
                startTime = item.startTime,
                endTime = item.endTime,
                position = item.position?.trim()?.ifBlank { null },
                seatNo = item.seatNo,
                status = item.status,
                remark = item.remark,
                arrangeText = item.arrangeText,
                updatedAt = now
            )
        }
    }

    // 构建学期列表：开学日按 本地已有 > 实践反推 > 默认估算 优先级
    private suspend fun buildSemesterEntities(
        eamsResult: EamsFetchResult,
        activeSemesterId: String,
        calibratedStartDate: LocalDate? = null
    ): List<Semester> {
        val semesterEntities = mutableListOf<Semester>()
        for (semInfo in eamsResult.semesters) {
            val existing = scheduleRepository.getSemesterById(semInfo.id)
            val startDate = existing?.startDate?.ifBlank { null }
                ?: (if (semInfo.id == activeSemesterId) calibratedStartDate?.toString() else null)
                ?: semInfo.effectiveStartDate.toString()

            semesterEntities.add(
                Semester(
                    id = semInfo.id,
                    schoolYear = semInfo.schoolYear,
                    name = semInfo.name,
                    label = semInfo.label,
                    startDate = startDate,
                    totalWeeks = existing?.totalWeeks ?: 20,
                    isCurrent = (semInfo.id == activeSemesterId)
                )
            )
        }
        return semesterEntities
    }

    // 加密持久化档案与凭证
    private suspend fun persistProfileAndCredentials(
        studentId: String,
        passwordRaw: String,
        profile: StudentProfile
    ) {
        val encryptedPassword = LocalCrypto.encrypt(passwordRaw)
        settingsRepository.saveFullProfileAndCredentials(
            studentId = studentId,
            studentName = profile.name,
            college = profile.college,
            major = profile.major,
            className = profile.className,
            passwordEncrypted = encryptedPassword
        )
    }

    // 静默同步课表
    suspend fun silentSync(onProgress: ((String) -> Unit)? = null): Result<SyncResultSummary> {
        val settings = settingsRepository.getAppSettingsOnce()
        if (!settings.isLoggedIn || settings.studentId.isBlank() || settings.passwordEncrypted.isBlank()) {
            return Result.failure(IllegalStateException("尚未保存登录凭证"))
        }
        val pwd = LocalCrypto.decrypt(settings.passwordEncrypted)
        val currentSemester = scheduleRepository.getCurrentSemesterOnce()
        return syncCourses(
            studentId = settings.studentId,
            passwordRaw = pwd,
            targetSemesterId = currentSemester?.id,
            allowEmpty = false,
            syncSource = "silent",
            onProgress = onProgress
        )
    }

    // 满足冷却时间条件时后台静默同步
    suspend fun silentSyncIfNeeded(cooldownHours: Long = 12L): Result<SyncResultSummary>? {
        val settings = settingsRepository.getAppSettingsOnce()
        if (!settings.isLoggedIn || settings.studentId.isBlank() || settings.passwordEncrypted.isBlank()) {
            return null
        }
        val now = currentEpochMillis()
        val lastSync = settings.lastSyncTime
        if ((now - lastSync) < (cooldownHours * 3600L * 1000L)) return null
        val res = silentSync()
        if (res.isSuccess) {
            settingsRepository.updateLastSyncTime(now)
        }
        return res
    }
}

// 本地密码加解密门面，委托平台安全存储实现
object LocalCrypto {
    fun encrypt(rawText: String): String =
        top.msfxp.schedule.platform.PlatformCryptoProvider.credentialCrypto.encrypt(rawText)

    fun decrypt(encryptedText: String): String =
        top.msfxp.schedule.platform.PlatformCryptoProvider.credentialCrypto.decrypt(encryptedText)
}

// 根据当前日期与教学周反推第 1 周周一开学日期
internal fun inferSemesterStartDateFromWeek(today: LocalDate, currentWeek: Int): LocalDate? {
    if (currentWeek !in 1..30) return null
    return today.previousOrSameMonday().minusDays((currentWeek - 1) * 7)
}
