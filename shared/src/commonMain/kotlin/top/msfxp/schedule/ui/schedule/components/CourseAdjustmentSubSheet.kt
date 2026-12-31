package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.common_confirm
import top.msfxp.schedule.shared.resources.course_edit_adjust_title
import top.msfxp.schedule.shared.resources.course_edit_btn_restore
import top.msfxp.schedule.shared.resources.course_edit_current_course_desc
import top.msfxp.schedule.shared.resources.course_edit_current_course_title
import top.msfxp.schedule.shared.resources.course_edit_hint_delete
import top.msfxp.schedule.shared.resources.course_edit_hint_exam_conflict
import top.msfxp.schedule.shared.resources.course_edit_hint_exam_conflict_source
import top.msfxp.schedule.shared.resources.course_edit_hint_move_invalid
import top.msfxp.schedule.shared.resources.course_edit_hint_move_valid
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_invalid
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_span_mismatch
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_valid
import top.msfxp.schedule.shared.resources.course_edit_mode_delete
import top.msfxp.schedule.shared.resources.course_edit_mode_move
import top.msfxp.schedule.shared.resources.course_edit_mode_swap
import top.msfxp.schedule.shared.resources.course_edit_mode_title
import top.msfxp.schedule.shared.resources.course_edit_target_day
import top.msfxp.schedule.shared.resources.course_edit_target_location
import top.msfxp.schedule.shared.resources.course_edit_target_location_hint
import top.msfxp.schedule.shared.resources.course_edit_target_sections
import top.msfxp.schedule.shared.resources.course_edit_target_week
import top.msfxp.schedule.shared.resources.course_pending_location
import top.msfxp.schedule.shared.resources.course_section_range_1_2
import top.msfxp.schedule.shared.resources.course_section_range_1_4
import top.msfxp.schedule.shared.resources.course_section_range_3_4
import top.msfxp.schedule.shared.resources.course_section_range_5_6
import top.msfxp.schedule.shared.resources.course_section_range_5_8
import top.msfxp.schedule.shared.resources.course_section_range_7_8
import top.msfxp.schedule.shared.resources.course_section_range_9_10
import top.msfxp.schedule.shared.resources.day_fri_short
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_mon_short
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_sat_short
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sun_short
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thu_short
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tue_short
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wed_short
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.AppGlassCard
import top.msfxp.schedule.ui.theme.AppGlassTextField
import top.msfxp.schedule.ui.theme.appGlassCardColor
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.msfxp.schedule.util.CourseLocationFormatter
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.squircle.squircleClip

// 课程调整底部抽屉（移动、调换、删除）
@Composable
fun CourseAdjustmentSubSheet(
    event: CourseEventWithMeta,
    currentWeek: Int,
    totalWeeks: Int = 20,
    currentSemesterId: String = "",
    existingAdjustment: CourseAdjustment?,
    getCourseAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> CourseEventWithMeta?,
    getExamAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> ExamRecord? = { _, _, _, _ -> null },
    onMoveCourse: (CourseAdjustment) -> Unit,
    onSwapCourses: (CourseAdjustment, CourseAdjustment) -> Unit,
    onMarkDeleted: (CourseAdjustment) -> Unit,
    onDeleteAdjustment: (Long) -> Unit,
    onBack: () -> Unit,
    onDismissRequest: () -> Unit
) {
    var mode by remember(existingAdjustment) {
        mutableStateOf(
            if (existingAdjustment?.isSuspended == true) CourseAdjustmentMode.DELETE
            else CourseAdjustmentMode.MOVE
        )
    }

    var targetWeek by remember(existingAdjustment, currentWeek) {
        mutableIntStateOf(existingAdjustment?.targetWeek ?: currentWeek)
    }
    var targetDay by remember(existingAdjustment, event.day) {
        mutableIntStateOf(existingAdjustment?.targetDay ?: if (event.day in 1..7) event.day else 1)
    }
    var targetStartSection by remember(existingAdjustment, event.startSection) {
        mutableIntStateOf(existingAdjustment?.targetStartSection ?: if (event.startSection > 0) event.startSection else 1)
    }
    var targetEndSection by remember(existingAdjustment, event.endSection) {
        mutableIntStateOf(existingAdjustment?.targetEndSection ?: if (event.endSection > 0) event.endSection else 2)
    }
    val initialTargetLocation = remember(existingAdjustment, event.location) {
        existingAdjustment?.targetLocation?.let { CourseLocationFormatter.formatDisplay(it) }
            ?: event.displayLocation
    }
    val targetLocationState = rememberTextFieldState(initialTargetLocation)
    val targetLocation = targetLocationState.text.toString()

    // 保留原排课坐标用于更新已有调课记录
    val origWeek = existingAdjustment?.originalWeek ?: currentWeek
    val origDay = existingAdjustment?.originalDay ?: event.day
    val origStartSection = existingAdjustment?.originalStartSection ?: event.startSection
    val origEndSection = existingAdjustment?.originalEndSection ?: event.endSection

    // 数据变更检测
    val normalizedTargetLocation = CourseLocationFormatter.formatDisplay(targetLocation)
    val normalizedEventLocation = event.displayLocation
    val isSlotChanged = targetWeek != currentWeek ||
            targetDay != event.day ||
            targetStartSection != event.startSection ||
            targetEndSection != event.endSection
    val isLocationChanged = normalizedTargetLocation.trim() != normalizedEventLocation.trim()

    val isSameAsOriginal = targetWeek == origWeek &&
            targetDay == origDay &&
            targetStartSection == origStartSection &&
            targetEndSection == origEndSection &&
            normalizedTargetLocation.trim() ==
            CourseLocationFormatter.formatDisplay(existingAdjustment?.originalLocation ?: event.location).trim()

    val isSameAsExisting = existingAdjustment != null &&
            targetWeek == existingAdjustment.targetWeek &&
            targetDay == existingAdjustment.targetDay &&
            targetStartSection == existingAdjustment.targetStartSection &&
            targetEndSection == existingAdjustment.targetEndSection &&
            normalizedTargetLocation.trim() ==
            CourseLocationFormatter.formatDisplay(existingAdjustment.targetLocation).trim()

    val isDataChanged = !isSameAsOriginal && !isSameAsExisting

    // 实时检测目标坐标课程（未更改时段或自身课程直接判定为无目标冲突课程）
    val targetConflictCourse = remember(targetWeek, targetDay, targetStartSection, targetEndSection, isSlotChanged) {
        if (!isSlotChanged) {
            null
        } else {
            val course = getCourseAtSlot(targetWeek, targetDay, targetStartSection, targetEndSection)
            if (course != null && course.courseId == event.courseId && course.week == currentWeek && course.day == event.day && course.startSection == event.startSection) {
                null
            } else {
                course
            }
        }
    }

    // 目标时段存在考试安排时禁止调课
    val targetExamConflict = remember(targetWeek, targetDay, targetStartSection, targetEndSection, isSlotChanged) {
        if (!isSlotChanged) null
        else getExamAtSlot(targetWeek, targetDay, targetStartSection, targetEndSection)
    }

    // 校验调换时原时段的考试冲突
    val sourceExamConflict = remember(currentWeek, mode, targetConflictCourse, event) {
        if (mode != CourseAdjustmentMode.SWAP || targetConflictCourse == null) null
        else getExamAtSlot(currentWeek, event.day, event.startSection, event.endSection)
    }

    val isSpanMatched = targetConflictCourse == null ||
            (targetConflictCourse.endSection - targetConflictCourse.startSection) == (event.endSection - event.startSection)

    val dayNames = listOf(
        stringResource(Res.string.day_monday),
        stringResource(Res.string.day_tuesday),
        stringResource(Res.string.day_wednesday),
        stringResource(Res.string.day_thursday),
        stringResource(Res.string.day_friday),
        stringResource(Res.string.day_saturday),
        stringResource(Res.string.day_sunday)
    )

    val dayShorts = listOf(
        1 to stringResource(Res.string.day_mon_short),
        2 to stringResource(Res.string.day_tue_short),
        3 to stringResource(Res.string.day_wed_short),
        4 to stringResource(Res.string.day_thu_short),
        5 to stringResource(Res.string.day_fri_short),
        6 to stringResource(Res.string.day_sat_short),
        7 to stringResource(Res.string.day_sun_short)
    )

    val isFourSectionSpan = (event.endSection - event.startSection + 1) == 4

    // 节次预设选项：4 节大课与 2 节普通课
    val sectionPresets = if (isFourSectionSpan) {
        listOf(
            SectionPreset(1, 4, stringResource(Res.string.course_section_range_1_4)),
            SectionPreset(5, 8, stringResource(Res.string.course_section_range_5_8))
        )
    } else {
        listOf(
            SectionPreset(1, 2, stringResource(Res.string.course_section_range_1_2)),
            SectionPreset(3, 4, stringResource(Res.string.course_section_range_3_4)),
            SectionPreset(5, 6, stringResource(Res.string.course_section_range_5_6)),
            SectionPreset(7, 8, stringResource(Res.string.course_section_range_7_8)),
            SectionPreset(9, 10, stringResource(Res.string.course_section_range_9_10))
        )
    }

    val origDayStr = if (event.day in 1..7) dayNames[event.day - 1] else stringResource(Res.string.course_pending_location)
    val targetDayStr = if (targetDay in 1..7) dayNames[targetDay - 1] else stringResource(Res.string.course_pending_location)

    val isConfirmEnabled = when (mode) {
        CourseAdjustmentMode.MOVE ->
            isDataChanged && (!isSlotChanged || (targetConflictCourse == null && targetExamConflict == null))
        CourseAdjustmentMode.SWAP ->
            isSlotChanged && targetConflictCourse != null &&
                targetExamConflict == null && sourceExamConflict == null && isSpanMatched
        CourseAdjustmentMode.DELETE -> true
    }

    val origLoc = existingAdjustment?.originalLocation?.let { CourseLocationFormatter.formatDisplay(it) }
        ?.ifBlank { normalizedEventLocation } ?: normalizedEventLocation

    AppBottomSheet(
        show = true,
        title = stringResource(Res.string.course_edit_adjust_title),
        insideMargin = DpSize(0.dp, 0.dp),
        startAction = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(start = 16.dp)
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                    contentDescription = stringResource(Res.string.common_cancel)
                )
            }
        },
        endAction = {
            IconButton(
                enabled = isConfirmEnabled,
                modifier = Modifier.padding(end = 16.dp),
                onClick = {
                    val tableId = event.tableId.ifBlank { "default" }
                    when (mode) {
                        CourseAdjustmentMode.MOVE -> {
                            val adj = CourseAdjustment(
                                id = existingAdjustment?.id ?: 0,
                                tableId = tableId,
                                semesterId = currentSemesterId,
                                courseId = event.courseId,
                                eventType = event.courseType,
                                originalWeek = origWeek,
                                originalDay = origDay,
                                originalStartSection = origStartSection,
                                originalEndSection = origEndSection,
                                originalLocation = origLoc,
                                targetWeek = targetWeek,
                                targetDay = targetDay,
                                targetStartSection = targetStartSection,
                                targetEndSection = targetEndSection,
                                targetLocation = normalizedTargetLocation,
                                isSuspended = false
                            )
                            onMoveCourse(adj)
                        }
                        CourseAdjustmentMode.SWAP -> {
                            val conflict = targetConflictCourse ?: return@IconButton
                            val adjA = CourseAdjustment(
                                id = existingAdjustment?.id ?: 0,
                                tableId = tableId,
                                semesterId = currentSemesterId,
                                courseId = event.courseId,
                                eventType = event.courseType,
                                originalWeek = origWeek,
                                originalDay = origDay,
                                originalStartSection = origStartSection,
                                originalEndSection = origEndSection,
                                originalLocation = origLoc,
                                targetWeek = targetWeek,
                                targetDay = conflict.day,
                                targetStartSection = conflict.startSection,
                                targetEndSection = conflict.endSection,
                                targetLocation = normalizedTargetLocation.ifBlank { conflict.displayLocation },
                                isSuspended = false
                            )
                            val adjB = CourseAdjustment(
                                id = 0,
                                tableId = tableId,
                                semesterId = currentSemesterId,
                                courseId = conflict.courseId,
                                eventType = conflict.courseType,
                                originalWeek = targetWeek,
                                originalDay = conflict.day,
                                originalStartSection = conflict.startSection,
                                originalEndSection = conflict.endSection,
                                originalLocation = conflict.displayLocation,
                                targetWeek = currentWeek,
                                targetDay = event.day,
                                targetStartSection = event.startSection,
                                targetEndSection = event.endSection,
                                targetLocation = event.displayLocation,
                                isSuspended = false
                            )
                            onSwapCourses(adjA, adjB)
                        }
                        CourseAdjustmentMode.DELETE -> {
                            val adj = CourseAdjustment(
                                id = existingAdjustment?.id ?: 0,
                                tableId = tableId,
                                semesterId = currentSemesterId,
                                courseId = event.courseId,
                                eventType = event.courseType,
                                originalWeek = origWeek,
                                originalDay = origDay,
                                originalStartSection = origStartSection,
                                originalEndSection = origEndSection,
                                originalLocation = origLoc,
                                targetWeek = currentWeek,
                                targetDay = event.day,
                                targetStartSection = event.startSection,
                                targetEndSection = event.endSection,
                                targetLocation = event.displayLocation,
                                isSuspended = true
                            )
                            onMarkDeleted(adj)
                        }
                    }
                    onDismissRequest()
                }
            ) {
                Icon(
                    painter = rememberSymbolPainter(if (mode == CourseAdjustmentMode.DELETE) MiuixIcons.Symbol.Delete else MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(
                        if (mode == CourseAdjustmentMode.DELETE) Res.string.course_edit_mode_delete else Res.string.common_confirm
                    ),
                    tint = if (isConfirmEnabled) {
                        if (mode == CourseAdjustmentMode.DELETE) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary
                    } else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
                )
            }
        },
        onDismissRequest = onDismissRequest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 当前课程信息卡片
            AppGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.course_edit_current_course_title),
                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Text(
                        text = event.courseName,
                        style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (event.isPractical && event.projectName.isNotBlank()) {
                        Text(
                            text = "(${event.projectName})",
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Normal),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = stringResource(
                            Res.string.course_edit_current_course_desc,
                            currentWeek,
                            origDayStr,
                            event.startSection,
                            event.endSection
                        ) + " · ${event.displayLocation.ifBlank { stringResource(Res.string.course_pending_location) }}",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 处理方式：移动 / 调换 / 删除
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(Res.string.course_edit_mode_title),
                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CourseAdjustmentMode.MOVE to stringResource(Res.string.course_edit_mode_move),
                        CourseAdjustmentMode.SWAP to stringResource(Res.string.course_edit_mode_swap),
                        CourseAdjustmentMode.DELETE to stringResource(Res.string.course_edit_mode_delete)
                    ).forEach { (m, label) ->
                        val isSelected = mode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .squircleClip(10.dp)
                                .background(
                                    if (isSelected) MiuixTheme.colorScheme.primary
                                    else appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant)
                                )
                                .clickable { mode = m },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MiuixTheme.textStyles.body2.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) Color.White else MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 模式详细配置
            when (mode) {
                CourseAdjustmentMode.DELETE -> {
                    // 标记删除说明
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .squircleClip(12.dp)
                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.1f))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.course_edit_hint_delete, origDayStr, event.startSection, event.endSection),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
                CourseAdjustmentMode.MOVE, CourseAdjustmentMode.SWAP -> {
                    // 目标周次选择 (1 2 3 4 ... 20)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.course_edit_target_week),
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Spacer(modifier = Modifier.width(14.dp))
                            for (w in 1..totalWeeks) {
                                val isSelected = targetWeek == w
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .squircleClip(8.dp)
                                        .background(
                                            if (isSelected) MiuixTheme.colorScheme.primary
                                            else appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant)
                                        )
                                        .clickable { targetWeek = w },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$w",
                                        style = MiuixTheme.textStyles.body2.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isSelected) Color.White else MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                        }
                    }

                    // 目标星期选择 (一 二 三 四 五 六 日)
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.course_edit_target_day),
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayShorts.forEach { (d, label) ->
                                val isSelected = targetDay == d
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .squircleClip(10.dp)
                                        .background(
                                            if (isSelected) MiuixTheme.colorScheme.primary
                                            else appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant)
                                        )
                                        .clickable { targetDay = d },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MiuixTheme.textStyles.body2.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isSelected) Color.White else MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // 目标节次选择 (1-2, 3-4, 5-6, 7-8, 9-10, 11-12)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.course_edit_target_sections),
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Spacer(modifier = Modifier.width(14.dp))
                            sectionPresets.forEach { preset ->
                                val isSelected = targetStartSection == preset.start && targetEndSection == preset.end
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .squircleClip(8.dp)
                                        .background(
                                            if (isSelected) MiuixTheme.colorScheme.primary
                                            else appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant)
                                        )
                                        .clickable {
                                            targetStartSection = preset.start
                                            targetEndSection = preset.end
                                        }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MiuixTheme.textStyles.body2.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isSelected) Color.White else MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                        }
                    }

                    // 目标地点输入
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.course_edit_target_location),
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        AppGlassTextField(
                            state = targetLocationState,
                            label = stringResource(Res.string.course_edit_target_location_hint),
                            modifier = Modifier.fillMaxWidth(),
                            lineLimits = TextFieldLineLimits.SingleLine
                        )
                    }

                    // 状态提示条
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (mode == CourseAdjustmentMode.MOVE) {
                        if (isSlotChanged) {
                            if (targetExamConflict != null) {
                                ExamConflictNotice(
                                    stringResource(
                                        Res.string.course_edit_hint_exam_conflict,
                                        targetExamConflict.courseName
                                    )
                                )
                            } else if (targetConflictCourse != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .squircleClip(10.dp)
                                        .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(Res.string.course_edit_hint_move_invalid, targetConflictCourse.inlineTitle),
                                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                        color = MiuixTheme.colorScheme.error,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .squircleClip(10.dp)
                                        .background(Color(0xFF10B981).copy(alpha = 0.12f))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(Res.string.course_edit_hint_move_valid),
                                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFF059669)
                                    )
                                }
                            }
                        }
                    } else if (mode == CourseAdjustmentMode.SWAP) {
                        if (isSlotChanged) {
                            if (targetExamConflict != null) {
                                ExamConflictNotice(
                                    stringResource(
                                        Res.string.course_edit_hint_exam_conflict,
                                        targetExamConflict.courseName
                                    )
                                )
                            } else if (sourceExamConflict != null) {
                                ExamConflictNotice(
                                    stringResource(
                                        Res.string.course_edit_hint_exam_conflict_source,
                                        sourceExamConflict.courseName
                                    )
                                )
                            } else if (targetConflictCourse != null) {
                                if (!isSpanMatched) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .squircleClip(10.dp)
                                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                                            .padding(12.dp)
                                    ) {
                                        val currentSpan = event.endSection - event.startSection + 1
                                        val targetSpan = targetConflictCourse.endSection - targetConflictCourse.startSection + 1
                                        Text(
                                            text = stringResource(Res.string.course_edit_hint_swap_span_mismatch, currentSpan, targetSpan),
                                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                            color = MiuixTheme.colorScheme.error,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .squircleClip(10.dp)
                                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                Res.string.course_edit_hint_swap_valid,
                                                targetConflictCourse.inlineTitle,
                                                targetDayStr,
                                                targetConflictCourse.startSection,
                                                targetConflictCourse.endSection,
                                                targetConflictCourse.displayLocation.ifBlank { stringResource(Res.string.course_pending_location) }
                                            ),
                                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                            color = MiuixTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .squircleClip(10.dp)
                                        .background(Color(0xFFF59E0B).copy(alpha = 0.12f))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(Res.string.course_edit_hint_swap_invalid),
                                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            // 恢复原课操作
            if (existingAdjustment != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onDeleteAdjustment(existingAdjustment.id)
                        onDismissRequest()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.course_edit_btn_restore),
                        color = MiuixTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

// 考试冲突提示条
@Composable
private fun ExamConflictNotice(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .squircleClip(10.dp)
            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
            .padding(12.dp)
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
            color = MiuixTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// 调课节次选项模型
private data class SectionPreset(
    val start: Int,
    val end: Int,
    val label: String
)
