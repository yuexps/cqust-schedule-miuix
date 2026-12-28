package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseAdjustmentWithMeta
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.ScheduleGridCell
import top.msfxp.schedule.data.model.findSectionTimeSlot
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.cell_detail_title_format
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.course_edit_menu_title
import top.msfxp.schedule.shared.resources.course_pending_location
import top.msfxp.schedule.shared.resources.course_section_format
import top.msfxp.schedule.shared.resources.course_sheet_label_location
import top.msfxp.schedule.shared.resources.course_sheet_label_weeks
import top.msfxp.schedule.shared.resources.course_sheet_title_format
import top.msfxp.schedule.shared.resources.course_sheet_title_single
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_number_format
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.shared.resources.exam_detail_title
import top.msfxp.schedule.shared.resources.exam_detail_title_format
import top.msfxp.schedule.shared.resources.map_no_location_toast
import top.msfxp.schedule.shared.resources.map_no_supported_app_toast
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import kotlin.math.absoluteValue

// 详情页条目（考试 > 实践 > 课程）
internal sealed interface CellDetailPage {
    data class Exam(val exam: ExamRecord) : CellDetailPage
    data class Course(val event: CourseEventWithMeta) : CellDetailPage
}

// 课表单元详情抽屉（同格课程、实践与考试统一分页滑动）
@Composable
fun CellDetailSheet(
    cell: ScheduleGridCell?,
    currentWeekNumber: Int = 1,
    totalWeeks: Int = 20,
    currentSemesterId: String = "",
    courseColors: List<CourseColor> = DefaultCourseColors,
    adjustmentsList: List<CourseAdjustmentWithMeta> = emptyList(),
    colorIndexResolver: (ExamRecord) -> Int = { 0 },
    getExamAtSlot: ((Int, Int, Int, Int) -> ExamRecord?)? = null,
    onColorIndexSelected: (String, Int) -> Unit = { _, _ -> },
    onMoveCourse: (CourseAdjustment) -> Unit = {},
    onSwapCourses: (CourseAdjustment, CourseAdjustment) -> Unit = { _, _ -> },
    onMarkDeleted: (CourseAdjustment) -> Unit = {},
    onDeleteAdjustment: (Long) -> Unit = {},
    onClearAllAdjustments: () -> Unit = {},
    onGetAdjustmentForEvent: (suspend (String, String, Int, Int, Int) -> CourseAdjustment?)? = null,
    getCourseAtSlot: ((week: Int, day: Int, startSection: Int, endSection: Int, excludeCourseId: String, excludeStartSection: Int) -> CourseEventWithMeta?)? = null,
    onDismissRequest: () -> Unit
) {
    // 退场动画期间保留上一次非空单元数据，避免内容突然空白
    var cachedCell by remember { mutableStateOf<ScheduleGridCell?>(null) }
    if (cell != null) {
        cachedCell = cell
    }
    val displayCell = cell ?: cachedCell
    val pages = remember(displayCell) {
        if (displayCell == null) emptyList()
        else displayCell.exams.map { CellDetailPage.Exam(it) } +
            displayCell.courses
                .sortedByDescending { it.isPractical }
                .map { CellDetailPage.Course(it) }
    }
    val isSheetVisible = cell != null && pages.isNotEmpty()

    var selectedNavPosition by remember { mutableStateOf<String?>(null) }
    var showEditSheet by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val scrollState = rememberScrollState()
    val currentPage = pages.getOrNull(pagerState.currentPage)
    val currentEvent = (currentPage as? CellDetailPage.Course)?.event
    var currentAdjustment by remember { mutableStateOf<CourseAdjustment?>(null) }

    LaunchedEffect(cell) {
        if (cell != null) {
            pagerState.scrollToPage(0)
            scrollState.scrollTo(0)
        }
    }

    LaunchedEffect(currentEvent, currentWeekNumber, showEditSheet) {
        if (currentEvent != null && onGetAdjustmentForEvent != null) {
            currentAdjustment = onGetAdjustmentForEvent(
                currentEvent.courseId,
                currentEvent.courseType,
                currentWeekNumber,
                currentEvent.day,
                currentEvent.startSection
            )
        }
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

    val sheetTitle = when {
        pages.size == 1 -> if (currentPage is CellDetailPage.Exam) {
            stringResource(Res.string.exam_detail_title)
        } else {
            stringResource(Res.string.course_sheet_title_single)
        }
        pages.all { it is CellDetailPage.Course } -> stringResource(
            Res.string.course_sheet_title_format,
            pagerState.currentPage + 1,
            pages.size
        )
        pages.all { it is CellDetailPage.Exam } -> stringResource(
            Res.string.exam_detail_title_format,
            pagerState.currentPage + 1,
            pages.size
        )
        else -> stringResource(
            Res.string.cell_detail_title_format,
            pagerState.currentPage + 1,
            pages.size
        )
    }

    val noLocationMsg = stringResource(Res.string.map_no_location_toast)
    val noMapAppMsg = stringResource(Res.string.map_no_supported_app_toast)
    val openMap: (String) -> Unit = { loc ->
        val destination = PlatformExternalActions.buildWalkingDestination(loc)
        if (destination == null) {
            PlatformExternalActions.showToast(noLocationMsg)
        } else {
            val availableApps = PlatformExternalActions.getAvailableMapApps()
            when {
                availableApps.isEmpty() -> PlatformExternalActions.showToast(noMapAppMsg)
                availableApps.size == 1 -> PlatformExternalActions.openMapWalkingNavigation(
                    availableApps.first().type,
                    destination
                )
                else -> selectedNavPosition = loc
            }
        }
    }

    AppBottomSheet(
        show = isSheetVisible,
        title = sheetTitle,
        insideMargin = DpSize(0.dp, 0.dp),
        startAction = if (currentEvent != null) {
            {
                IconButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.padding(start = 16.dp)
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                        contentDescription = stringResource(Res.string.common_cancel)
                    )
                }
            }
        } else {
            null
        },
        endAction = if (currentEvent != null) {
            {
                IconButton(
                    onClick = { showEditSheet = true },
                    modifier = Modifier.padding(end = 16.dp)
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                        contentDescription = stringResource(Res.string.course_edit_menu_title)
                    )
                }
            }
        } else {
            null
        },
        onDismissRequest = onDismissRequest,
        onDismissFinished = { cachedCell = null }
    ) {
        if (pages.isNotEmpty()) {
            // 启用垂直滚动以便向下拖拽内容区时通过 NestedScroll 触发抽屉自动收回
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(bottom = 32.dp)
            ) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val item = pages.getOrNull(page) ?: return@HorizontalPager
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                    val scale = lerp(1f, 0.94f, pageOffset)
                    val alpha = lerp(1f, 0.7f, pageOffset)
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                    ) {
                        when (item) {
                            is CellDetailPage.Exam -> ExamDetailPage(
                                exam = item.exam,
                                themeColor = courseColors.getCourseColor(colorIndexResolver(item.exam)).light,
                                currentWeekNumber = currentWeekNumber,
                                dayNames = dayNames,
                                onOpenMap = openMap
                            )
                            is CellDetailPage.Course -> CourseDetailPage(
                                event = item.event,
                                currentWeekNumber = currentWeekNumber,
                                totalWeeks = totalWeeks,
                                courseThemeColor = courseColors.getCourseColor(item.event.colorIndex).light,
                                dayNames = dayNames,
                                onOpenMap = openMap
                            )
                        }
                    }
                }

                if (pages.size > 1) {
                    Spacer(modifier = Modifier.height(16.dp))
                    WormPagerIndicator(
                        pagerState = pagerState,
                        pageCount = pages.size,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // 步行导航地图选择弹窗
    MapChooserDialog(
        show = selectedNavPosition != null,
        rawPosition = selectedNavPosition.orEmpty(),
        onDismissRequest = { selectedNavPosition = null }
    )

    // 课程外观与调课编辑流程
    if (showEditSheet && currentEvent != null) {
        CourseEditFlow(
            event = currentEvent,
            currentWeek = currentWeekNumber,
            totalWeeks = totalWeeks,
            currentSemesterId = currentSemesterId,
            courseColors = courseColors,
            existingAdjustment = currentAdjustment,
            adjustmentsList = adjustmentsList,
            getCourseAtSlot = { w, d, s, e ->
                getCourseAtSlot?.invoke(w, d, s, e, currentEvent.courseId, currentEvent.startSection)
            },
            getExamAtSlot = { w, d, s, e ->
                getExamAtSlot?.invoke(w, d, s, e)
            },
            onMoveCourse = { adj ->
                onMoveCourse(adj)
                showEditSheet = false
            },
            onSwapCourses = { adjA, adjB ->
                onSwapCourses(adjA, adjB)
                showEditSheet = false
            },
            onMarkDeleted = { adj ->
                onMarkDeleted(adj)
                showEditSheet = false
            },
            onDeleteAdjustment = { adjId ->
                onDeleteAdjustment(adjId)
                showEditSheet = false
            },
            onClearAllAdjustments = {
                onClearAllAdjustments()
                showEditSheet = false
            },
            onColorSelected = { newIdx ->
                onColorIndexSelected(currentEvent.courseId, newIdx)
            },
            onDismissRequest = { showEditSheet = false }
        )
    }
}

// 课程详情页内容
@Composable
private fun CourseDetailPage(
    event: CourseEventWithMeta,
    currentWeekNumber: Int,
    totalWeeks: Int,
    courseThemeColor: Color,
    dayNames: List<String>,
    onOpenMap: (String) -> Unit
) {
    val isUnarranged = event.day == 0 || event.startSection == 0
    val dayStr = if (isUnarranged) {
        stringResource(Res.string.course_pending_location)
    } else {
        dayNames.getOrElse(event.day - 1) { stringResource(Res.string.day_number_format, event.day) }
    }
    val activeWeeksSet = event.weeks.toSet()

    val startSlot = findSectionTimeSlot(event.startSection)
    val endSlot = findSectionTimeSlot(event.endSection) ?: startSlot
    val timeRangeStr = if (startSlot != null && endSlot != null) {
        "${startSlot.startTime} - ${endSlot.endTime}"
    } else {
        stringResource(Res.string.course_section_format, event.startSection, event.endSection)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DetailPageMinHeight),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CourseDetailHeader(
            event = event,
            courseThemeColor = courseThemeColor,
            dayStr = dayStr,
            isUnarranged = isUnarranged
        )
        DetailLocationCard(
            label = stringResource(Res.string.course_sheet_label_location),
            locationText = event.displayLocation,
            rawPosition = event.location,
            accentColor = courseThemeColor,
            onOpenMap = onOpenMap
        )
        CourseDetailPropertiesGrid(
            event = event,
            isUnarranged = isUnarranged,
            timeRangeStr = timeRangeStr
        )
        CourseDetailWeeksMatrix(
            label = stringResource(Res.string.course_sheet_label_weeks),
            activeWeeksSet = activeWeeksSet,
            currentWeekNumber = currentWeekNumber,
            totalWeeks = totalWeeks,
            courseThemeColor = courseThemeColor
        )
    }
}
