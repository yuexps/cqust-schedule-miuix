package top.msfxp.schedule.ui.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.SemesterGpaSummary
import top.msfxp.schedule.data.model.formatTrimmedDecimal
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.course_overview_badge_combined
import top.msfxp.schedule.shared.resources.course_overview_credit_format
import top.msfxp.schedule.shared.resources.course_overview_practice_items_format
import top.msfxp.schedule.shared.resources.course_summary_label_credits
import top.msfxp.schedule.shared.resources.course_summary_label_practical
import top.msfxp.schedule.shared.resources.course_summary_label_theory
import top.msfxp.schedule.shared.resources.grade_empty_value
import top.msfxp.schedule.shared.resources.grade_gpa_format
import top.msfxp.schedule.shared.resources.grade_label_exam
import top.msfxp.schedule.shared.resources.grade_label_makeup
import top.msfxp.schedule.shared.resources.grade_label_usual
import top.msfxp.schedule.shared.resources.grade_score_points_format
import top.msfxp.schedule.shared.resources.grade_section_title
import top.msfxp.schedule.shared.resources.grade_status_failed
import top.msfxp.schedule.shared.resources.grade_summary_label_courses
import top.msfxp.schedule.shared.resources.grade_summary_label_courses_entry
import top.msfxp.schedule.shared.resources.grade_summary_label_credits
import top.msfxp.schedule.shared.resources.grade_summary_label_gpa
import top.msfxp.schedule.shared.resources.grade_unmatched_title
import top.msfxp.schedule.ui.theme.isMagicOsDark
import top.msfxp.schedule.ui.theme.isMagicOsTheme
import top.msfxp.schedule.ui.theme.magicOsCardSurface
import top.msfxp.schedule.ui.theme.magicOsInsightBrush
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 顶部三栏指标卡，有成绩时仅“已出成绩”列可点击
@Composable
internal fun OverviewSummaryCard(
    theoryCount: Int,
    practicalCount: Int,
    totalCredits: Double,
    gradeSummary: SemesterGpaSummary?,
    onGradesClick: (() -> Unit)? = null
) {
    val emptyValue = stringResource(Res.string.grade_empty_value)
    val isMagicTheme = isMagicOsTheme()
    val cardCorner = if (isMagicTheme) 28.dp else 16.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .squircleClip(cardCorner)
            .squircleBorder(
                width = 1.dp,
                color = if (isMagicTheme) {
                    if (isMagicOsDark()) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.82f)
                } else {
                    MiuixTheme.colorScheme.outline.copy(alpha = 0.45f)
                },
                cornerRadius = cardCorner
            )
            .background(magicOsInsightBrush())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    vertical = if (isMagicTheme) 18.dp else 12.dp,
                    horizontal = if (isMagicTheme) 6.dp else 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (gradeSummary != null) {
                SummaryMetricColumn(
                    value = "${gradeSummary.courseCount}",
                    label = stringResource(
                        if (onGradesClick != null) Res.string.grade_summary_label_courses_entry
                        else Res.string.grade_summary_label_courses
                    ),
                    onClick = onGradesClick,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricDivider()
                SummaryMetricColumn(
                    value = gradeSummary.formattedCredits.ifBlank { emptyValue },
                    label = stringResource(Res.string.grade_summary_label_credits),
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricDivider()
                SummaryMetricColumn(
                    value = gradeSummary.formattedGpa.ifBlank { emptyValue },
                    label = stringResource(Res.string.grade_summary_label_gpa),
                    valueColor = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            } else {
                SummaryMetricColumn(
                    value = "$theoryCount",
                    label = stringResource(Res.string.course_summary_label_theory),
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricDivider()
                SummaryMetricColumn(
                    value = "$practicalCount",
                    label = stringResource(Res.string.course_summary_label_practical),
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricDivider()
                SummaryMetricColumn(
                    value = formatTrimmedDecimal(totalCredits),
                    label = stringResource(Res.string.course_summary_label_credits),
                    valueColor = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// 指标卡单列：大号数字与副标题
@Composable
private fun SummaryMetricColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MiuixTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null
) {
    val isMagicTheme = isMagicOsTheme()
    Column(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .squircleClip(12.dp)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                style = MiuixTheme.textStyles.title2.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isMagicTheme) 25.sp else 20.sp
                ),
                color = valueColor,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(if (isMagicTheme) 5.dp else 4.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = if (isMagicTheme) 11.5.sp else 11.sp,
                fontWeight = if (isMagicTheme) FontWeight.Medium else FontWeight.Normal
            ),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1
        )
    }
}

// 指标卡垂直细分割线
@Composable
private fun SummaryMetricDivider() {
    val isMagicTheme = isMagicOsTheme()
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(if (isMagicTheme) 40.dp else 34.dp)
            .background(
                MiuixTheme.colorScheme.outline.copy(alpha = if (isMagicTheme) 0.82f else 0.2f)
            )
    )
}

// 课程卡片头部：色条、课程名、标签与教师徽章
@Composable
internal fun CourseCardHeader(
    item: CourseGroupItem,
    courseThemeColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(width = 4.dp, height = 20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(courseThemeColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.category.isNotBlank()) {
                        CourseMetaBadge(
                            text = item.category,
                            color = Color(0xFF8B5CF6)
                        )
                    }
                    if (item.hasTheory && item.hasPractical) {
                        CourseMetaBadge(
                            text = stringResource(Res.string.course_overview_badge_combined),
                            color = Color(0xFF059669)
                        )
                    } else if (item.isPracticalOnly && item.projectCount > 0) {
                        CourseMetaBadge(
                            text = stringResource(Res.string.course_overview_practice_items_format, item.projectCount),
                            color = Color(0xFF059669)
                        )
                    }
                    if (item.credit.isNotBlank()) {
                        CourseMetaBadge(
                            text = stringResource(Res.string.course_overview_credit_format, item.credit),
                            color = Color(0xFF2563EB)
                        )
                    }
                }
            }
        }

        if (item.primaryTeacher.isNotBlank()) {
            Box(
                modifier = Modifier
                    .widthIn(max = 110.dp)
                    .squircleClip(8.dp)
                    .background(MiuixTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = item.primaryTeacher,
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// 课程属性小标签
@Composable
private fun CourseMetaBadge(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            ),
            color = color
        )
    }
}

// 格式化展示成绩，纯数字追加“分”单位
@Composable
internal fun formatDisplayGradeScore(grade: CourseGradeRecord): String {
    val raw = grade.displayScore
    if (raw.isBlank()) return stringResource(Res.string.grade_empty_value)
    return if (grade.isNumericScore) {
        stringResource(Res.string.grade_score_points_format, raw)
    } else {
        raw
    }
}

// 收集单科真实的平时、期末与补考分项
@Composable
internal fun collectGradeBreakdownItems(grade: CourseGradeRecord): List<Pair<String, String>> {
    val items = mutableListOf<Pair<String, String>>()
    if (grade.usualScore.isNotBlank()) {
        items.add(stringResource(Res.string.grade_label_usual) to grade.usualScore)
    }
    if (grade.finalExamScore.isNotBlank()) {
        items.add(stringResource(Res.string.grade_label_exam) to grade.finalExamScore)
    }
    if (grade.makeupScore.isNotBlank()) {
        items.add(stringResource(Res.string.grade_label_makeup) to grade.makeupScore)
    }
    return items
}

// 课程卡内紧凑成绩区块
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CourseGradeSection(
    grade: CourseGradeRecord,
    courseThemeColor: Color,
    showTitle: Boolean = true
) {
    val badgeColor = if (grade.isFailed) MiuixTheme.colorScheme.error else courseThemeColor
    val scoreColor = if (grade.isFailed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    val scoreText = formatDisplayGradeScore(grade)
    val breakdownItems = collectGradeBreakdownItems(grade)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showTitle || grade.isFailed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (showTitle) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showTitle) {
                    Text(
                        text = stringResource(Res.string.grade_section_title),
                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
                if (grade.isFailed) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.grade_status_failed),
                            style = MiuixTheme.textStyles.footnote2.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .squircleClip(12.dp)
            .background(MiuixTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = scoreText,
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                    color = scoreColor
                )
                if (breakdownItems.isNotEmpty()) {
                    GradeBreakdownRow(items = breakdownItems)
                }
            }

            if (grade.formattedGpa.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                GpaPillBadge(
                    gpaText = grade.formattedGpa,
                    containerColor = badgeColor
                )
            }
        }
    }
}

// 成绩分项明细行
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeBreakdownRow(items: List<Pair<String, String>>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEachIndexed { index, (label, value) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (index > 0) {
                    Text(
                        text = "·",
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = value,
                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// 绩点实心胶囊标签
@Composable
internal fun GpaPillBadge(
    gpaText: String,
    containerColor: Color
) {
    val contentColor = if (containerColor.luminance() > 0.38f) Color(0xFF101828) else Color.White
    Box(
        modifier = Modifier
            .squircleClip(10.dp)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(Res.string.grade_gpa_format, gpaText),
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = contentColor
        )
    }
}

// 未匹配课程的成绩独立卡片
@Composable
internal fun UnmatchedGradeCard(grades: List<CourseGradeRecord>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .magicOsCardSurface(),
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(Res.string.grade_unmatched_title),
                style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onSurface
            )
            grades.forEach { grade ->
                val badgeColor = if (grade.isFailed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary
                val scoreColor = if (grade.isFailed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
                val scoreText = formatDisplayGradeScore(grade)
                val breakdownItems = collectGradeBreakdownItems(grade)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleClip(12.dp)
                        .background(MiuixTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = grade.courseName,
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = scoreText,
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                                color = scoreColor
                            )
                        }
                        val meta = listOfNotNull(
                            grade.category.takeIf { it.isNotBlank() },
                            grade.credit.takeIf { it.isNotBlank() }?.let {
                                stringResource(Res.string.course_overview_credit_format, it)
                            }
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (breakdownItems.isNotEmpty()) {
                            GradeBreakdownRow(items = breakdownItems)
                        }
                    }
                    if (grade.formattedGpa.isNotBlank()) {
                        GpaPillBadge(
                            gpaText = grade.formattedGpa,
                            containerColor = badgeColor
                        )
                    }
                }
            }
        }
    }
}
