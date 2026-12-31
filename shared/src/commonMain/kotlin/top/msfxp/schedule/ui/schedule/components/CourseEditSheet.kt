package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseAdjustmentWithMeta
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.course_edit_menu_adjust
import top.msfxp.schedule.shared.resources.course_edit_menu_adjust_desc
import top.msfxp.schedule.shared.resources.course_edit_menu_color
import top.msfxp.schedule.shared.resources.course_edit_menu_color_desc
import top.msfxp.schedule.shared.resources.course_edit_menu_records
import top.msfxp.schedule.shared.resources.course_edit_menu_records_desc
import top.msfxp.schedule.shared.resources.course_edit_menu_title
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.AppGlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference

// 调课编辑流程子页面枚举
enum class CourseEditPage {
    MENU,        // 二级页面：菜单导航（课程配色、课程调整、调课记录）
    PALETTE,     // 三级页面 1：课程配色编号选择
    ADJUSTMENT,  // 三级页面 2：课程调整（移动、调换、删除）
    RECORDS      // 三级页面 3：调课记录列表
}

// 调课处理方式模式枚举
enum class CourseAdjustmentMode {
    MOVE,   // 移动（目标坐标不能有课）
    SWAP,   // 调换（目标坐标必须有课，两课互换时段）
    DELETE  // 删除（标记删除/本周停课）
}

// 课程编辑与调整完整流程控制器
@Composable
fun CourseEditFlow(
    show: Boolean = true,
    event: CourseEventWithMeta,
    currentWeek: Int,
    totalWeeks: Int = 20,
    currentSemesterId: String = "",
    courseColors: List<CourseColor>,
    canAdjust: Boolean = event.isAdjustable,
    sourceSlotCourseCount: Int = 1,
    existingAdjustment: CourseAdjustment?,
    adjustmentsList: List<CourseAdjustmentWithMeta> = emptyList(),
    getCoursesAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> List<CourseEventWithMeta>,
    getExamAtSlot: (week: Int, day: Int, startSection: Int, endSection: Int) -> ExamRecord? = { _, _, _, _ -> null },
    onLoadAdjustmentForEvent: suspend (CourseEventWithMeta, Int) -> CourseAdjustment? = { _, _ -> null },
    onMoveCourse: (CourseAdjustment) -> Unit,
    onSwapCourses: (CourseAdjustment, CourseAdjustment) -> Unit,
    onMarkDeleted: (CourseAdjustment) -> Unit,
    onDeleteAdjustment: (Long, () -> Unit) -> Unit,
    onClearAllAdjustments: () -> Unit,
    onColorSelected: (Int) -> Unit,
    onDismissRequest: () -> Unit,
    onRestoreCurrentSuccess: () -> Unit = onDismissRequest,
    onDismissFinished: (() -> Unit)? = null,
    initialPage: CourseEditPage = CourseEditPage.MENU,
) {
    var currentPage by remember(initialPage, show) { mutableStateOf(initialPage) }
    val handleSubPageBack: () -> Unit = {
        if (initialPage == CourseEditPage.MENU) {
            currentPage = CourseEditPage.MENU
        } else {
            onDismissRequest()
        }
    }

    CourseEditMenuSheet(
        show = show && currentPage == CourseEditPage.MENU,
        canAdjust = canAdjust,
        onNavigateToPalette = { currentPage = CourseEditPage.PALETTE },
        onNavigateToAdjustment = { currentPage = CourseEditPage.ADJUSTMENT },
        onNavigateToRecords = { currentPage = CourseEditPage.RECORDS },
        onDismissRequest = onDismissRequest,
        onDismissFinished = { if (!show) onDismissFinished?.invoke() }
    )
    CoursePaletteSubSheet(
        show = show && currentPage == CourseEditPage.PALETTE,
        event = event,
        courseColors = courseColors,
        onColorSelected = onColorSelected,
        onBack = handleSubPageBack,
        onDismissRequest = onDismissRequest,
        onDismissFinished = { if (!show) onDismissFinished?.invoke() }
    )
    CourseAdjustmentSubSheet(
        show = show && currentPage == CourseEditPage.ADJUSTMENT,
        event = event,
        currentWeek = currentWeek,
        totalWeeks = totalWeeks,
        currentSemesterId = currentSemesterId,
        sourceSlotCourseCount = sourceSlotCourseCount,
        existingAdjustment = existingAdjustment,
        getCoursesAtSlot = getCoursesAtSlot,
        getExamAtSlot = getExamAtSlot,
        onLoadAdjustmentForEvent = onLoadAdjustmentForEvent,
        onMoveCourse = onMoveCourse,
        onSwapCourses = onSwapCourses,
        onMarkDeleted = onMarkDeleted,
        onDeleteAdjustment = { adjId, onSuccess ->
            onDeleteAdjustment(adjId) {
                onSuccess()
                onRestoreCurrentSuccess()
            }
        },
        onBack = handleSubPageBack,
        onDismissRequest = onDismissRequest,
        onDismissFinished = { if (!show) onDismissFinished?.invoke() }
    )
    CourseAdjustmentRecordsSubSheet(
        show = show && currentPage == CourseEditPage.RECORDS,
        adjustments = adjustmentsList,
        courseColors = courseColors,
        onDeleteAdjustment = { adjId -> onDeleteAdjustment(adjId) {} },
        onClearAllAdjustments = onClearAllAdjustments,
        onBack = handleSubPageBack,
        onDismissRequest = onDismissRequest,
        onDismissFinished = { if (!show) onDismissFinished?.invoke() }
    )
}

// 二级页面：功能菜单
@Composable
private fun CourseEditMenuSheet(
    show: Boolean,
    canAdjust: Boolean,
    onNavigateToPalette: () -> Unit,
    onNavigateToAdjustment: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null
) {
    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.course_edit_menu_title),
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(Res.string.course_edit_menu_color),
                        summary = stringResource(Res.string.course_edit_menu_color_desc),
                        onClick = onNavigateToPalette
                    )
                    if (canAdjust) {
                        ArrowPreference(
                            title = stringResource(Res.string.course_edit_menu_adjust),
                            summary = stringResource(Res.string.course_edit_menu_adjust_desc),
                            onClick = onNavigateToAdjustment
                        )
                    }
                    ArrowPreference(
                        title = stringResource(Res.string.course_edit_menu_records),
                        summary = stringResource(Res.string.course_edit_menu_records_desc),
                        onClick = onNavigateToRecords
                    )
                }
            }
        }
    }
}
