package top.msfxp.schedule.data.api

import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import top.msfxp.schedule.data.model.ExamFetchResult
import top.msfxp.schedule.data.model.GradeFetchResult
import top.msfxp.schedule.data.model.RawExamItem
import top.msfxp.schedule.data.model.RawGradeItem
import top.msfxp.schedule.data.model.Semester
import top.msfxp.schedule.data.model.StudentProfile
import top.msfxp.schedule.data.model.requireBaseCourseCode
import top.msfxp.schedule.util.AppLogger

// 原始教务课程排课条目模型
data class RawEamsCourse(
    val courseCode: String = "",
    val name: String,
    val credit: String = "",
    val category: String = "",
    val studentCount: Int = 0,
    val teacher: String = "",
    val position: String = "",
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int> = emptyList(),
    val remark: String = ""
)

// 教务抓取解析结果
data class EamsFetchResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val studentId: String? = null,
    val semesterId: String? = null,
    val profile: StudentProfile = StudentProfile(),
    val semesters: List<Semester> = emptyList(),
    val courses: List<RawEamsCourse> = emptyList(),
    val projectIds: List<String> = listOf("1"),
    val statusCode: Int? = null,
    val isTimeout: Boolean = false,
    val isNetworkError: Boolean = false
)

// 教务全量（课表 + 考试 + 成绩）聚合抓取结果
data class EamsBundleResult(
    val eamsResult: EamsFetchResult,
    val examResult: ExamFetchResult? = null,
    val gradeResult: GradeFetchResult? = null
)

// 课表入口数据模型
private data class CourseTableEntryInfo(
    val tagId: String,
    val defaultSemesterId: String,
    val scheduleIds: String,
    val primaryProjectId: String = "1",
    val projectIds: List<String> = listOf("1")
)

// 单源教务系统解析器
object CqustEamsParser {
    private const val JWNEW_HOST = "jwnew.cqust.edu.cn"
    private const val DEFAULT_PROJECT_ID = "1"
    private const val MAX_VALID_WEEK = 30
    private val BG_GO_EAMS_REGEX = Regex("""bg\.Go\(\s*['"](/eams/[^'"]+)['"]""")
    private val PROJECT_ID_REGEX = Regex("""projectId=(\d+)""")

    // 按项目屏障并发抓取课表、培养计划、考试与成绩（主修四路并行，附加项目串行切换）
    suspend fun fetchAllWithExtras(
        session: CqustWebVpnSession,
        studentId: String,
        targetSemesterId: String? = null,
        onSemesterCalendarReady: ((List<Semester>, String) -> Unit)? = null,
        onProgress: ((String) -> Unit)? = null
    ): EamsBundleResult {
        return try {
            coroutineScope {
                val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")

                // 1. 档案无下游依赖，挂起至汇合前再 await；同时获取课表入口信息
                onProgress?.invoke("正在获取学期信息")
                val profileDeferred = async { fetchStudentProfile(session, baseUrl, studentId) }
                val entryInfo = fetchCourseTableEntry(session, baseUrl)
                if (entryInfo.scheduleIds.isBlank()) {
                    AppLogger.w("EamsParser", "fetchAllWithExtras: blank scheduleIds")
                    onSemesterCalendarReady?.invoke(emptyList(), targetSemesterId.orEmpty())
                    return@coroutineScope EamsBundleResult(
                        eamsResult = EamsFetchResult(success = false, errorMessage = "未能获取排课信息，请稍后重试")
                    )
                }

                // 2. 学期日历：已知 targetSemesterId 时不阻塞主修四路业务请求
                val semDeferred = async {
                    fetchSemesterCalendar(
                        session = session,
                        baseUrl = baseUrl,
                        tagId = entryInfo.tagId,
                        targetSemesterId = targetSemesterId.orEmpty(),
                        defaultSemesterId = entryInfo.defaultSemesterId
                    ).also { (semId, list) ->
                        val resolved = targetSemesterId?.ifBlank { null }
                            ?: semId.ifBlank { list.find { it.isCurrent }?.id ?: list.firstOrNull()?.id.orEmpty() }
                        onSemesterCalendarReady?.invoke(list, resolved)
                    }
                }

                val initialSemesterId = targetSemesterId?.ifBlank { null }
                val detectedSemesterId = if (initialSemesterId != null) {
                    initialSemesterId
                } else {
                    val (dynamicSemId, list) = semDeferred.await()
                    dynamicSemId.ifBlank { list.find { it.isCurrent }?.id ?: list.firstOrNull()?.id.orEmpty() }
                }

                // 3. 主修项目内部四路并发（课表 || 培养计划 || 考试 || 成绩）
                onProgress?.invoke("正在同步数据")
                val tableDeferred = async {
                    fetchProjectCourseTableHtml(
                        session = session,
                        baseUrl = baseUrl,
                        projectId = entryInfo.primaryProjectId,
                        semesterId = detectedSemesterId,
                        scheduleIds = entryInfo.scheduleIds
                    )
                }
                val planDeferred = async {
                    fetchTeachingPlan(session, baseUrl, detectedSemesterId, entryInfo.primaryProjectId)
                }
                val examDeferred = async {
                    CqustExamParser.fetchSingleProject(session, detectedSemesterId.ifBlank { null })
                }
                val gradeDeferred = async {
                    CqustGradeParser.fetchSingleProject(session, detectedSemesterId)
                }

                val primaryTableHtml = tableDeferred.await()
                val primaryPlanMap = planDeferred.await()
                val primaryExamRes = examDeferred.await()
                val primaryGradeRes = gradeDeferred.await()

                if (isSessionExpiredHtml(primaryTableHtml)) {
                    AppLogger.w("EamsParser", "fetchAllWithExtras: session expired (htmlLen=${primaryTableHtml.length})")
                    return@coroutineScope EamsBundleResult(
                        eamsResult = EamsFetchResult(
                            success = false,
                            errorMessage = "教务登录已失效，请重新登录",
                            isNetworkError = false
                        )
                    )
                }

                val mergedCourses = mutableListOf<RawEamsCourse>()
                val mergedPlanMap = primaryPlanMap.toMutableMap()
                if (hasCourseTablePayload(primaryTableHtml)) {
                    mergedCourses.addAll(parseCourseTableHtml(primaryTableHtml))
                }

                val mergedExams = mutableListOf<RawExamItem>()
                var examAnySucceeded = primaryExamRes.success
                var examLastError = primaryExamRes.errorMessage
                if (primaryExamRes.success) mergedExams.addAll(primaryExamRes.items)

                val mergedGrades = mutableListOf<RawGradeItem>()
                var gradeSessionExpired = primaryGradeRes.isSessionExpired
                var gradeLastError = primaryGradeRes.errorMessage
                if (primaryGradeRes.success) mergedGrades.addAll(primaryGradeRes.items)

                // 4. 附加培养项目（如微专业）：按项目串行切换，避免 Session 竞态
                val extraProjects = entryInfo.projectIds.filter { it != entryInfo.primaryProjectId }
                if (extraProjects.isNotEmpty()) {
                    try {
                        for (projectId in extraProjects) {
                            val extraData = fetchExtraProjectData(
                                session = session,
                                baseUrl = baseUrl,
                                projectId = projectId,
                                semesterId = detectedSemesterId,
                                fallbackScheduleIds = entryInfo.scheduleIds
                            )
                            mergedCourses.addAll(extraData.first)
                            extraData.second.forEach { (code, info) ->
                                if (!mergedPlanMap.containsKey(code)) mergedPlanMap[code] = info
                            }

                            val extraExam = CqustExamParser.fetchSingleProject(
                                session = session,
                                semesterId = detectedSemesterId.ifBlank { null },
                                switchProjectId = projectId
                            )
                            if (extraExam.success) {
                                examAnySucceeded = true
                                mergedExams.addAll(extraExam.items)
                            } else {
                                examLastError = extraExam.errorMessage
                            }

                            val extraGrade = CqustGradeParser.fetchSingleProject(
                                session = session,
                                semesterId = detectedSemesterId,
                                switchProjectId = projectId
                            )
                            if (extraGrade.success) {
                                mergedGrades.addAll(extraGrade.items)
                            } else {
                                if (extraGrade.isSessionExpired) gradeSessionExpired = true
                                gradeLastError = extraGrade.errorMessage
                            }
                        }
                    } finally {
                        if (currentCoroutineContext().isActive) {
                            try {
                                session.getFollowingRedirects("$baseUrl/courseTableForStd!index.action?projectId=${entryInfo.primaryProjectId}")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                            }
                        }
                    }
                }

                // 5. 等待后台挂起的学期日历与学生档案
                val (_, semesterList) = semDeferred.await()
                val profile = profileDeferred.await()

                val finalCourses = deduplicateCourses(mergedCourses).map { c ->
                    val info = mergedPlanMap[c.courseCode]
                    if (info != null) {
                        c.copy(
                            category = info.category.ifBlank { c.category },
                            credit = info.credit.ifBlank { c.credit },
                            studentCount = if (info.studentCount > 0) info.studentCount else c.studentCount
                        )
                    } else {
                        c
                    }
                }

                val eamsResult = EamsFetchResult(
                    success = true,
                    studentId = studentId,
                    semesterId = detectedSemesterId,
                    profile = profile,
                    semesters = semesterList,
                    courses = finalCourses,
                    projectIds = entryInfo.projectIds
                )
                val examResult = when {
                    primaryExamRes.isSessionExpired -> primaryExamRes
                    !examAnySucceeded && examLastError != null -> ExamFetchResult(success = false, errorMessage = examLastError)
                    else -> ExamFetchResult(success = true, items = CqustExamParser.mergeExamItems(mergedExams))
                }
                val gradeResult = when {
                    gradeSessionExpired -> GradeFetchResult(success = false, errorMessage = "教务登录已失效，请重新登录", isSessionExpired = true)
                    !primaryGradeRes.success && mergedGrades.isEmpty() -> GradeFetchResult(success = false, errorMessage = gradeLastError)
                    else -> GradeFetchResult(success = true, items = CqustGradeParser.mergeGradeItems(mergedGrades))
                }
                EamsBundleResult(eamsResult, examResult, gradeResult)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            AppLogger.e("EamsParser", "fetchAllWithExtras validation failed", e)
            onSemesterCalendarReady?.invoke(emptyList(), targetSemesterId.orEmpty())
            EamsBundleResult(EamsFetchResult(success = false, errorMessage = "教务课表校验失败: ${e.message}", isNetworkError = false))
        } catch (e: Exception) {
            AppLogger.e("EamsParser", "fetchAllWithExtras failed", e)
            onSemesterCalendarReady?.invoke(emptyList(), targetSemesterId.orEmpty())
            EamsBundleResult(EamsFetchResult(success = false, errorMessage = "教务课表获取失败，请稍后重试", isNetworkError = true))
        }
    }

    // 抓取并解析教务系统课表数据（自动兼容并合并主修/微专业等多培养项目）
    suspend fun fetchAndParse(
        session: CqustWebVpnSession,
        studentId: String,
        targetSemesterId: String? = null,
        onProgress: ((String) -> Unit)? = null
    ): EamsFetchResult {
        return try {
            val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")

            // 1. 并发获取学生档案与课表入口信息（均自动穿透多项目异步壳页）
            onProgress?.invoke("正在获取学期信息")
            val (profile, entryInfo) = coroutineScope {
                val profileDeferred = async { fetchStudentProfile(session, baseUrl, studentId) }
                val entryDeferred = async { fetchCourseTableEntry(session, baseUrl) }
                profileDeferred.await() to entryDeferred.await()
            }

            if (entryInfo.scheduleIds.isBlank()) {
                AppLogger.w("EamsParser", "fetchAndParse: blank scheduleIds")
                return EamsFetchResult(
                    success = false,
                    errorMessage = "未能获取排课信息，请稍后重试"
                )
            }

            // 2. 查询学期日历
            val (dynamicSemId, semesterList) = fetchSemesterCalendar(
                session = session,
                baseUrl = baseUrl,
                tagId = entryInfo.tagId,
                targetSemesterId = targetSemesterId.orEmpty(),
                defaultSemesterId = entryInfo.defaultSemesterId
            )
            val detectedSemesterId = targetSemesterId?.ifBlank { null }
                ?: dynamicSemId.ifBlank { semesterList.find { it.isCurrent }?.id ?: semesterList.firstOrNull()?.id.orEmpty() }

            // 3. 获取主修项目课表与培养计划
            onProgress?.invoke("正在同步数据")
            val (primaryTableHtml, primaryPlanMap) = coroutineScope {
                val tableDeferred = async {
                    fetchProjectCourseTableHtml(
                        session = session,
                        baseUrl = baseUrl,
                        projectId = entryInfo.primaryProjectId,
                        semesterId = detectedSemesterId,
                        scheduleIds = entryInfo.scheduleIds
                    )
                }
                val planDeferred = async {
                    fetchTeachingPlan(session, baseUrl, detectedSemesterId, entryInfo.primaryProjectId)
                }
                tableDeferred.await() to planDeferred.await()
            }

            if (isSessionExpiredHtml(primaryTableHtml)) {
                AppLogger.w("EamsParser", "fetchAndParse: session expired (htmlLen=${primaryTableHtml.length})")
                return EamsFetchResult(
                    success = false,
                    errorMessage = "教务登录已失效，请重新登录",
                    isNetworkError = false
                )
            }

            val mergedCourses = mutableListOf<RawEamsCourse>()
            val mergedPlanMap = primaryPlanMap.toMutableMap()
            if (hasCourseTablePayload(primaryTableHtml)) {
                mergedCourses.addAll(parseCourseTableHtml(primaryTableHtml))
            }

            // 4. 顺序切换并合并微专业等其余培养项目的课表与培养计划
            val extraProjects = entryInfo.projectIds.filter { it != entryInfo.primaryProjectId }
            if (extraProjects.isNotEmpty()) {
                try {
                    for (projectId in extraProjects) {
                        val extraData = fetchExtraProjectData(
                            session = session,
                            baseUrl = baseUrl,
                            projectId = projectId,
                            semesterId = detectedSemesterId,
                            fallbackScheduleIds = entryInfo.scheduleIds
                        )
                        mergedCourses.addAll(extraData.first)
                        extraData.second.forEach { (code, info) ->
                            if (!mergedPlanMap.containsKey(code)) {
                                mergedPlanMap[code] = info
                            }
                        }
                    }
                } finally {
                    // 切回主修项目，避免污染后续教务会话上下文
                    if (currentCoroutineContext().isActive) {
                        try {
                            session.getFollowingRedirects("$baseUrl/courseTableForStd!index.action?projectId=${entryInfo.primaryProjectId}")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            // 5. 去重并回填培养方案属性
            val finalCourses = deduplicateCourses(mergedCourses).map { c ->
                val info = mergedPlanMap[c.courseCode]
                if (info != null) {
                    c.copy(
                        category = info.category.ifBlank { c.category },
                        credit = info.credit.ifBlank { c.credit },
                        studentCount = if (info.studentCount > 0) info.studentCount else c.studentCount
                    )
                } else {
                    c
                }
            }

            EamsFetchResult(
                success = true,
                studentId = studentId,
                semesterId = detectedSemesterId,
                profile = profile,
                semesters = semesterList,
                courses = finalCourses,
                projectIds = entryInfo.projectIds
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            AppLogger.e("EamsParser", "fetchAndParse validation failed", e)
            EamsFetchResult(
                success = false,
                errorMessage = "教务课表校验失败: ${e.message}",
                isNetworkError = false
            )
        } catch (e: Exception) {
            AppLogger.e("EamsParser", "fetchAndParse failed", e)
            EamsFetchResult(
                success = false,
                errorMessage = "教务课表获取失败，请稍后重试",
                isNetworkError = true
            )
        }
    }

    // 拉取单个附加培养项目（如微专业）的课表与培养计划
    private suspend fun fetchExtraProjectData(
        session: CqustWebVpnSession,
        baseUrl: String,
        projectId: String,
        semesterId: String,
        fallbackScheduleIds: String
    ): Pair<List<RawEamsCourse>, Map<String, TeachingPlanInfo>> {
        return try {
            val (_, indexResp) = session.getFollowingRedirects("$baseUrl/courseTableForStd!index.action?projectId=$projectId")
            val indexHtml = indexResp.bodyAsText()
            val innerPath = extractBgGoRelativePath(indexHtml)
                ?: "/courseTableForStd!innerIndex.action?projectId=$projectId"
            val (_, innerResp) = session.getFollowingRedirects("$baseUrl$innerPath")
            val innerHtml = innerResp.bodyAsText()
            val scheduleIds = extractScheduleIds(innerHtml).ifBlank { fallbackScheduleIds }
            if (scheduleIds.isBlank()) return emptyList<RawEamsCourse>() to emptyMap()

            val tableHtml = fetchProjectCourseTableHtml(session, baseUrl, projectId, semesterId, scheduleIds)
            val planMap = fetchTeachingPlan(session, baseUrl, semesterId, projectId)
            val courses = if (hasCourseTablePayload(tableHtml)) parseCourseTableHtml(tableHtml) else emptyList()
            courses to planMap
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("EamsParser", "fetchExtraProjectData failed (projectId=$projectId)", e)
            emptyList<RawEamsCourse>() to emptyMap()
        }
    }

    // 拉取指定项目的课表 HTML
    private suspend fun fetchProjectCourseTableHtml(
        session: CqustWebVpnSession,
        baseUrl: String,
        projectId: String,
        semesterId: String,
        scheduleIds: String
    ): String {
        val tableBody = "ignoreHead=1&setting.kind=std&startWeek=1&project.id=$projectId&semester.id=$semesterId&ids=$scheduleIds"
        return session.post(
            url = "$baseUrl/courseTableForStd!courseTable.action",
            body = tableBody,
            referer = "$baseUrl/courseTableForStd.action"
        ).bodyAsText()
    }

    // 解析入口页，若为多项目异步壳页则自动跟进 innerIndex
    internal suspend fun resolveInnerPage(
        session: CqustWebVpnSession,
        baseUrl: String,
        entryRelativePath: String
    ): Pair<String, List<String>> {
        val (_, entryResp) = session.getFollowingRedirects("$baseUrl$entryRelativePath")
        val entryHtml = entryResp.bodyAsText()
        val projectIds = extractProjectIds(entryHtml)
        val innerPath = extractBgGoRelativePath(entryHtml) ?: return entryHtml to projectIds
        val (_, innerResp) = session.getFollowingRedirects("$baseUrl$innerPath")
        return innerResp.bodyAsText() to projectIds
    }

    // 提取页面中 bg.Go 指向的 /eams/ 相对路径
    internal fun extractBgGoRelativePath(html: String): String? {
        val rawPath = BG_GO_EAMS_REGEX.find(html)?.groupValues?.get(1) ?: return null
        return rawPath.removePrefix("/eams")
    }

    // 提取多项目壳页中的全部培养项目 ID（默认主修项目排首位）
    internal fun extractProjectIds(html: String): List<String> {
        val ids = linkedSetOf<String>()
        val bgPath = BG_GO_EAMS_REGEX.find(html)?.groupValues?.get(1)
        if (bgPath != null) {
            PROJECT_ID_REGEX.find(bgPath)?.groupValues?.get(1)?.let { ids.add(it) }
        }
        val navMatch = Regex("""<div[^>]*class=["'][^"']*navmenu[^"']*["'][^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)
            .find(html)
        if (navMatch != null) {
            PROJECT_ID_REGEX.findAll(navMatch.groupValues[1]).forEach { ids.add(it.groupValues[1]) }
        }
        if (ids.isEmpty()) ids.add(DEFAULT_PROJECT_ID)
        return ids.toList()
    }

    // 判断响应是否包含课表正文
    private fun hasCourseTablePayload(html: String): Boolean =
        html.contains("TaskActivity") || html.contains("未安排时间任务列表")

    // 判断响应是否为教务会话失效页
    private fun isSessionExpiredHtml(html: String): Boolean {
        if (html.isBlank()) return true
        return !hasCourseTablePayload(html) && (
            html.contains("loginForm") ||
                html.contains("cqustadminweb=1") ||
                html.contains("authserver/login")
            )
    }

    // 合并多项目课程时按完整排课签名去重
    private fun deduplicateCourses(courses: List<RawEamsCourse>): List<RawEamsCourse> {
        return courses.distinctBy {
            "${it.courseCode}|${it.name}|${it.day}|${it.startSection}|${it.endSection}|${it.position}|${it.teacher}|${it.weeks.joinToString(",")}"
        }
    }

    // 提取学生个人信息
    private suspend fun fetchStudentProfile(
        session: CqustWebVpnSession,
        baseUrl: String,
        studentId: String
    ): StudentProfile {
        return try {
            val (html, _) = resolveInnerPage(session, baseUrl, "/stdDetail.action")
            fun extractField(fieldName: String): String {
                val regex = Regex("""$fieldName\s*：\s*</td>\s*<td[^>]*>\s*([^<]+)""")
                return regex.find(html)?.groupValues?.get(1)?.trim().orEmpty()
            }
            StudentProfile(
                studentId = studentId,
                name = extractField("姓名"),
                college = extractField("院系"),
                major = extractField("专业"),
                className = extractField("行政班级")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            StudentProfile(studentId = studentId)
        }
    }

    // 一次性提取课表入口配置、排课标识与全部培养项目列表
    private suspend fun fetchCourseTableEntry(
        session: CqustWebVpnSession,
        baseUrl: String
    ): CourseTableEntryInfo {
        return try {
            val (pageHtml, projectIds) = resolveInnerPage(session, baseUrl, "/courseTableForStd.action")
            val primaryProjectId = projectIds.firstOrNull() ?: DEFAULT_PROJECT_ID

            val tagIdMatch = Regex("""id=["'](semesterBar\d+Semester)["']""").find(pageHtml)
            val tagId = tagIdMatch?.groupValues?.get(1) ?: "semesterBar"

            val pageSemId = Regex("""semesterCalendar\([^)]*value\s*:\s*["']?(\d+)["']?""").find(pageHtml)?.groupValues?.get(1)
                ?: Regex("""getSemesters\([^)]*value\s*:\s*["']?(\d+)["']?""").find(pageHtml)?.groupValues?.get(1)
                ?: Regex("""name=["']semester\.id["'][^>]*value=["'](\d+)["']""").find(pageHtml)?.groupValues?.get(1)
                ?: Regex("""value=["'](\d+)["'][^>]*name=["']semester\.id["']""").find(pageHtml)?.groupValues?.get(1)
                .orEmpty()

            CourseTableEntryInfo(
                tagId = tagId,
                defaultSemesterId = pageSemId,
                scheduleIds = extractScheduleIds(pageHtml),
                primaryProjectId = primaryProjectId,
                projectIds = projectIds
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CourseTableEntryInfo(
                tagId = "semesterBar",
                defaultSemesterId = "",
                scheduleIds = ""
            )
        }
    }

    // 从课表入口页提取排课标识 ids
    internal fun extractScheduleIds(pageHtml: String): String {
        val idsMatch = Regex("""addInput\(form,\s*["']ids["'],\s*["'](\d+)["']\)""").find(pageHtml)
            ?: Regex("""name=["']ids["'][^>]*value=["'](\d+)["']""").find(pageHtml)
        return idsMatch?.groupValues?.get(1).orEmpty()
    }

    // 提取学期日历
    private suspend fun fetchSemesterCalendar(
        session: CqustWebVpnSession,
        baseUrl: String,
        tagId: String,
        targetSemesterId: String,
        defaultSemesterId: String
    ): Pair<String, List<Semester>> {
        return try {
            val queryVal = targetSemesterId.ifBlank { defaultSemesterId }
            val postBody = "tagId=$tagId&dataType=semesterCalendar&value=$queryVal&empty=false"

            val resp = session.post(
                url = "$baseUrl/dataQuery.action",
                body = postBody,
                referer = "$baseUrl/courseTableForStd.action",
                isAjax = true
            )
            val text = resp.bodyAsText()

            val currentMatch = Regex("""semesterId:\s*["']?(\d+)["']?""").find(text)
            val currentSemId = currentMatch?.groupValues?.get(1)?.ifBlank { null }
                ?: defaultSemesterId.ifBlank { targetSemesterId }

            val semRegex = Regex("""\{[^}]*id:\s*(\d+)[^}]*schoolYear:\s*["']([^"']+)["'][^}]*name:\s*["']([^"']+)["'][^}]*\}""")
            val allList = semRegex.findAll(text).map { match ->
                val id = match.groupValues[1]
                val schoolYear = match.groupValues[2]
                val name = match.groupValues[3]
                Semester(
                    id = id,
                    schoolYear = schoolYear,
                    name = name,
                    label = "${schoolYear}学年 第${name}学期"
                )
            }.sortedWith(
                compareByDescending<Semester> { it.schoolYear }
                    .thenByDescending { it.name.toIntOrNull() ?: 0 }
                    .thenByDescending { it.id.toIntOrNull() ?: 0 }
            ).toList()

            val detectedCurId = currentSemId.ifBlank {
                allList.firstOrNull()?.id.orEmpty()
            }

            val recentYears = allList.map { it.schoolYear }.distinct().take(2).toSet()
            val filteredList = allList.filter { it.schoolYear in recentYears }

            val finalSemesters = filteredList.map { sem ->
                val isCur = (sem.id == detectedCurId)
                sem.copy(
                    isCurrent = isCur,
                    label = if (isCur) "${sem.label} (当前)" else sem.label
                )
            }

            Pair(detectedCurId, finalSemesters)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Pair(targetSemesterId, emptyList())
        }
    }

    // 提取培养计划
    private suspend fun fetchTeachingPlan(
        session: CqustWebVpnSession,
        baseUrl: String,
        semesterId: String,
        projectId: String = DEFAULT_PROJECT_ID
    ): Map<String, TeachingPlanInfo> {
        val map = mutableMapOf<String, TeachingPlanInfo>()
        return try {
            val body = "setting.forSemester=1&semester.id=$semesterId&project.id=$projectId"
            val resp = session.post("$baseUrl/teachingPlanSearchForStu!courseTable.action", body = body)
            val html = resp.bodyAsText()
            val trRegex = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
            val tdRegex = Regex("""<td[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
            val stripRegex = Regex("""<[^>]+>""")

            for (trMatch in trRegex.findAll(html)) {
                val tds = tdRegex.findAll(trMatch.groupValues[1]).map { stripRegex.replace(it.groupValues[1], "").trim() }.toList()
                if (tds.size >= 8) {
                    val courseCode = tds[2]
                    val category = tds[4]
                    val credit = tds[5]
                    val count = tds[7].toIntOrNull() ?: 0
                    if (courseCode.isNotEmpty()) {
                        map[courseCode] = TeachingPlanInfo(category = category, credit = credit, studentCount = count)
                    }
                }
            }
            map
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            map
        }
    }

    // 解析课表 HTML 正文
    fun parseCourseTableHtml(html: String): List<RawEamsCourse> {
        val scriptCourses = parseTaskActivityScript(html)
        val unarrangedCourses = parseUnarrangedTable(html)
        return scriptCourses + unarrangedCourses
    }

    // 解析 TaskActivity 网格排课脚本
    private fun parseTaskActivityScript(html: String): List<RawEamsCourse> {
        val scriptMatch = Regex("""var\s+table0\s*=\s*new\s+CourseTable[\s\S]*?</script>""").find(html) ?: return emptyList()
        val lines = scriptMatch.value.split('\n')
        var currentActivity: RawActivity? = null
        val rawSlots = mutableListOf<RawSlot>()

        val cleanNameSuffixRegex = Regex("""\([A-Za-z0-9._-]+\)$""")
        val codeRegex = Regex("""\(([^)]+)\)$""")
        val taskActivityRegex = Regex("""new\s+TaskActivity\((.*)\);?""")
        val indexRegex = Regex("""index\s*=\s*(\d+)\s*\*\s*unitCount\s*\+\s*(\d+);""")

        for (rawLine in lines) {
            val line = rawLine.trim()
            val actMatch = taskActivityRegex.find(line)
            if (actMatch != null) {
                val args = parseJsStringArgs(actMatch.groupValues[1])
                if (args.size >= 7) {
                    val teacher = args[1]
                    val rawFullName = args[3]
                    val name = cleanNameSuffixRegex.replace(rawFullName, "").trim().ifBlank { rawFullName }
                    val codeInName = codeRegex.find(rawFullName)?.groupValues?.get(1).orEmpty()
                    val courseCode = codeInName.ifEmpty {
                        codeRegex.find(args[2])?.groupValues?.get(1).orEmpty()
                    }
                    requireBaseCourseCode(courseCode, "理论课:$name")
                    val room = args[5]
                    val weeks = parseWeekBits(args[6])

                    currentActivity = RawActivity(
                        teacher = teacher,
                        name = name,
                        courseCode = courseCode,
                        room = room,
                        weeks = weeks
                    )
                }
                continue
            }

            val idxMatch = indexRegex.find(line)
            if (idxMatch != null && currentActivity != null) {
                rawSlots.add(
                    RawSlot(
                        name = currentActivity.name,
                        courseCode = currentActivity.courseCode,
                        teacher = currentActivity.teacher,
                        position = currentActivity.room,
                        day = idxMatch.groupValues[1].toInt() + 1,
                        section = idxMatch.groupValues[2].toInt() + 1,
                        weeks = currentActivity.weeks
                    )
                )
            }
        }

        return mergeAdjacentSlots(rawSlots)
    }

    // 合并相邻节次为统一课程区间
    private fun mergeAdjacentSlots(rawSlots: List<RawSlot>): List<RawEamsCourse> {
        val result = mutableListOf<RawEamsCourse>()
        val groupedSlots = rawSlots.groupBy {
            "${it.name}_${it.courseCode}_${it.teacher}_${it.position}_${it.day}_${it.weeks.joinToString(",")}"
        }

        for ((_, group) in groupedSlots) {
            val sortedSections = group.map { it.section }.distinct().sorted()
            if (sortedSections.isEmpty()) continue
            val first = group.first()

            var startSec = sortedSections.first()
            var endSec = startSec
            for (i in 1 until sortedSections.size) {
                val s = sortedSections[i]
                if (s == endSec + 1) {
                    endSec = s
                } else {
                    result.add(createCourseFromSlot(first, startSec, endSec))
                    startSec = s
                    endSec = s
                }
            }
            result.add(createCourseFromSlot(first, startSec, endSec))
        }
        return result
    }

    // 从网格节点创建 RawEamsCourse 实例
    private fun createCourseFromSlot(slot: RawSlot, startSec: Int, endSec: Int) = RawEamsCourse(
        name = slot.name,
        courseCode = slot.courseCode,
        teacher = slot.teacher,
        position = slot.position,
        day = slot.day,
        startSection = startSec,
        endSection = endSec,
        weeks = slot.weeks
    )

    // 解析未安排时间任务列表表格
    private fun parseUnarrangedTable(html: String): List<RawEamsCourse> {
        val unarrangedMatch = Regex("""未安排时间任务列表[\s\S]*?<table[^>]*>([\s\S]*?)</table>""", RegexOption.IGNORE_CASE).find(html)
            ?: return emptyList()

        val result = mutableListOf<RawEamsCourse>()
        val trRegex = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
        val tdRegex = Regex("""<td[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
        val stripRegex = Regex("""<[^>]+>""")

        for (trMatch in trRegex.findAll(unarrangedMatch.groupValues[1])) {
            val tds = tdRegex.findAll(trMatch.groupValues[1])
                .map { stripRegex.replace(it.groupValues[1], "").trim() }
                .toList()

            if (tds.size >= 7 && tds[0].toIntOrNull() != null) {
                requireBaseCourseCode(tds[1], "未排课:${tds[2]}")
                val weekText = tds[6]
                result.add(
                    RawEamsCourse(
                        name = tds[2],
                        courseCode = tds[1],
                        credit = tds[3],
                        teacher = tds[5],
                        position = "待定",
                        day = 0,
                        startSection = 0,
                        endSection = 0,
                        weeks = parseWeekRangeText(weekText),
                        remark = "起止周: $weekText"
                    )
                )
            }
        }
        return result
    }

    // 解析周次位串
    private fun parseWeekBits(bits: String): List<Int> {
        val weeks = mutableListOf<Int>()
        for (i in 1 until bits.length) {
            if (bits[i] == '1') weeks.add(i)
        }
        return weeks
    }

    // 解析起止周文本
    internal fun parseWeekRangeText(text: String): List<Int> {
        val result = mutableListOf<Int>()
        val segments = text.split(',', '，')
        for (seg in segments) {
            val clean = seg.trim()
            if (clean.contains('-')) {
                val parts = clean.split('-')
                val start = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, MAX_VALID_WEEK)
                val end = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, MAX_VALID_WEEK)
                if (start != null && end != null && start <= end) {
                    for (w in start..end) result.add(w)
                }
            } else {
                clean.toIntOrNull()?.takeIf { it in 1..MAX_VALID_WEEK }?.let { result.add(it) }
            }
        }
        return result.distinct().sorted()
    }

    // 解析 JS 字符串参数
    private fun parseJsStringArgs(argsStr: String): List<String> {
        val list = mutableListOf<String>()
        val regex = Regex(""""([^"\\]*(?:\\.[^"\\]*)*)"|'([^'\\]*(?:\\.[^'\\]*)*)'""")
        for (m in regex.findAll(argsStr)) {
            val str = m.groupValues[1].ifEmpty { m.groupValues[2] }
            list.add(str.replace("\\\"", "\"").replace("\\'", "'"))
        }
        return list
    }

    private data class TeachingPlanInfo(val category: String, val credit: String, val studentCount: Int)

    private data class RawActivity(
        val teacher: String,
        val name: String,
        val courseCode: String,
        val room: String,
        val weeks: List<Int>
    )

    private data class RawSlot(
        val name: String,
        val courseCode: String,
        val teacher: String,
        val position: String,
        val day: Int,
        val section: Int,
        val weeks: List<Int>
    )
}
