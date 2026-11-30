package top.msfxp.schedule.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlin.math.roundToInt

// 教务原始成绩条目
data class RawGradeItem(
    val remoteGradeId: String = "",
    val termLabel: String = "",
    val courseCode: String,
    val lessonNo: String = "",
    val courseName: String,
    val category: String = "",
    val credit: String = "",
    val usualScore: String = "",
    val finalExamScore: String = "",
    val overallScore: String = "",
    val makeupScore: String = "",
    val finalScore: String = "",
    val gpa: String = ""
)

// 课程成绩 Room 实体（按课表与学期隔离）
@Entity(
    tableName = "course_grades",
    foreignKeys = [
        ForeignKey(
            entity = CourseTable::class,
            parentColumns = ["id"],
            childColumns = ["tableId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["tableId", "semesterId"], name = "index_course_grades_semester")
    ]
)
data class CourseGradeRecord(
    @PrimaryKey val id: String,
    val tableId: String,
    val semesterId: String,
    val courseId: String?,
    val remoteGradeId: String = "",
    val courseCode: String,
    val lessonNo: String = "",
    val courseName: String,
    val category: String = "",
    val credit: String = "",
    val usualScore: String = "",
    val finalExamScore: String = "",
    val overallScore: String = "",
    val makeupScore: String = "",
    val finalScore: String = "",
    val gpa: String = "",
    val updatedAt: Long = 0L
) {
    // 展示用主成绩（优先最终成绩，缺失时回退总评）
    val displayScore: String
        get() = finalScore.ifBlank { overallScore }.trim()

    // 是否为纯数字成绩（用于判断是否追加“分”单位）
    val isNumericScore: Boolean
        get() = displayScore.toDoubleOrNull() != null

    // 是否不及格（数值 < 60 或明确不及格等级）
    val isFailed: Boolean
        get() {
            val text = displayScore
            if (text.isBlank()) return false
            val num = text.toDoubleOrNull()
            if (num != null) return num < 60.0
            return text.contains("不及格") || text.contains("不合格") || text.contains("缺考")
        }

    // 规范化课程序号或课程代码
    val displayCode: String
        get() = lessonNo.ifBlank { courseCode }

    // 规范化绩点展示（整数补齐一位小数，如 2 -> 2.0）
    val formattedGpa: String
        get() {
            val raw = gpa.trim()
            if (raw.isBlank()) return ""
            val num = raw.toDoubleOrNull() ?: return raw
            return if (!raw.contains('.')) "${num.toInt()}.0" else raw
        }
}

// 教务成绩抓取结果
data class GradeFetchResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val items: List<RawGradeItem> = emptyList(),
    val isSessionExpired: Boolean = false
)

// 学期成绩与 GPA 汇总
data class SemesterGpaSummary(
    val courseCount: Int,
    val totalCredits: Double,
    val weightedGpa: Double?
) {
    // 格式化为两位小数 GPA 字符串
    val formattedGpa: String
        get() = weightedGpa?.let { formatTwoDecimals(it) }.orEmpty()

    // 格式化有效学分（去尾部无意义小数零）
    val formattedCredits: String
        get() = formatTrimmedDecimal(totalCredits)
}

// 构造课程成绩稳定主键
fun buildGradeRecordId(tableId: String, semesterId: String, item: RawGradeItem): String {
    val baseCode = extractBaseCourseCode(item.lessonNo.ifBlank { item.courseCode })
    val identity = item.remoteGradeId.ifBlank {
        item.lessonNo.ifBlank { baseCode.ifBlank { item.courseName } }
    }
    return "$tableId|$semesterId|$identity"
}

// 计算学期学分加权平均绩点（仅纳入同时具有效学分与有效绩点的课程）
fun calculateSemesterGpa(grades: List<CourseGradeRecord>): SemesterGpaSummary? {
    if (grades.isEmpty()) return null
    var gpaCreditSum = 0.0
    var weightedGpaSum = 0.0
    var totalCredits = 0.0

    for (grade in grades) {
        val credit = grade.credit.toDoubleOrNull() ?: 0.0
        if (credit > 0.0) {
            totalCredits += credit
            val gp = grade.gpa.toDoubleOrNull()
            if (gp != null) {
                gpaCreditSum += credit
                weightedGpaSum += credit * gp
            }
        }
    }

    val weightedGpa = if (gpaCreditSum > 0.0) weightedGpaSum / gpaCreditSum else null
    return SemesterGpaSummary(
        courseCount = grades.size,
        totalCredits = totalCredits,
        weightedGpa = weightedGpa
    )
}

// 跨平台两位小数格式化
private fun formatTwoDecimals(value: Double): String {
    val scaled = (value * 100.0).roundToInt()
    val integerPart = scaled / 100
    val fracPart = kotlin.math.abs(scaled % 100)
    return "$integerPart.${fracPart.toString().padStart(2, '0')}"
}

// 跨平台去除尾部无意义小数零
internal fun formatTrimmedDecimal(value: Double): String {
    val scaled = (value * 100.0).roundToInt()
    val integerPart = scaled / 100
    val fracPart = kotlin.math.abs(scaled % 100)
    return when {
        fracPart == 0 -> integerPart.toString()
        fracPart % 10 == 0 -> "$integerPart.${fracPart / 10}"
        else -> "$integerPart.${fracPart.toString().padStart(2, '0')}"
    }
}
