package top.msfxp.schedule.data.api

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.encodeURLParameter
import io.ktor.http.hostWithPortIfSpecified
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import top.msfxp.schedule.data.model.requireBaseCourseCode
import top.msfxp.schedule.util.AppLogger

// 原始实践实验排课条目模型
data class RawPracticalItem(
    val courseCode: String = "",
    val name: String,
    val projectName: String,
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int>,
    val location: String,
    val teacher: String,
    val studentCount: Int = 0
)

// 实践学年学期模型
data class PracticalSemesterInfo(
    val yearTerm: String,
    val schoolYear: String,
    val name: String,
    val isCurrent: Boolean
)

// 实践课表初始化上下文
data class PracticalSessionContext(
    val actualBase: String,
    val bookResultUrl: String,
    val initHtml: String,
    val detectedCurrentTerm: String?,
    val currentWeek: Int?,
    val courseCodeMap: Map<String, String>
)

// 实践课表抓取结果
data class PracticalFetchResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val yearTerm: String? = null,
    val defaultYearTerm: String? = null,
    val currentWeek: Int? = null,
    val items: List<RawPracticalItem> = emptyList()
)

// 实践课表解析器
object CqustPracticalParser {
    private const val SJJX_HOST = "sjjx.cqust.edu.cn"
    private const val MAX_PRACTICAL_PAGES = 30
    private const val MAX_VALID_WEEK = 30

    private val WEEKDAY_MAP = mapOf(
        '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '日' to 7, '天' to 7
    )
    private val TIME_REGEX = Regex("""([\d,\-~—至]+)\s*周\s*(?:星期|周)\s*([一二三四五六日天])\s*(中午)?\s*第?\s*(\d+)\s*[-~—至]\s*(?:中午)?\s*第?\s*(\d+)\s*节""")
    private val RANGE_REGEX = Regex("""^(\d+)\s*[-~至—]\s*(\d+)$""")
    private val CURRENT_WEEK_REGEX = Regex("""第\s*(\d+)\s*教学周""")

    // 完成实践系统单点登录并拉取初始页元数据
    suspend fun initSession(session: CqustWebVpnSession): Result<PracticalSessionContext> {
        return try {
            val sjjxVpnBase = CqustVpnCrypto.buildVpnUrl("http", SJJX_HOST, "")

            val ssoEntryUrl = "$sjjxVpnBase/cqust_sso"
            val (actualSsoUrl, ssoResp) = session.getFollowingRedirects(ssoEntryUrl)
            if (ssoResp.status != HttpStatusCode.OK) {
                AppLogger.w("PracticalParser", "initSession SSO failed: HTTP ${ssoResp.status.value}")
                return Result.failure(Exception("实践系统登录失败(HTTP ${ssoResp.status.value})"))
            }

            val actualBase = if (actualSsoUrl.contains("web.cqust.edu.cn")) {
                sjjxVpnBase
            } else {
                try {
                    val parsed = Url(actualSsoUrl)
                    "${parsed.protocol.name}://${parsed.hostWithPortIfSpecified}"
                } catch (_: Exception) {
                    sjjxVpnBase
                }
            }
            session.sjjxBaseUrl = actualBase

            val ssoHtml = ssoResp.bodyAsText()
            val jsLocationMatch = Regex("""(?:self|window)\.location\s*=\s*['"]([^'"]+)['"]""").find(ssoHtml)
                ?: run {
                    AppLogger.w("PracticalParser", "initSession SSO redirect missing (status=${ssoResp.status.value}, htmlLen=${ssoHtml.length})")
                    return Result.failure(Exception("实践系统登录跳转失败"))
                }

            val step2Url = resolveSjjxUrl(session, actualBase, actualSsoUrl, jsLocationMatch.groupValues[1])
            val (step2ActualUrl, step2Resp) = session.getFollowingRedirects(step2Url, referer = actualSsoUrl)

            val step2Html = step2Resp.bodyAsText()
            val step3Match = Regex("""(?:self|window)\.location\s*=\s*['"]([^'"]+)['"]""").find(step2Html)
            val finalLoginUrl = if (step3Match != null && !step3Match.groupValues[1].contains("skin=")) {
                resolveSjjxUrl(session, actualBase, step2ActualUrl, step3Match.groupValues[1])
            } else {
                "$actualBase/StuExpbook/login.jsp"
            }
            session.getFollowingRedirects(finalLoginUrl, referer = step2ActualUrl)

            val bookResultUrl = "$actualBase/StuExpbook/teach/bookResult.jsp"
            val (_, initResp) = session.getFollowingRedirects(bookResultUrl, referer = finalLoginUrl)
            val initHtml = initResp.bodyAsText()
            val (detectedCurrentTerm, _) = extractSemesters(initHtml)

            Result.success(
                PracticalSessionContext(
                    actualBase = actualBase,
                    bookResultUrl = bookResultUrl,
                    initHtml = initHtml,
                    detectedCurrentTerm = detectedCurrentTerm,
                    currentWeek = extractCurrentWeek(initHtml),
                    courseCodeMap = extractCourseCodeMap(initHtml)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("PracticalParser", "initSession failed", e)
            Result.failure(Exception("实践课表初始化失败，请稍后重试", e))
        }
    }

    // 基于已初始化的实践会话抓取并解析指定学期课表（默认学期直接复用首页）
    suspend fun fetchPages(
        context: PracticalSessionContext,
        session: CqustWebVpnSession,
        targetYearTerm: String? = null
    ): PracticalFetchResult {
        return try {
            val activeYearTerm = targetYearTerm?.ifBlank { null } ?: context.detectedCurrentTerm.orEmpty()
            if (activeYearTerm.isBlank()) {
                AppLogger.w("PracticalParser", "fetchPages skipped: blank yearTerm")
                return PracticalFetchResult(
                    success = false,
                    errorMessage = "未能识别实践课学期",
                    defaultYearTerm = context.detectedCurrentTerm,
                    currentWeek = context.currentWeek
                )
            }

            val rawRows = mutableListOf<List<String>>()
            val reusedInit = canReuseInitPage(context, activeYearTerm)
            AppLogger.d("PracticalParser", "Fetch pages term=$activeYearTerm, reusedInit=$reusedInit, currentWeek=${context.currentWeek}")
            val firstPageHtml = if (reusedInit) {
                context.initHtml
            } else {
                val firstPageBody = "currYearterm=${activeYearTerm.encodeURLParameter()}&currTeachCourseCode=%25&currWeek=%25&page=1"
                session.post(
                    url = context.bookResultUrl,
                    body = firstPageBody,
                    referer = context.bookResultUrl
                ).bodyAsText()
            }

            val (totalCount, pageSize) = extractPageInfo(firstPageHtml)
            extractTableRows(firstPageHtml, rawRows)

            if (totalCount > pageSize && pageSize > 0) {
                val totalPages = ((totalCount + pageSize - 1) / pageSize).coerceAtMost(MAX_PRACTICAL_PAGES)
                coroutineScope {
                    val deferredPages = (2..totalPages).map { page ->
                        async {
                            val postBody = "currYearterm=${activeYearTerm.encodeURLParameter()}&currTeachCourseCode=%25&currWeek=%25&page=$page"
                            session.post(
                                url = context.bookResultUrl,
                                body = postBody,
                                referer = context.bookResultUrl
                            ).bodyAsText()
                        }
                    }.awaitAll()
                    for (pageHtml in deferredPages) {
                        extractTableRows(pageHtml, rawRows)
                    }
                }
            }

            val finalCodeMap = extractCourseCodeMap(firstPageHtml).ifEmpty { context.courseCodeMap }
            val items = parseRowsToItems(rawRows, finalCodeMap)
            PracticalFetchResult(
                success = true,
                yearTerm = activeYearTerm,
                defaultYearTerm = context.detectedCurrentTerm,
                currentWeek = context.currentWeek,
                items = items
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("PracticalParser", "fetchPages failed", e)
            PracticalFetchResult(
                success = false,
                errorMessage = "实践课表获取失败，请稍后重试",
                defaultYearTerm = context.detectedCurrentTerm,
                currentWeek = context.currentWeek
            )
        }
    }

    // 获取并解析实践教学课表
    suspend fun fetchAndParse(
        session: CqustWebVpnSession,
        studentId: String,
        targetYearTerm: String? = null
    ): PracticalFetchResult {
        val initResult = initSession(session)
        if (initResult.isFailure) {
            return PracticalFetchResult(
                success = false,
                errorMessage = initResult.exceptionOrNull()?.message ?: "实践课表初始化失败"
            )
        }
        return fetchPages(initResult.getOrThrow(), session, targetYearTerm)
    }

    // 判断初始页 HTML 是否可直接复用为目标学期第 1 页
    internal fun canReuseInitPage(context: PracticalSessionContext, activeYearTerm: String): Boolean {
        if (activeYearTerm.isBlank() || activeYearTerm != context.detectedCurrentTerm) return false
        val html = context.initHtml
        if (!html.contains("createPageBar(")) return false
        return !html.contains("loginForm", ignoreCase = true) && !html.contains("authserver/login", ignoreCase = true)
    }

    // 提取实践页左侧栏当前教学周（仅接受 1..30 有效范围）
    internal fun extractCurrentWeek(html: String): Int? {
        val week = CURRENT_WEEK_REGEX.find(html)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        return week.takeIf { it in 1..MAX_VALID_WEEK }
    }

    // 兼容 WebVPN 路径前缀的实践系统相对地址解析
    private fun resolveSjjxUrl(
        session: CqustWebVpnSession,
        actualBase: String,
        currentUrl: String,
        targetPath: String
    ): String {
        if (targetPath.startsWith("http://") || targetPath.startsWith("https://")) {
            return targetPath
        }
        if (targetPath.startsWith("/") && !targetPath.startsWith("/http/") && !targetPath.startsWith("/https/")) {
            return "$actualBase$targetPath"
        }
        return session.resolveUrl(currentUrl, targetPath)
    }

    // 从页面提取实践学期列表与当前选中学期
    fun extractSemesters(html: String): Pair<String?, List<PracticalSemesterInfo>> {
        val selectMatch = Regex("""<select[^>]*name=["']?currYearterm["']?[^>]*>([\s\S]*?)</select>""", RegexOption.IGNORE_CASE).find(html)
            ?: return Pair(null, emptyList())
        val selectContent = selectMatch.groupValues[1]

        val optionRegex = Regex("""<option\s+([^>]*?)>([^<]*)</option>""", RegexOption.IGNORE_CASE)
        val list = mutableListOf<PracticalSemesterInfo>()
        var currentTerm: String? = null

        for (m in optionRegex.findAll(selectContent)) {
            val attrs = m.groupValues[1]
            val valueMatch = Regex("""value=["']?([^"'\s>]+)""", RegexOption.IGNORE_CASE).find(attrs)
            val value = valueMatch?.groupValues?.get(1)?.trim().orEmpty()
            if (value.isBlank()) continue

            val isSelected = attrs.contains("selected", ignoreCase = true)
            if (isSelected) {
                currentTerm = value
            }

            val parts = value.split('-')
            val (schoolYear, termName) = if (parts.size >= 3) {
                "${parts[0]}-${parts[1]}" to parts[2]
            } else {
                value to ""
            }

            list.add(
                PracticalSemesterInfo(
                    yearTerm = value,
                    schoolYear = schoolYear,
                    name = termName,
                    isCurrent = isSelected
                )
            )
        }

        if (currentTerm == null) {
            currentTerm = list.firstOrNull()?.yearTerm
        }

        return Pair(currentTerm, list)
    }

    // 从页面提取课程代码与课程名称的映射字典
    fun extractCourseCodeMap(html: String): Map<String, String> {
        val selectMatch = Regex("""<select[^>]*name=["']?currTeachCourseCode["']?[^>]*>([\s\S]*?)</select>""", RegexOption.IGNORE_CASE).find(html)
            ?: return emptyMap()
        val selectContent = selectMatch.groupValues[1]
        val optionRegex = Regex("""<option\s+[^>]*value=["']?([^"'\s>]+)["']?[^>]*>([^<]*)</option>""", RegexOption.IGNORE_CASE)

        val map = mutableMapOf<String, String>()
        for (m in optionRegex.findAll(selectContent)) {
            val code = m.groupValues[1].trim()
            val text = m.groupValues[2].trim()
            if (code.isBlank() || code == "%") continue

            val courseName = if (text.contains("-")) {
                text.substringAfter("-").trim()
            } else {
                text
            }
            if (courseName.isNotBlank()) {
                map[courseName] = code
                val stripped = courseName.replace(Regex("""^[（(].*?[）)]"""), "").trim()
                if (stripped.isNotBlank() && stripped != courseName) {
                    if (!map.containsKey(stripped)) map[stripped] = code
                }
            }
        }
        return map
    }

    // 提取分页栏总条数与单页数量
    private fun extractPageInfo(html: String): Pair<Int, Int> {
        val match = Regex("""createPageBar\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""").find(html)
        return if (match != null) {
            val total = match.groupValues[1].toIntOrNull() ?: 0
            val size = match.groupValues[2].toIntOrNull() ?: 10
            total to size
        } else {
            0 to 10
        }
    }

    // 从 HTML 表格中提取 12 列的数据行
    private fun extractTableRows(html: String, output: MutableList<List<String>>) {
        val trRegex = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
        val tdRegex = Regex("""<td[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
        val tagStrip = Regex("""<[^>]+>""")

        for (tr in trRegex.findAll(html)) {
            val content = tr.groupValues[1]
            if (content.contains("<th", ignoreCase = true)) continue
            val cells = tdRegex.findAll(content).map {
                tagStrip.replace(it.groupValues[1], "")
                    .replace("&nbsp;", " ")
                    .trim()
            }.toList()
            if (cells.size >= 10 && cells[0].isNotEmpty() && cells[0] != "课程名称") {
                output.add(cells)
            }
        }
    }

    // 将解析出的表格行转换为原始排课模型
    private fun parseRowsToItems(
        rows: List<List<String>>,
        courseCodeMap: Map<String, String> = emptyMap()
    ): List<RawPracticalItem> {
        val list = mutableListOf<RawPracticalItem>()
        for (r in rows) {
            val courseName = r[0]
            val projectName = r[1]
            val timeText = r[2]
            val position = r[3]
            val teacher = r[4]
            val selectedCount = r.getOrNull(9)?.toIntOrNull() ?: 0

            val parsedTime = parseTimeText(timeText) ?: continue
            val code = courseCodeMap[courseName]
                ?: courseCodeMap[courseName.replace(Regex("""^[（(].*?[）)]"""), "").trim()]
                ?: ""
            requireBaseCourseCode(code, "实践课:$courseName")

            list.add(
                RawPracticalItem(
                    courseCode = code,
                    name = courseName,
                    projectName = projectName,
                    day = parsedTime.day,
                    startSection = parsedTime.startSection,
                    endSection = parsedTime.endSection,
                    weeks = parsedTime.weeks,
                    location = position,
                    teacher = teacher,
                    studentCount = selectedCount
                )
            )
        }
        return list
    }

    private data class ParsedTime(
        val day: Int,
        val startSection: Int,
        val endSection: Int,
        val weeks: List<Int>
    )

    // 解析上课时间文本
    private fun parseTimeText(text: String): ParsedTime? {
        val match = TIME_REGEX.find(text) ?: return null
        val weeksStr = match.groupValues[1]
        val dayChar = match.groupValues[2].firstOrNull() ?: return null
        val isNonStandard = match.groupValues[3].isNotBlank() || match.value.contains("中午")
        val startSec = match.groupValues[4].toIntOrNull() ?: return null
        val endSec = match.groupValues[5].toIntOrNull() ?: return null

        val day = WEEKDAY_MAP[dayChar] ?: return null
        val weeks = parseWeeksList(weeksStr)
        if (weeks.isEmpty()) return null

        // 非标准作息节次以负数编号与原文节次对应
        val startSection = if (isNonStandard) -startSec else startSec
        val endSection = if (isNonStandard) -endSec else endSec
        return ParsedTime(day, startSection, endSection, weeks)
    }

    // 解析周次片段列表
    internal fun parseWeeksList(raw: String): List<Int> {
        val list = mutableListOf<Int>()
        val parts = raw.split(',', '，', '、')
        for (p in parts) {
            val trimmed = p.trim()
            val rangeMatch = RANGE_REGEX.find(trimmed)
            if (rangeMatch != null) {
                val s = rangeMatch.groupValues[1].toIntOrNull()?.coerceIn(1, MAX_VALID_WEEK)
                val e = rangeMatch.groupValues[2].toIntOrNull()?.coerceIn(1, MAX_VALID_WEEK)
                if (s != null && e != null && s <= e) {
                    for (w in s..e) list.add(w)
                }
            } else {
                trimmed.toIntOrNull()?.takeIf { it in 1..MAX_VALID_WEEK }?.let { list.add(it) }
            }
        }
        return list.distinct().sorted()
    }
}
