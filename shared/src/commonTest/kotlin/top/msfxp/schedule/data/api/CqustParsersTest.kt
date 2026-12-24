package top.msfxp.schedule.data.api

import kotlinx.datetime.LocalDate
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.buildGradeRecordId
import top.msfxp.schedule.data.model.calculateSemesterGpa
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.util.CourseLocationFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CqustParsersTest {

    @Test
    fun extractProjectIdsAndBgGoFromMultiProjectShell() {
        val shellHtml = """
            <div class="navmenu">
            <ul>
                <li><a class="selected" href="javascript:void(0)">主修课程</a></li>
                <li><a href="/http/xxx/eams/courseTableForStd!index.action?projectId=161">微专业课程</a></li>
            </ul>
            </div>
            <div id="div20826294511" class="ajax_container"></div>
            <script>
            bg.ready(function(){bg.Go('/eams/courseTableForStd!innerIndex.action?projectId=1','div20826294511')});
            </script>
        """.trimIndent()

        assertEquals(listOf("1", "161"), CqustEamsParser.extractProjectIds(shellHtml))
        assertEquals(
            "/courseTableForStd!innerIndex.action?projectId=1",
            CqustEamsParser.extractBgGoRelativePath(shellHtml)
        )
    }

    @Test
    fun parseExamHtmlSupportsMultiBatchAndEmptyState() {
        val multiBatchHtml = """
            <script>bar = bg.ui.toolbar("t1",'期末考试');</script>
            <table class="formTable">
                <tr><td>序号</td><td>课程序号</td><td>课程名称</td><td>考试日期</td><td>考试安排</td><td>考试地点</td><td>座位号</td><td>考试情况</td><td>其它说明</td></tr>
                <tr><td>1</td><td>3DX1012A.01</td><td>C语言程序设计专题实验</td><td colspan="6">考核形式：大作业</td></tr>
            </table>
            <script>bar = bg.ui.toolbar("t2",'已完成考试');</script>
            <table class="formTable">
                <tr><td>序号</td><td>课程序号</td><td>课程名称</td><td>考试日期</td><td>考试安排</td><td>考试地点</td><td>座位号</td><td>考试情况</td><td>其它说明</td></tr>
                <tr><td>1</td><td>3DX1011A.06</td><td>C语言程序设计与应用</td><td>2025-11-12</td><td>第10周 星期三 15:30-17:30</td><td>虎溪校区I401</td><td>55</td><td>正常</td><td></td></tr>
            </table>
        """.trimIndent()

        val items = CqustExamParser.parseExamHtml(multiBatchHtml)
        assertEquals(2, items.size)
        assertTrue(items[0].isScheduled)
        assertEquals("已完成考试", items[0].examType)
        assertEquals("2025-11-12", items[0].examDate)
        assertEquals(10, items[0].week)
        assertEquals(3, items[0].weekday)
        assertEquals("15:30", items[0].startTime)
        assertEquals("17:30", items[0].endTime)

        assertFalse(items[1].isScheduled)
        assertEquals("期末考试", items[1].examType)
        assertEquals("考核形式：大作业", items[1].remark)

        assertTrue(CqustExamParser.isEmptyExamPage("<html><body>没有应考记录</body></html>"))
        assertFalse(CqustExamParser.isEmptyExamPage(multiBatchHtml))
    }

    @Test
    fun parseGradeTableHandlesLinksConversionAndGpa() {
        val gradeHtml = """
            <table class="gridtable">
              <thead>
                <tr>
                  <th><input type="checkbox" /></th>
                  <th>学年学期</th>
                  <th>课程代码</th>
                  <th>课程序号</th>
                  <th>课程名称</th>
                  <th>课程类别</th>
                  <th>学分</th>
                  <th>平时成绩汇总</th>
                  <th>期末成绩汇总</th>
                  <th>总评成绩</th>
                  <th>最终</th>
                  <th>绩点</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td><input class="box" name="grade.id" value="7050942" type="checkbox"/></td>
                  <td>2025-2026 1</td>
                  <td>3DX1011A</td>
                  <td>3DX1011A.06</td>
                  <td>C语言程序设计与应用</td>
                  <td>专业教育必修</td>
                  <td>4</td>
                  <td>36.84 <a href="/eams/teach/grade/course/person!info.action?courseGrade.id=7050942">查看详细</a></td>
                  <td>60</td>
                  <td>97</td>
                  <td>97</td>
                  <td>4.7</td>
                </tr>
                <tr>
                  <td><input class="box" name="grade.id" value="7121768" type="checkbox"/></td>
                  <td>2025-2026 2</td>
                  <td>3WY1004C</td>
                  <td></td>
                  <td>大学英语Ⅱ<span style="color:red;">(转换)</span></td>
                  <td>通识必修</td>
                  <td>4</td>
                  <td><a href="/eams/teach/grade/course/person!info.action?courseGrade.id=7121768">查看详细</a></td>
                  <td></td>
                  <td>80 (转换)</td>
                  <td>80</td>
                  <td>3</td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val items = CqustGradeParser.parseGradeTableHtml(gradeHtml)
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("7050942", first.remoteGradeId)
        assertEquals("3DX1011A", first.courseCode)
        assertEquals("3DX1011A.06", first.lessonNo)
        assertEquals("36.84", first.usualScore)
        assertEquals("60", first.finalExamScore)
        assertEquals("97", first.finalScore)
        assertEquals("4.7", first.gpa)

        val second = items[1]
        assertEquals("7121768", second.remoteGradeId)
        assertEquals("3WY1004C", second.courseCode)
        assertEquals("", second.lessonNo)
        assertEquals("大学英语Ⅱ(转换)", second.courseName)
        assertEquals("", second.usualScore)
        assertEquals("80 (转换)", second.overallScore)
        assertEquals("80", second.finalScore)
        assertEquals("3", second.gpa)

        val records = items.map { item ->
            CourseGradeRecord(
                id = buildGradeRecordId("default", "521", item),
                tableId = "default",
                semesterId = "521",
                courseId = null,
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
                gpa = item.gpa
            )
        }
        assertEquals("4.7", records[0].formattedGpa)
        assertEquals("3.0", records[1].formattedGpa)

        val summary = calculateSemesterGpa(records)
        assertNotNull(summary)
        assertEquals(2, summary.courseCount)
        assertEquals("8", summary.formattedCredits)
        assertEquals("3.85", summary.formattedGpa)
    }

    @Test
    fun formatLocationsForHuxiAndJinfengCampuses() {
        assertEquals("教学主楼 A105", CourseLocationFormatter.formatDisplay("虎溪校区A105"))
        assertEquals("实验楼 A101", CourseLocationFormatter.formatDisplay("金凤校区A101"))
        assertEquals("第一教学楼 B201", CourseLocationFormatter.formatDisplay("金凤校区B栋201"))
        assertEquals("第二教学楼 C305", CourseLocationFormatter.formatDisplay("金凤校区C305"))
        assertEquals("综合楼 D402", CourseLocationFormatter.formatDisplay("金凤校区D402"))
        assertEquals("立行体育馆 E101", CourseLocationFormatter.formatDisplay("金凤校区E101"))
        assertEquals(
            "重庆科技大学 金凤校区 第一教学楼",
            PlatformExternalActions.buildWalkingDestination("金凤校区B201")
        )
    }

    @Test
    fun webVpnSessionAllowsOnlyTrustedCampusHosts() {
        val session = CqustWebVpnSession()
        assertTrue(session.isTrustedCampusHost("https://web.cqust.edu.cn/login"))
        assertTrue(session.isTrustedCampusHost("http://jwnew.cqust.edu.cn/eams/home.action"))
        assertTrue(session.isTrustedCampusHost("https://cqust.edu.cn/"))
        assertFalse(session.isTrustedCampusHost("https://evil-cqust.edu.cn/steal"))
        assertFalse(session.isTrustedCampusHost("https://cqust.edu.cn.attacker.com/login"))
        assertFalse(session.isTrustedCampusHost("not a valid url"))
    }

    @Test
    fun parsersClampAbnormalWeekRangesSafely() {
        val eamsWeeks = CqustEamsParser.parseWeekRangeText("1-5,999,0,28-50")
        assertEquals(listOf(1, 2, 3, 4, 5, 28, 29, 30), eamsWeeks)

        val practicalWeeks = CqustPracticalParser.parseWeeksList("1-3,100,29-999")
        assertEquals(listOf(1, 2, 3, 29, 30), practicalWeeks)
    }

    @Test
    fun practicalParserExtractsCurrentWeekSafely() {
        assertEquals(16, CqustPracticalParser.extractCurrentWeek("<div><strong>第16教学周</strong></div>"))
        assertEquals(1, CqustPracticalParser.extractCurrentWeek("第 1 教学周"))
        assertNull(CqustPracticalParser.extractCurrentWeek("第0教学周"))
        assertNull(CqustPracticalParser.extractCurrentWeek("第99教学周"))
        assertNull(CqustPracticalParser.extractCurrentWeek("无教学周信息"))
    }

    @Test
    fun practicalParserReusesInitPageOnlyWhenValidAndTermMatches() {
        val validContext = PracticalSessionContext(
            actualBase = "https://web.cqust.edu.cn/http/token",
            bookResultUrl = "https://web.cqust.edu.cn/http/token/StuExpbook/teach/bookResult.jsp",
            initHtml = "<script>createPageBar(27, 10, 1)</script>",
            detectedCurrentTerm = "2026-2027-1",
            currentWeek = 16,
            courseCodeMap = emptyMap()
        )
        assertTrue(CqustPracticalParser.canReuseInitPage(validContext, "2026-2027-1"))
        assertFalse(CqustPracticalParser.canReuseInitPage(validContext, "2025-2026-2"))
        assertFalse(CqustPracticalParser.canReuseInitPage(validContext.copy(initHtml = "<div>empty</div>"), "2026-2027-1"))
        assertFalse(
            CqustPracticalParser.canReuseInitPage(
                validContext.copy(initHtml = "createPageBar(0,10,1) <form id='loginForm'>"),
                "2026-2027-1"
            )
        )
    }

    @Test
    fun inferSemesterStartDateFromWeekCalculatesMondayCorrectly() {
        assertEquals(
            LocalDate(2026, 9, 7),
            inferSemesterStartDateFromWeek(LocalDate(2026, 12, 24), 16)
        )
        assertEquals(
            LocalDate(2026, 9, 7),
            inferSemesterStartDateFromWeek(LocalDate(2026, 9, 13), 1)
        )
        assertEquals(
            LocalDate(2026, 8, 31),
            inferSemesterStartDateFromWeek(LocalDate(2027, 1, 4), 19)
        )
        assertNull(inferSemesterStartDateFromWeek(LocalDate(2026, 12, 24), 0))
        assertNull(inferSemesterStartDateFromWeek(LocalDate(2026, 12, 24), 31))
    }
}
