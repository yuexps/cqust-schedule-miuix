package top.msfxp.schedule.data.api

import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.datetime.LocalDate
import top.msfxp.schedule.data.model.EXAM_TYPE_DEFAULT
import top.msfxp.schedule.data.model.ExamFetchResult
import top.msfxp.schedule.data.model.RawExamItem
import top.msfxp.schedule.data.model.requireBaseCourseCode
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.currentEpochMillis

// 教务考试信息解析器
object CqustExamParser {
    private const val JWNEW_HOST = "jwnew.cqust.edu.cn"
    private const val EXAM_PATH = "/stdExamTable!examTable.action"

    private val WEEKDAY_MAP = mapOf(
        "一" to 1, "二" to 2, "三" to 3, "四" to 4,
        "五" to 5, "六" to 6, "日" to 7, "天" to 7
    )
    private val ARRANGE_REGEX = Regex(
        """第\s*(\d+)\s*周\s*星期\s*([一二三四五六日天])\s*(\d{1,2})\s*[:：]\s*(\d{2})\s*[-~—至]\s*(\d{1,2})\s*[:：]\s*(\d{2})"""
    )
    private val ROW_REGEX = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
    private val CELL_REGEX = Regex("""<td[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
    private val TABLE_REGEX = Regex(
        """<table[^>]*class=["'][^"']*formTable[^"']*["'][^>]*>([\s\S]*?)</table>""",
        RegexOption.IGNORE_CASE
    )
    private val TOOLBAR_REGEX = Regex("""bg\.ui\.toolbar\([^,]+,\s*['"]([^'"]+)['"]\s*\)""")
    private val BREAK_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val TAG_REGEX = Regex("""<[^>]+>""")

    // 抓取并解析指定学期及全部培养项目的考试安排
    suspend fun fetchAndParse(
        session: CqustWebVpnSession,
        semesterId: String? = null,
        projectIds: List<String> = listOf("1")
    ): ExamFetchResult {
        val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")
        val targetProjects = projectIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("1") }
        val primaryProjectId = targetProjects.first()

        return try {
            val allItems = mutableListOf<RawExamItem>()
            var hasSwitchedProject = false
            var lastError: String? = null
            var anySucceeded = false

            try {
                for (projectId in targetProjects) {
                    val switchId = if (targetProjects.size > 1) projectId else null
                    if (switchId != null) hasSwitchedProject = true
                    val res = fetchSingleProject(session, semesterId, switchId)
                    if (res.isSessionExpired) return res
                    if (!res.success) {
                        lastError = res.errorMessage
                        continue
                    }
                    anySucceeded = true
                    allItems.addAll(res.items)
                }
            } finally {
                if (hasSwitchedProject && targetProjects.last() != primaryProjectId && currentCoroutineContext().isActive) {
                    try {
                        session.getFollowingRedirects("$baseUrl/stdExamTable!index.action?projectId=$primaryProjectId")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }

            if (!anySucceeded && lastError != null) {
                return ExamFetchResult(success = false, errorMessage = lastError)
            }
            ExamFetchResult(success = true, items = sortAndDeduplicate(allItems))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("ExamParser", "fetchAndParse failed", e)
            ExamFetchResult(success = false, errorMessage = "考试信息获取失败，请稍后重试")
        }
    }

    // 拉取单个项目指定学期的考试安排（switchProjectId 非空时先切换项目会话）
    suspend fun fetchSingleProject(
        session: CqustWebVpnSession,
        semesterId: String? = null,
        switchProjectId: String? = null
    ): ExamFetchResult {
        val baseUrl = session.eamsBaseUrl ?: CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")
        return try {
            if (!switchProjectId.isNullOrBlank()) {
                session.getFollowingRedirects("$baseUrl/stdExamTable!index.action?projectId=$switchProjectId")
                session.getFollowingRedirects("$baseUrl/stdExamTable!innerIndex.action?projectId=$switchProjectId")
            }
            val html = fetchExamTableHtml(session, baseUrl, semesterId)
            if (isSessionExpired(html)) {
                AppLogger.w("ExamParser", "fetchSingleProject session expired (semesterId=${semesterId.orEmpty()}, htmlLen=${html.length})")
                return ExamFetchResult(success = false, errorMessage = "教务登录已失效，请重新登录", isSessionExpired = true)
            }
            if (isEmptyExamPage(html)) {
                return ExamFetchResult(success = true, items = emptyList())
            }
            if (!html.contains("formTable", ignoreCase = true)) {
                AppLogger.w("ExamParser", "fetchSingleProject unexpected html without formTable (semesterId=${semesterId.orEmpty()}, htmlLen=${html.length})")
                return ExamFetchResult(success = false, errorMessage = "考试页面结构异常")
            }
            ExamFetchResult(success = true, items = parseExamHtml(html))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("ExamParser", "fetchSingleProject failed", e)
            ExamFetchResult(success = false, errorMessage = "考试信息获取失败，请稍后重试")
        }
    }

    // 合并并去重多项目考试条目
    internal fun mergeExamItems(items: List<RawExamItem>): List<RawExamItem> = sortAndDeduplicate(items)

    // 拉取单个项目指定学期的考试表 HTML
    private suspend fun fetchExamTableHtml(
        session: CqustWebVpnSession,
        baseUrl: String,
        semesterId: String?
    ): String {
        val referer = "$baseUrl$EXAM_PATH"
        val semesterQuery = semesterId?.takeIf { it.isNotBlank() }?.let { "&semester.id=$it" }.orEmpty()
        val url = "$baseUrl$EXAM_PATH?vpn-12-o1-$JWNEW_HOST$semesterQuery&_=${currentEpochMillis()}"
        return session.get(
            url = url,
            referer = referer,
            isAjax = true,
            headers = mapOf("Accept" to "text/html, */*; q=0.01")
        ).bodyAsText()
    }

    // 判断响应是否为无应考记录空态页
    internal fun isEmptyExamPage(html: String): Boolean {
        if (html.contains("formTable", ignoreCase = true)) return false
        return html.contains("没有应考记录") || html.contains("没有考试") || html.contains("暂无考试")
    }

    // 按稳定键去重并按标考优先、日期时间升序排序
    private fun sortAndDeduplicate(items: List<RawExamItem>): List<RawExamItem> {
        return items
            .distinctBy { item ->
                val baseCode = item.courseCode.substringBefore('.').trim()
                if (item.isScheduled) {
                    "${item.examType}|$baseCode|${item.examDate}|${item.startTime}"
                } else {
                    "${item.examType}|$baseCode|${item.remark}"
                }
            }
            .sortedWith(
                compareBy(
                    { if (it.isScheduled) 0 else 1 },
                    { it.examDate.orEmpty() },
                    { it.startTime.orEmpty() },
                    { it.examType },
                    { it.sequence }
                )
            )
    }

    // 按“工具栏 + 表格”多段解析考试 HTML（如期末考试、已完成考试等独立批次）
    fun parseExamHtml(html: String): List<RawExamItem> {
        val toolbars = TOOLBAR_REGEX.findAll(html).toList()
        val tables = TABLE_REGEX.findAll(html).toList()
        if (tables.isEmpty()) {
            val fallbackType = toolbars.firstOrNull()?.groupValues?.get(1)?.trim().orEmpty()
                .ifBlank { EXAM_TYPE_DEFAULT }
            return parseRowsInHtml(html, fallbackType)
        }

        val items = mutableListOf<RawExamItem>()
        for (tableMatch in tables) {
            val tableStart = tableMatch.range.first
            val examType = toolbars
                .lastOrNull { it.range.last < tableStart }
                ?.groupValues?.get(1)?.trim().orEmpty()
                .ifBlank { EXAM_TYPE_DEFAULT }
            items.addAll(parseRowsInHtml(tableMatch.groupValues[1], examType))
        }
        return items.sortedWith(
            compareBy(
                { if (it.isScheduled) 0 else 1 },
                { it.examDate.orEmpty() },
                { it.startTime.orEmpty() },
                { it.examType },
                { it.sequence }
            )
        )
    }

    // 解析单张考试表格内的全部有效行
    private fun parseRowsInHtml(tableHtml: String, examType: String): List<RawExamItem> {
        return ROW_REGEX.findAll(tableHtml)
            .mapNotNull { parseRow(it.groupValues[1], examType) }
            .toList()
    }

    // 解析单行考试记录
    private fun parseRow(rowHtml: String, examType: String): RawExamItem? {
        val cells = CELL_REGEX.findAll(rowHtml).map { cleanCellText(it.groupValues[1]) }.toList()
        if (cells.isEmpty()) return null
        val sequence = cells[0].toIntOrNull() ?: return null
        if (cells.size < 4) return null
        requireBaseCourseCode(cells[1], "考试:${cells[2].ifBlank { "#$sequence" }}")

        val base = RawExamItem(
            sequence = sequence,
            courseCode = cells[1],
            courseName = cells[2],
            examType = examType
        )
        // 非标行：考试日期至其它说明合并为单个单元格
        if (cells.size < 9) {
            val remark = cells.getOrElse(3) { "" }
            return base.copy(remark = remark, arrangeText = remark)
        }
        return base.copy(
            examDate = normalizeDate(cells[3]),
            position = cells[5].ifBlank { null },
            seatNo = cells[6].ifBlank { null },
            status = cells[7].ifBlank { null },
            remark = cells[8],
            arrangeText = cells[4]
        ).withArrange(cells[4])
    }

    // 解析考试安排中的周次与起止时间
    private fun RawExamItem.withArrange(arrangeText: String): RawExamItem {
        val match = ARRANGE_REGEX.find(arrangeText) ?: return this
        val startHour = match.groupValues[3].toInt().toString().padStart(2, '0')
        val endHour = match.groupValues[5].toInt().toString().padStart(2, '0')
        return copy(
            week = match.groupValues[1].toIntOrNull(),
            weekday = WEEKDAY_MAP[match.groupValues[2]],
            startTime = "$startHour:${match.groupValues[4]}",
            endTime = "$endHour:${match.groupValues[6]}"
        )
    }

    // 校验并规范化考试日期
    private fun normalizeDate(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val date = runCatching { LocalDate.parse(text) }.getOrNull()
        return date?.toString()
    }

    // 清洗单元格文本，保留换行
    private fun cleanCellText(cellHtml: String): String {
        val withBreaks = BREAK_REGEX.replace(cellHtml, "\n")
        return decodeEntities(TAG_REGEX.replace(withBreaks, ""))
            .replace("\r\n", "\n")
            .lines()
            .map { it.replace(Regex("""[ \t\u00a0]+"""), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    // 解码常见 HTML 实体
    private fun decodeEntities(text: String): String = text
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'")
        .replace("&amp;", "&", ignoreCase = true)

    // 判断教务会话是否失效
    private fun isSessionExpired(html: String): Boolean {
        if (html.isBlank()) return true
        return html.contains("loginForm") ||
            html.contains("cqustadminweb=1") ||
            html.contains("authserver/login")
    }
}
