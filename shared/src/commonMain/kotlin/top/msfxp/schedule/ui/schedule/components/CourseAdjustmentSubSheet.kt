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
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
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
import top.msfxp.schedule.shared.resources.course_edit_hint_move_restore_original
import top.msfxp.schedule.shared.resources.course_edit_hint_move_valid
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_invalid
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_multi_source
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_multi_target
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_span_mismatch
import top.msfxp.schedule.shared.resources.course_edit_hint_swap_target_unadjustable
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
import top.msfxp.schedule.util.CourseLocationFormatter
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 课程调整底部抽屉：支持移动、调换与停课
@Composable
fun CourseAdjustmentSubSheet(
    show: Boolean = true,
    event: CourseEventWithMeta,
    currentWeek: Int,
    totalWeeks: Int = 20,
    currentSemesterId: String = "",
    sourceSlotCourseCount: Int = 1,
    existingAdjustment: CourseAdjustment?,
    getCoursesAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> List<CourseEventWithMeta>,
    getExamAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> ExamRecord? = { _, _, _, _ -> null },
    onLoadAdjustmentForEvent: suspend (CourseEventWithMeta, Int) -> CourseAdjustment? = { _, _ -> null },
    onMoveCourse: (CourseAdjustment) -> Unit,
    onSwapCourses: (CourseAdjustment, CourseAdjustment) -> Unit,
    onMarkDeleted: (CourseAdjustment) -> Unit,
    onDeleteAdjustment: (Long, () -> Unit) -> Unit,
    onBack: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var isSubmitting by remember { mutableStateOf(false) }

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
        existingAdjustment?.targetLocation?.takeIf { it.isNotBlank() }
            ?.let { CourseLocationFormatter.formatDisplay(it) }
            ?: event.displayLocation
    }
    val targetLocationState = rememberTextFieldState(initialTargetLocation)
    var lastAutoLocation by remember { mutableStateOf(initialTargetLocation) }
    var hasUserEditedLocation by remember(event.id, event.adjustmentId) { mutableStateOf(false) }

    val targetLocation = targetLocationState.text.toString()
    LaunchedEffect(targetLocation) {
        if (targetLocation != lastAutoLocation) {
            hasUserEditedLocation = true
        }
    }

    // 保留原排课坐标用于更新或归零删除已有调课记录
    val origWeek = existingAdjustment?.originalWeek ?: currentWeek
    val origDay = existingAdjustment?.originalDay ?: event.day
    val origStartSection = existingAdjustment?.originalStartSection ?: event.startSection
    val origEndSection = existingAdjustment?.originalEndSection ?: event.endSection
    val normalizedEventLocation = event.displayLocation
    val origLoc = existingAdjustment?.originalLocation
        ?.let { CourseLocationFormatter.formatDisplay(it) }
        ?.ifBlank { normalizedEventLocation }
        ?: normalizedEventLocation

    val normalizedTargetLocation = CourseLocationFormatter.formatDisplay(targetLocation).trim()
    val effectiveTargetLocation = normalizedTargetLocation.ifBlank { normalizedEventLocation }

    val isSlotChanged = targetWeek != currentWeek ||
        targetDay != event.day ||
        targetStartSection != event.startSection ||
        targetEndSection != event.endSection
    val isSameAsOriginal = targetWeek == origWeek &&
        targetDay == origDay &&
        targetStartSection == origStartSection &&
        targetEndSection == origEndSection &&
        effectiveTargetLocation == origLoc.trim()
    val isSameAsExisting = existingAdjustment != null &&
        !existingAdjustment.isSuspended &&
        targetWeek == existingAdjustment.targetWeek &&
        targetDay == existingAdjustment.targetDay &&
        targetStartSection == existingAdjustment.targetStartSection &&
        targetEndSection == existingAdjustment.targetEndSection &&
        effectiveTargetLocation == CourseLocationFormatter.formatDisplay(existingAdjustment.targetLocation)
            .ifBlank { normalizedEventLocation }.trim()

    val isMoveRestoringOriginal = mode == CourseAdjustmentMode.MOVE && existingAdjustment != null && isSameAsOriginal
    val isMoveEffectiveChange = (isSlotChanged || effectiveTargetLocation != normalizedEventLocation.trim()) && !isSameAsExisting

    // 实时检测目标时段全部逻辑冲突课程与考试
    val targetConflictCourses = remember(targetWeek, targetDay, targetStartSection, targetEndSection, isSlotChanged) {
        if (!isSlotChanged) emptyList()
        else getCoursesAtSlot(targetWeek, targetDay, targetStartSection, targetEndSection)
    }
    val singleTargetCourse = targetConflictCourses.singleOrNull()

    val targetExamConflict = remember(targetWeek, targetDay, targetStartSection, targetEndSection, isSlotChanged) {
        if (!isSlotChanged) null
        else getExamAtSlot(targetWeek, targetDay, targetStartSection, targetEndSection)
    }
    val sourceExamConflict = remember(currentWeek, mode, singleTargetCourse, event) {
        if (mode != CourseAdjustmentMode.SWAP || singleTargetCourse == null) null
        else getExamAtSlot(currentWeek, event.day, event.startSection, event.endSection)
    }

    // 加载调课记录或切换 SWAP 目标时同步默认地点，不覆盖手动输入
    val expectedAutoLocation = when {
        mode == CourseAdjustmentMode.SWAP && singleTargetCourse != null -> singleTargetCourse.displayLocation
        else -> initialTargetLocation
    }
    LaunchedEffect(expectedAutoLocation, mode, singleTargetCourse?.courseId, existingAdjustment?.id) {
        if (!hasUserEditedLocation && targetLocationState.text.toString() != expectedAutoLocation) {
            lastAutoLocation = expectedAutoLocation
            targetLocationState.edit { replace(0, length, expectedAutoLocation) }
        }
    }

    val isSpanMatched = singleTargetCourse == null ||
        (singleTargetCourse.endSection - singleTargetCourse.startSection) == (event.endSection - event.startSection)
    val isSwapSourceSingle = sourceSlotCourseCount <= 1
    val isSwapTargetValid = targetConflictCourses.size == 1 &&
        singleTargetCourse != null &&
        singleTargetCourse.isAdjustable &&
        isSpanMatched

    val isConfirmEnabled = !isSubmitting && when (mode) {
        CourseAdjustmentMode.MOVE -> when {
            isMoveRestoringOriginal -> true
            !isMoveEffectiveChange -> false
            !isSlotChanged -> true
            else -> targetConflictCourses.isEmpty() && targetExamConflict == null
        }
        CourseAdjustmentMode.SWAP ->
            isSlotChanged && isSwapSourceSingle && isSwapTargetValid &&
                targetExamConflict == null && sourceExamConflict == null
        CourseAdjustmentMode.DELETE -> true
    }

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
    val sectionPresets = buildSectionPresets(isFourSectionSpan = (event.endSection - event.startSection + 1) == 4)
    val origDayStr = if (event.day in 1..7) dayNames[event.day - 1] else stringResource(Res.string.course_pending_location)
    val targetDayStr = if (targetDay in 1..7) dayNames[targetDay - 1] else stringResource(Res.string.course_pending_location)

    val handleConfirm: () -> Unit = {
        val tableId = event.tableId.ifBlank { "default" }
        when (mode) {
            CourseAdjustmentMode.MOVE -> {
                if (isMoveRestoringOriginal) {
                    onDeleteAdjustment(existingAdjustment.id) { onDismissRequest() }
                } else {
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
                        targetLocation = effectiveTargetLocation,
                        isSuspended = false
                    )
                    onMoveCourse(adj)
                    onDismissRequest()
                }
            }
            CourseAdjustmentMode.SWAP -> {
                val conflict = singleTargetCourse
                if (conflict != null) {
                    isSubmitting = true
                    scope.launch {
                        try {
                            val existingAdjB = onLoadAdjustmentForEvent(conflict, targetWeek)
                            val bOrigLoc = existingAdjB?.originalLocation
                                ?.let { CourseLocationFormatter.formatDisplay(it) }
                                ?.ifBlank { conflict.displayLocation }
                                ?: conflict.displayLocation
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
                                id = existingAdjB?.id ?: 0,
                                tableId = tableId,
                                semesterId = currentSemesterId,
                                courseId = conflict.courseId,
                                eventType = conflict.courseType,
                                originalWeek = existingAdjB?.originalWeek ?: targetWeek,
                                originalDay = existingAdjB?.originalDay ?: conflict.day,
                                originalStartSection = existingAdjB?.originalStartSection ?: conflict.startSection,
                                originalEndSection = existingAdjB?.originalEndSection ?: conflict.endSection,
                                originalLocation = bOrigLoc,
                                targetWeek = currentWeek,
                                targetDay = event.day,
                                targetStartSection = event.startSection,
                                targetEndSection = event.endSection,
                                targetLocation = normalizedEventLocation,
                                isSuspended = false
                            )
                            onSwapCourses(adjA, adjB)
                            onDismissRequest()
                        } finally {
                            isSubmitting = false
                        }
                    }
                }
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
                    targetLocation = normalizedEventLocation,
                    isSuspended = true
                )
                onMarkDeleted(adj)
                onDismissRequest()
            }
        }
    }

    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.course_edit_adjust_title),
        insideMargin = DpSize(0.dp, 0.dp),
        startAction = {
            IconButton(onClick = onBack, modifier = Modifier.padding(start = 16.dp)) {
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
                onClick = handleConfirm
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        if (mode == CourseAdjustmentMode.DELETE) MiuixIcons.Symbol.Delete
                        else MiuixIcons.Symbol.Ok
                    ),
                    contentDescription = stringResource(
                        if (mode == CourseAdjustmentMode.DELETE) Res.string.course_edit_mode_delete
                        else Res.string.common_confirm
                    ),
                    tint = if (isConfirmEnabled) {
                        if (mode == CourseAdjustmentMode.DELETE) MiuixTheme.colorScheme.error
                        else MiuixTheme.colorScheme.primary
                    } else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
                )
            }
        },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CurrentCourseSummaryCard(
                event = event,
                currentWeek = currentWeek,
                origDayStr = origDayStr
            )
            AdjustmentModeSelector(
                mode = mode,
                onModeSelected = { selected ->
                    mode = selected
                    hasUserEditedLocation = false
                }
            )

            when (mode) {
                CourseAdjustmentMode.DELETE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .squircleClip(12.dp)
                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.1f))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.course_edit_hint_delete,
                                currentWeek,
                                origDayStr,
                                event.startSection,
                                event.endSection
                            ),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
                CourseAdjustmentMode.MOVE, CourseAdjustmentMode.SWAP -> {
                    TargetSlotPickers(
                        totalWeeks = totalWeeks,
                        targetWeek = targetWeek,
                        targetDay = targetDay,
                        targetStartSection = targetStartSection,
                        targetEndSection = targetEndSection,
                        dayShorts = dayShorts,
                        sectionPresets = sectionPresets,
                        targetLocationState = targetLocationState,
                        onWeekSelected = { targetWeek = it },
                        onDaySelected = { targetDay = it },
                        onSectionSelected = { start, end ->
                            targetStartSection = start
                            targetEndSection = end
                        }
                    )

                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        AdjustmentValidationNotice(
                            mode = mode,
                            isSlotChanged = isSlotChanged,
                            isMoveRestoringOriginal = isMoveRestoringOriginal,
                            isSwapSourceSingle = isSwapSourceSingle,
                            targetConflictCourses = targetConflictCourses,
                            targetExamConflict = targetExamConflict,
                            sourceExamConflict = sourceExamConflict,
                            event = event,
                            targetDayStr = targetDayStr
                        )
                    }
                }
            }

            if (existingAdjustment != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onDeleteAdjustment(existingAdjustment.id) { onDismissRequest() }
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

// 当前待调整课程摘要卡片
@Composable
private fun CurrentCourseSummaryCard(
    event: CourseEventWithMeta,
    currentWeek: Int,
    origDayStr: String
) {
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
}

// 调课处理方式切换条
@Composable
private fun AdjustmentModeSelector(
    mode: CourseAdjustmentMode,
    onModeSelected: (CourseAdjustmentMode) -> Unit
) {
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
                        .clickable { onModeSelected(m) },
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
}

// 目标周次、星期、节次与地点选择器
@Composable
private fun TargetSlotPickers(
    totalWeeks: Int,
    targetWeek: Int,
    targetDay: Int,
    targetStartSection: Int,
    targetEndSection: Int,
    dayShorts: List<Pair<Int, String>>,
    sectionPresets: List<SectionPreset>,
    targetLocationState: TextFieldState,
    onWeekSelected: (Int) -> Unit,
    onDaySelected: (Int) -> Unit,
    onSectionSelected: (Int, Int) -> Unit
) {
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
                        .clickable { onWeekSelected(w) },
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
                        .clickable { onDaySelected(d) },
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
                        .clickable { onSectionSelected(preset.start, preset.end) }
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
}

// 调课校验结果提示条
@Composable
private fun AdjustmentValidationNotice(
    mode: CourseAdjustmentMode,
    isSlotChanged: Boolean,
    isMoveRestoringOriginal: Boolean,
    isSwapSourceSingle: Boolean,
    targetConflictCourses: List<CourseEventWithMeta>,
    targetExamConflict: ExamRecord?,
    sourceExamConflict: ExamRecord?,
    event: CourseEventWithMeta,
    targetDayStr: String
) {
    if (mode == CourseAdjustmentMode.MOVE) {
        when {
            isMoveRestoringOriginal -> ValidationBanner(
                text = stringResource(Res.string.course_edit_hint_move_restore_original),
                bgColor = Color(0xFF10B981).copy(alpha = 0.12f),
                textColor = Color(0xFF059669)
            )
            isSlotChanged && targetExamConflict != null -> ValidationBanner(
                text = stringResource(Res.string.course_edit_hint_exam_conflict, targetExamConflict.courseName),
                bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
                textColor = MiuixTheme.colorScheme.error
            )
            isSlotChanged && targetConflictCourses.isNotEmpty() -> ValidationBanner(
                text = stringResource(Res.string.course_edit_hint_move_invalid, targetConflictCourses.first().inlineTitle),
                bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
                textColor = MiuixTheme.colorScheme.error
            )
            isSlotChanged -> ValidationBanner(
                text = stringResource(Res.string.course_edit_hint_move_valid),
                bgColor = Color(0xFF10B981).copy(alpha = 0.12f),
                textColor = Color(0xFF059669)
            )
        }
        return
    }

    if (mode != CourseAdjustmentMode.SWAP) return
    val singleTarget = targetConflictCourses.singleOrNull()
    val currentSpan = event.endSection - event.startSection + 1
    when {
        !isSwapSourceSingle -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_swap_multi_source),
            bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.error
        )
        !isSlotChanged -> Unit
        targetExamConflict != null -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_exam_conflict, targetExamConflict.courseName),
            bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.error
        )
        sourceExamConflict != null -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_exam_conflict_source, sourceExamConflict.courseName),
            bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.error
        )
        targetConflictCourses.size > 1 -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_swap_multi_target),
            bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.error
        )
        singleTarget == null -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_swap_invalid),
            bgColor = Color(0xFFF59E0B).copy(alpha = 0.12f),
            textColor = Color(0xFFD97706)
        )
        !singleTarget.isAdjustable -> ValidationBanner(
            text = stringResource(Res.string.course_edit_hint_swap_target_unadjustable),
            bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.error
        )
        (singleTarget.endSection - singleTarget.startSection + 1) != currentSpan -> {
            val targetSpan = singleTarget.endSection - singleTarget.startSection + 1
            ValidationBanner(
                text = stringResource(Res.string.course_edit_hint_swap_span_mismatch, currentSpan, targetSpan),
                bgColor = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
                textColor = MiuixTheme.colorScheme.error
            )
        }
        else -> ValidationBanner(
            text = stringResource(
                Res.string.course_edit_hint_swap_valid,
                singleTarget.inlineTitle,
                targetDayStr,
                singleTarget.startSection,
                singleTarget.endSection,
                singleTarget.displayLocation.ifBlank { stringResource(Res.string.course_pending_location) }
            ),
            bgColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
            textColor = MiuixTheme.colorScheme.primary
        )
    }
}

// 统一圆角提示横幅
@Composable
private fun ValidationBanner(
    text: String,
    bgColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .squircleClip(10.dp)
            .background(bgColor)
            .padding(12.dp)
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// 构建 4 节大课与 2 节普通课的标准节次预设
@Composable
private fun buildSectionPresets(isFourSectionSpan: Boolean): List<SectionPreset> = if (isFourSectionSpan) {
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

// 调课节次选项模型
private data class SectionPreset(
    val start: Int,
    val end: Int,
    val label: String
)
