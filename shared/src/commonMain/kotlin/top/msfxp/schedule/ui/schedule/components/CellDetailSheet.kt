package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.AppMaterialTier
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
import top.msfxp.schedule.shared.resources.course_edit_menu_adjust
import top.msfxp.schedule.shared.resources.course_edit_menu_color
import top.msfxp.schedule.shared.resources.course_edit_menu_records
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
import top.msfxp.schedule.ui.theme.currentMaterialTier
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Clock
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.ColorPicker
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import kotlin.math.absoluteValue

// 跨抽屉与根 BoxScope 共享的编辑玻璃菜单状态
@Stable
class CellDetailEditMenuState(
    val anchor: GlassPopupAnchor
) {
    var show by mutableStateOf(false)
    var entry by mutableStateOf<DropdownEntry?>(null)
    var anchorIcon by mutableStateOf<ImageVector?>(null)
    var sessionId by mutableIntStateOf(0)

    fun resetSession() {
        show = false
        sessionId++
    }
}

@Composable
fun rememberCellDetailEditMenuState(): CellDetailEditMenuState {
    val anchor = rememberGlassPopupAnchor()
    return remember(anchor) { CellDetailEditMenuState(anchor) }
}

// 课程编辑玻璃菜单：挂在根 BoxScope 采样含抽屉场景
@Composable
fun BoxScope.CellDetailEditMenuOverlay(
    state: CellDetailEditMenuState,
    backdrop: Backdrop?
) {
    val entry = state.entry
    val icon = state.anchorIcon
    if (currentMaterialTier() == AppMaterialTier.GLASS && entry != null && icon != null) {
        // 按抽屉会话重建菜单，确保返回监听晚于当前抽屉注册
        key(state.sessionId) {
            GlassIconDropdownMenu(
                show = state.show,
                onDismissRequest = { state.show = false },
                anchor = state.anchor,
                anchorContent = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                },
                entry = entry,
                backdrop = backdrop,
                collapseOnSelection = true
            )
        }
    }
}

// 详情页条目，按考试、实践、课程排序
internal sealed interface CellDetailPage {
    data class Exam(val exam: ExamRecord) : CellDetailPage
    data class Course(val event: CourseEventWithMeta) : CellDetailPage
}

// 课表单元详情抽屉，同格条目统一分页滑动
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
    onDeleteAdjustment: (Long, () -> Unit) -> Unit = { _, onSuccess -> onSuccess() },
    onClearAllAdjustments: () -> Unit = {},
    onGetAdjustmentForEvent: (suspend (CourseEventWithMeta, Int) -> CourseAdjustment?)? = null,
    getCoursesAtSlot: ((week: Int, day: Int, startSection: Int, endSection: Int, sourceEvent: CourseEventWithMeta, sourceWeek: Int) -> List<CourseEventWithMeta>)? = null,
    getLogicalCourseCountAtSlot: ((week: Int, day: Int, startSection: Int, endSection: Int) -> Int)? = null,
    editMenuState: CellDetailEditMenuState? = null,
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
    var editInitialPage by remember { mutableStateOf(CourseEditPage.MENU) }
    var pendingEditPage by remember { mutableStateOf<CourseEditPage?>(null) }
    val useGlassMenu = currentMaterialTier() == AppMaterialTier.GLASS && editMenuState != null
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val scrollState = rememberScrollState()
    val currentPage = pages.getOrNull(pagerState.currentPage)
    val currentEvent = (currentPage as? CellDetailPage.Course)?.event
    var currentAdjustment by remember { mutableStateOf<CourseAdjustment?>(null) }

    LaunchedEffect(cell) {
        if (cell != null) {
            editMenuState?.show = false
            pendingEditPage = null
            pagerState.scrollToPage(0)
            scrollState.scrollTo(0)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        editMenuState?.show = false
    }

    // 等待编辑菜单收起动画结束后再弹出子抽屉，避免动画追尾重叠
    LaunchedEffect(pendingEditPage) {
        val targetPage = pendingEditPage ?: return@LaunchedEffect
        delay(180)
        editInitialPage = targetPage
        showEditSheet = true
        pendingEditPage = null
    }

    LaunchedEffect(currentEvent, currentWeekNumber, showEditSheet) {
        if (currentEvent != null && onGetAdjustmentForEvent != null) {
            currentAdjustment = onGetAdjustmentForEvent(currentEvent, currentWeekNumber)
        } else {
            currentAdjustment = null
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

    val editIconVector = remember { MiuixIcons.Symbol.Edit.toImageVector() }
    val colorIconVector = remember { MiuixIcons.Symbol.ColorPicker.toImageVector() }
    val recordsIconVector = remember { MiuixIcons.Symbol.Clock.toImageVector() }
    val menuColorTitle = stringResource(Res.string.course_edit_menu_color)
    val menuAdjustTitle = stringResource(Res.string.course_edit_menu_adjust)
    val menuRecordsTitle = stringResource(Res.string.course_edit_menu_records)
    val isShadowedTheory = currentEvent != null &&
        !currentEvent.isPractical &&
        displayCell?.courses?.any { it.isPractical && it.courseId == currentEvent.courseId } == true
    val canAdjustCurrent = currentEvent != null && currentEvent.isAdjustable && !isShadowedTheory
    val editMenuEntry = remember(
        canAdjustCurrent,
        menuColorTitle,
        menuAdjustTitle,
        menuRecordsTitle,
    ) {
        DropdownEntry(
            items = buildList {
                add(
                    DropdownItem(
                        text = menuColorTitle,
                        icon = { Icon(colorIconVector, contentDescription = null, modifier = it) },
                        onClick = { pendingEditPage = CourseEditPage.PALETTE }
                    )
                )
                if (canAdjustCurrent) {
                    add(
                        DropdownItem(
                            text = menuAdjustTitle,
                            icon = { Icon(editIconVector, contentDescription = null, modifier = it) },
                            onClick = { pendingEditPage = CourseEditPage.ADJUSTMENT }
                        )
                    )
                }
                add(
                    DropdownItem(
                        text = menuRecordsTitle,
                        icon = { Icon(recordsIconVector, contentDescription = null, modifier = it) },
                        onClick = { pendingEditPage = CourseEditPage.RECORDS }
                    )
                )
            }
        )
    }

    LaunchedEffect(editMenuState, editMenuEntry, editIconVector) {
        if (editMenuState != null) {
            editMenuState.entry = editMenuEntry
            editMenuState.anchorIcon = editIconVector
        }
    }

    AppBottomSheet(
        show = isSheetVisible,
        title = sheetTitle,
        insideMargin = DpSize(0.dp, 0.dp),
        renderInRootScaffold = !useGlassMenu,
        startAction = if (currentEvent != null) {
            {
                IconButton(
                    onClick = {
                        editMenuState?.show = false
                        onDismissRequest()
                    },
                    modifier = Modifier.padding(start = 16.dp)
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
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
                    onClick = {
                        if (useGlassMenu) {
                            editMenuState.show = !editMenuState.show
                        } else {
                            editInitialPage = CourseEditPage.MENU
                            showEditSheet = true
                        }
                    },
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .then(
                            if (useGlassMenu) {
                                Modifier.glassPopupAnchor(
                                    anchor = editMenuState.anchor,
                                    cornerRadius = 20.dp
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                        contentDescription = stringResource(Res.string.course_edit_menu_title),
                        modifier = if (useGlassMenu) {
                            Modifier.glassPopupAnchorContent(editMenuState.anchor)
                        } else {
                            Modifier
                        }
                    )
                }
            }
        } else {
            null
        },
        onDismissRequest = {
            editMenuState?.show = false
            pendingEditPage = null
            onDismissRequest()
        },
        onDismissFinished = {
            editMenuState?.resetSession()
            pendingEditPage = null
            cachedCell = null
        }
    ) {
        if (pages.isNotEmpty()) {
            // 启用垂直滚动以便向下拖拽内容区时通过 NestedScroll 触发抽屉自动收回
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(top = 6.dp, bottom = 32.dp)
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

    // 课程编辑抽屉：常驻挂载并保留上次事件，勿条件卸载
    var cachedEditEvent by remember { mutableStateOf<CourseEventWithMeta?>(null) }
    if (showEditSheet && currentEvent != null) {
        cachedEditEvent = currentEvent
    }
    val editEvent = if (showEditSheet) (currentEvent ?: cachedEditEvent) else cachedEditEvent
    if (editEvent != null) {
        val sourceSlotCourseCount = remember(editEvent, currentWeekNumber) {
            getLogicalCourseCountAtSlot?.invoke(
                currentWeekNumber,
                editEvent.day,
                editEvent.startSection,
                editEvent.endSection
            ) ?: 1
        }
        CourseEditFlow(
            show = showEditSheet && currentEvent != null,
            event = editEvent,
            currentWeek = currentWeekNumber,
            totalWeeks = totalWeeks,
            currentSemesterId = currentSemesterId,
            courseColors = courseColors,
            canAdjust = canAdjustCurrent,
            sourceSlotCourseCount = sourceSlotCourseCount,
            existingAdjustment = currentAdjustment,
            adjustmentsList = adjustmentsList,
            getCoursesAtSlot = { w, d, s, e ->
                getCoursesAtSlot?.invoke(w, d, s, e, editEvent, currentWeekNumber).orEmpty()
            },
            getExamAtSlot = { w, d, s, e ->
                getExamAtSlot?.invoke(w, d, s, e)
            },
            onLoadAdjustmentForEvent = { targetEv, week ->
                onGetAdjustmentForEvent?.invoke(targetEv, week)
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
            onDeleteAdjustment = onDeleteAdjustment,
            onRestoreCurrentSuccess = {
                showEditSheet = false
                onDismissRequest()
            },
            onClearAllAdjustments = {
                onClearAllAdjustments()
            },
            onColorSelected = { newIdx ->
                onColorIndexSelected(editEvent.courseId, newIdx)
            },
            onDismissRequest = { showEditSheet = false },
            onDismissFinished = { cachedEditEvent = null },
            initialPage = editInitialPage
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
