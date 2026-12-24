package top.msfxp.schedule.data.api

import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import top.msfxp.schedule.data.model.GradeFetchResult
import top.msfxp.schedule.data.model.RawGradeItem
import top.msfxp.schedule.data.model.extractBaseCourseCode
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.currentEpochMillis

// 教务课程成绩解析器
object CqustGradeParser {
    private const val JWNEW_HOST = "jwnew.cqust.edu.cn"
    private const val GRADE_BASE_PATH = "/teach/grade/course/person"

    private val THEAD_REGEX = Regex("""<thead[^>]*>([\s\S]*?)</thead>""", RegexOption.IGNORE_CASE)
    private val TBODY_REGEX = Regex("""<tbody[^>]*>([\s\S]*?)</tbody>""", RegexOption.IGNORE_CASE)
    private val TH_REGEX = Regex("""<th[^>]*>([\s\S]*?)</th>""", RegexOption.IGNORE_CASE)
    private val TR_REGEX = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
    private val TD_REGEX = Regex("""<td[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
    private val GRADE_ID_REGEX = Regex("""value=["'](\d+)["']""", RegexOption.IGNORE_CASE)
    private val ANCHOR_REGEX = Regex("""<a\b[^>]*>[\s\S]*?</a>""", RegexOption.IGNORE_CASE)
    private val TAG_REGEX = Regex("""<[^>]+>""")

    // 抓取并解析指定学期及全部培养项目的课程成绩
    suspend fun fetchAndParse(
        session: CqustWebVpnSession,
        semesterId: String,
        projectIds: List<String> = listOf("1")
    ): GradeFetchResult {
        if (semesterId.isBlank()) {
            return GradeFetchResult(success = true, items = emptyList())
        }
        val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")
        val targetProjects = projectIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("1") }
        val primaryProjectId = targetProjects.first()

        return try {
            val allItems = mutableListOf<RawGradeItem>()
            var hasSwitchedProject = false

            try {
                for (projectId in targetProjects) {
                    val switchId = if (targetProjects.size > 1) projectId else null
                    if (switchId != null) hasSwitchedProject = true
                    val res = fetchSingleProject(session, semesterId, switchId)
                    if (res.isSessionExpired) return res
                    allItems.addAll(res.items)
                }
            } finally {
                if (hasSwitchedProject && targetProjects.last() != primaryProjectId && currentCoroutineContext().isActive) {
                    try {
                        session.getFollowingRedirects("$baseUrl$GRADE_BASE_PATH!index.action?projectId=$primaryProjectId")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }

            GradeFetchResult(success = true, items = deduplicateGrades(allItems))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("GradeParser", "fetchAndParse failed", e)
            GradeFetchResult(success = false, errorMessage = "课程成绩获取失败，请稍后重试")
        }
    }

    // 拉取单个项目指定学期的课程成绩（switchProjectId 非空时先切换项目会话）
    suspend fun fetchSingleProject(
        session: CqustWebVpnSession,
        semesterId: String,
        switchProjectId: String? = null
    ): GradeFetchResult {
        if (semesterId.isBlank()) {
            return GradeFetchResult(success = true, items = emptyList())
        }
        val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")
        return try {
            if (!switchProjectId.isNullOrBlank()) {
                session.getFollowingRedirects("$baseUrl$GRADE_BASE_PATH!index.action?projectId=$switchProjectId")
                session.getFollowingRedirects("$baseUrl$GRADE_BASE_PATH!innerIndex.action?projectId=$switchProjectId")
            }
            val html = fetchSemesterGradeHtml(session, baseUrl, semesterId)
            if (isSessionExpired(html)) {
                AppLogger.w("GradeParser", "fetchSingleProject session expired (semesterId=$semesterId, htmlLen=${html.length})")
                return GradeFetchResult(success = false, errorMessage = "教务登录已失效，请重新登录", isSessionExpired = true)
            }
            if (html.contains("FreeMarker template error", ignoreCase = true)) {
                AppLogger.w("GradeParser", "fetchSingleProject FreeMarker template error (semesterId=$semesterId)")
                return GradeFetchResult(success = true, items = emptyList())
            }
            if (!html.contains("gridtable", ignoreCase = true) && !html.contains("课程代码")) {
                AppLogger.w("GradeParser", "fetchSingleProject unexpected html without grade table (semesterId=$semesterId, htmlLen=${html.length})")
            }
            GradeFetchResult(success = true, items = parseGradeTableHtml(html))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("GradeParser", "fetchSingleProject failed", e)
            GradeFetchResult(success = false, errorMessage = "课程成绩获取失败，请稍后重试")
        }
    }

    // 合并并去重多项目课程成绩
    internal fun mergeGradeItems(items: List<RawGradeItem>): List<RawGradeItem> = deduplicateGrades(items)

    // 拉取指定学期的成绩列表 HTML 片段
    private suspend fun fetchSemesterGradeHtml(
        session: CqustWebVpnSession,
        baseUrl: String,
        semesterId: String
    ): String {
        val referer = "$baseUrl$GRADE_BASE_PATH!innerIndex.action"
        val url = "$baseUrl$GRADE_BASE_PATH!search.action?semesterId=$semesterId&projectType=&_=${currentEpochMillis()}"
        return session.get(
            url = url,
            referer = referer,
            isAjax = true,
            headers = mapOf("Accept" to "text/html, */*; q=0.01")
        ).bodyAsText()
    }

    // 解析成绩列表 HTML 表格（动态表头映射，兼容补考列与转换课程）
    fun parseGradeTableHtml(html: String): List<RawGradeItem> {
        if (!html.contains("gridtable", ignoreCase = true) && !html.contains("课程代码")) {
            return emptyList()
        }

        // 定位包含“课程代码”的成绩表（兼容 historyCourseGrade 页面里前置的 GPA 汇总表）
        val gradeTableHtml = extractGradeListTableHtml(html) ?: html
        val columnIndex = parseColumnIndices(gradeTableHtml)
        val bodyHtml = TBODY_REGEX.find(gradeTableHtml)?.groupValues?.get(1) ?: gradeTableHtml

        val items = mutableListOf<RawGradeItem>()
        for (trMatch in TR_REGEX.findAll(bodyHtml)) {
            val rowHtml = trMatch.groupValues[1]
            if (rowHtml.contains("<th", ignoreCase = true)) continue
            val rawCells = TD_REGEX.findAll(rowHtml).map { it.groupValues[1] }.toList()
            if (rawCells.size < 6) continue

            val courseCode = cellText(rawCells, columnIndex.courseCode)
            val lessonNo = cellText(rawCells, columnIndex.lessonNo)
            val courseName = cellText(rawCells, columnIndex.courseName)
            val effectiveCode = courseCode.ifBlank { extractBaseCourseCode(lessonNo) }
            if (effectiveCode.isBlank() || courseName.isBlank()) continue

            val remoteGradeId = rawCells.firstOrNull()
                ?.let { GRADE_ID_REGEX.find(it)?.groupValues?.get(1) }
                .orEmpty()

            items.add(
                RawGradeItem(
                    remoteGradeId = remoteGradeId,
                    termLabel = cellText(rawCells, columnIndex.termLabel),
                    courseCode = effectiveCode,
                    lessonNo = lessonNo,
                    courseName = courseName,
                    category = cellText(rawCells, columnIndex.category),
                    credit = cellText(rawCells, columnIndex.credit),
                    usualScore = cellTextWithoutLinks(rawCells, columnIndex.usualScore),
                    finalExamScore = cellTextWithoutLinks(rawCells, columnIndex.finalExamScore),
                    overallScore = cellTextWithoutLinks(rawCells, columnIndex.overallScore),
                    makeupScore = cellTextWithoutLinks(rawCells, columnIndex.makeupScore),
                    finalScore = cellTextWithoutLinks(rawCells, columnIndex.finalScore),
                    gpa = cellTextWithoutLinks(rawCells, columnIndex.gpa)
                )
            )
        }
        return items
    }

    // 选取包含“课程代码”表头的目标成绩表
    private fun extractGradeListTableHtml(html: String): String? {
        val tableRegex = Regex("""<table[^>]*class=["'][^"']*gridtable[^"']*["'][^>]*>([\s\S]*?)</table>""", RegexOption.IGNORE_CASE)
        return tableRegex.findAll(html)
            .map { it.groupValues[1] }
            .firstOrNull { it.contains("课程代码") && it.contains("课程名称") }
    }

    // 按表头名称动态定位列下标，缺失表头时使用标准 12 列下标兜底
    private fun parseColumnIndices(tableHtml: String): GradeColumnIndex {
        val theadHtml = THEAD_REGEX.find(tableHtml)?.groupValues?.get(1)
        val headers = theadHtml?.let { thead ->
            TH_REGEX.findAll(thead).map { cleanText(it.groupValues[1]) }.toList()
        }.orEmpty()

        if (headers.isEmpty()) return GradeColumnIndex()

        fun findCol(vararg keywords: String): Int =
            headers.indexOfFirst { header -> keywords.any { header.contains(it) } }

        return GradeColumnIndex(
            termLabel = findCol("学年学期").takeIf { it >= 0 } ?: 1,
            courseCode = findCol("课程代码").takeIf { it >= 0 } ?: 2,
            lessonNo = findCol("课程序号").takeIf { it >= 0 } ?: 3,
            courseName = findCol("课程名称").takeIf { it >= 0 } ?: 4,
            category = findCol("课程类别").takeIf { it >= 0 } ?: 5,
            credit = findCol("学分").takeIf { it >= 0 } ?: 6,
            usualScore = findCol("平时成绩", "平时").takeIf { it >= 0 } ?: 7,
            finalExamScore = findCol("期末成绩", "期末").takeIf { it >= 0 } ?: 8,
            overallScore = findCol("总评成绩", "总评").takeIf { it >= 0 } ?: 9,
            makeupScore = findCol("补考成绩", "补考"),
            finalScore = findCol("最终成绩", "最终").takeIf { it >= 0 } ?: 10,
            gpa = findCol("绩点").takeIf { it >= 0 } ?: 11
        )
    }

    // 多项目合并去重
    private fun deduplicateGrades(items: List<RawGradeItem>): List<RawGradeItem> {
        return items.distinctBy { item ->
            item.remoteGradeId.ifBlank {
                "${item.termLabel}|${item.courseCode}|${item.lessonNo}|${item.courseName}"
            }
        }
    }

    private fun cellText(cells: List<String>, index: Int): String {
        if (index < 0 || index >= cells.size) return ""
        return cleanText(cells[index])
    }

    // 剥离“查看详细”链接后再清洗成绩单元格文本
    private fun cellTextWithoutLinks(cells: List<String>, index: Int): String {
        if (index < 0 || index >= cells.size) return ""
        val withoutLinks = ANCHOR_REGEX.replace(cells[index], "")
        return cleanText(withoutLinks)
    }

    private fun cleanText(html: String): String {
        return decodeEntities(TAG_REGEX.replace(html, ""))
            .replace(Regex("""[\r\n\t\u00a0]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun decodeEntities(text: String): String = text
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'")
        .replace("&amp;", "&", ignoreCase = true)

    private fun isSessionExpired(html: String): Boolean {
        if (html.isBlank()) return true
        return html.contains("loginForm") ||
            html.contains("cqustadminweb=1") ||
            html.contains("authserver/login")
    }

    private data class GradeColumnIndex(
        val termLabel: Int = 1,
        val courseCode: Int = 2,
        val lessonNo: Int = 3,
        val courseName: Int = 4,
        val category: Int = 5,
        val credit: Int = 6,
        val usualScore: Int = 7,
        val finalExamScore: Int = 8,
        val overallScore: Int = 9,
        val makeupScore: Int = -1,
        val finalScore: Int = 10,
        val gpa: Int = 11
    )
}
