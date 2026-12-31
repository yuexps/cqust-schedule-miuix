package top.msfxp.schedule.ui.schedule

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.ScheduleGridCell
import top.msfxp.schedule.data.model.resolveExamColorIndex
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_download
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_later
import top.msfxp.schedule.shared.resources.about_update_has_new
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.shared.resources.schedule_action_import
import top.msfxp.schedule.shared.resources.schedule_action_settings
import top.msfxp.schedule.shared.resources.schedule_action_sync
import top.msfxp.schedule.shared.resources.schedule_header_date_format
import top.msfxp.schedule.shared.resources.schedule_subtitle_browsing_week
import top.msfxp.schedule.shared.resources.schedule_subtitle_current_week
import top.msfxp.schedule.shared.resources.schedule_subtitle_vacation
import top.msfxp.schedule.shared.resources.schedule_title_week_format
import top.msfxp.schedule.ui.schedule.components.CellDetailEditMenuOverlay
import top.msfxp.schedule.ui.schedule.components.CellDetailSheet
import top.msfxp.schedule.ui.schedule.components.ScheduleGrid
import top.msfxp.schedule.ui.schedule.components.WeekSelectorSheet
import top.msfxp.schedule.ui.schedule.components.rememberCellDetailEditMenuState
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.currentMaterialTier
import top.msfxp.schedule.util.plusWeeks
import top.msfxp.schedule.util.previousOrSameMonday
import top.msfxp.schedule.util.todayLocalDate
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 周课表主界面
@Composable
fun WeeklyScheduleScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: WeeklyScheduleViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
    val updateRelease by viewModel.updateRelease.collectAsState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    val today = remember { todayLocalDate() }
    val thisMonday = remember(today) {
        today.previousOrSameMonday()
    }

    // 待首帧数据就绪后再挂载课表与分页器，并按学期 ID 重建 PagerState 直接落在目标周次
    if (!uiState.isReady) {
        Scaffold(modifier = Modifier.fillMaxSize()) { }
        return
    }

    val dayOfWeekChinese = mapOf(
        DayOfWeek.MONDAY to stringResource(Res.string.day_monday),
        DayOfWeek.TUESDAY to stringResource(Res.string.day_tuesday),
        DayOfWeek.WEDNESDAY to stringResource(Res.string.day_wednesday),
        DayOfWeek.THURSDAY to stringResource(Res.string.day_thursday),
        DayOfWeek.FRIDAY to stringResource(Res.string.day_friday),
        DayOfWeek.SATURDAY to stringResource(Res.string.day_saturday),
        DayOfWeek.SUNDAY to stringResource(Res.string.day_sunday)
    )
    val currentDayOfWeekStr = dayOfWeekChinese[today.dayOfWeek] ?: stringResource(Res.string.day_monday)

    // 监听同步提示反馈
    LaunchedEffect(uiState.syncMessage) {
        uiState.syncMessage?.let { msg ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short
                )
            }
            viewModel.clearSyncMessage()
        }
    }

    var showWeekSelector by remember { mutableStateOf(false) }
    var selectedCell by remember { mutableStateOf<ScheduleGridCell?>(null) }
    val adjustmentsList by viewModel.adjustmentsListFlow.collectAsState()

    key(uiState.currentSemesterId) {
        val safeTotalWeeks = uiState.totalWeeks.coerceAtLeast(1)
        val initialPage = (uiState.currentWeekNumber - 1).coerceIn(0, safeTotalWeeks - 1)
        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { safeTotalWeeks }
        )

        // 当前浏览周次
        val currentBrowsingWeek = pagerState.currentPage + 1
        val isCurrentWeekBrowsing = currentBrowsingWeek == uiState.currentWeekNumber
        val surfaceColor = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
        val wallpaperBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
        val sceneBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
        val editMenuState = rememberCellDetailEditMenuState()
        val materialTier = currentMaterialTier()
        val enableCardWallpaperBlur = uiState.hasCustomWallpaper && materialTier != AppMaterialTier.SOLID

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (materialTier == AppMaterialTier.GLASS && selectedCell != null) {
                    Modifier.layerBackdrop(sceneBackdrop)
                } else {
                    Modifier
                }
            )
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // 仅录制壁纸与课表主体，玻璃顶栏按钮与浮层置于录制层外部以实现真实采样
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {
                // 单独录制壁纸层供课程卡片轻磨砂采样，避免自采样冲突
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (enableCardWallpaperBlur) Modifier.layerBackdrop(wallpaperBackdrop) else Modifier)
                ) {
                    ScheduleWallpaperBackground(
                        wallpaperBitmapFlow = viewModel.wallpaperBitmapFlow,
                        hasCustomWallpaper = uiState.hasCustomWallpaper,
                        wallpaperMaskDim = uiState.wallpaperMaskDim
                    )
                }

                // 课表分页主体
                val gridDensity = uiState.scheduleGridDensity
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(top = gridDensity.headerTopOffsetDp.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        key = { pageIndex -> pageIndex },
                        modifier = Modifier.fillMaxSize()
                    ) { pageIndex ->
                        val pageWeek = pageIndex + 1
                        val pageStartDate = uiState.semesterStartDate
                        val pageMonday = if (pageStartDate != null) {
                            pageStartDate.plusWeeks(pageIndex)
                        } else {
                            thisMonday
                        }
                        val isCurrent = pageWeek == uiState.currentWeekNumber

                        val pageCells = uiState.weekCellsMap[pageWeek] ?: emptyList()
                        val pageUnarranged = uiState.weekUnarrangedMap[pageWeek] ?: emptyList()

                        ScheduleGrid(
                            pageMondayDate = pageMonday,
                            weekNumber = pageWeek,
                            timeSlots = uiState.timeSlots,
                            cells = pageCells,
                            unarrangedCourses = pageUnarranged,
                            isCurrentWeek = isCurrent,
                            courseColors = uiState.courseColors,
                            cardAlpha = uiState.courseCardAlpha,
                            sectionHeight = gridDensity.sectionHeightDp.dp,
                            unarrangedTopPadding = gridDensity.unarrangedTopPaddingDp.dp,
                            showGridLines = uiState.showGridLines,
                            hasCustomWallpaper = uiState.hasCustomWallpaper,
                            wallpaperBackdrop = if (enableCardWallpaperBlur) wallpaperBackdrop else null,
                            onCellClick = { cell ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedCell = cell
                            },
                            onUnarrangedCourseClick = { ev ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedCell = ScheduleGridCell(
                                    day = 0,
                                    startSection = 0,
                                    endSection = 0,
                                    courses = listOf(ev)
                                )
                            }
                        )
                    }
                }
            }

            // 顶部控制栏（位于录制层外部，玻璃按钮实时采样壁纸）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = innerPadding.calculateTopPadding())
                    .padding(horizontal = 16.dp, vertical = uiState.scheduleGridDensity.topBarVerticalPaddingDp.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 周次与日期选择
                Column(
                    modifier = Modifier
                        .squircleClip(10.dp)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showWeekSelector = true
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(
                            Res.string.schedule_header_date_format,
                            today.year,
                            today.month.number,
                            today.day
                        ),
                        style = MiuixTheme.textStyles.title2.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    val browsingWeekStr = stringResource(Res.string.schedule_title_week_format, currentBrowsingWeek)
                    val currentWeekStr = stringResource(Res.string.schedule_title_week_format, uiState.currentWeekNumber)
                    val subtitleText = when {
                        uiState.isVacation -> {
                            stringResource(Res.string.schedule_subtitle_vacation, browsingWeekStr)
                        }
                        isCurrentWeekBrowsing -> {
                            stringResource(Res.string.schedule_subtitle_current_week, browsingWeekStr, currentDayOfWeekStr)
                        }
                        else -> {
                            stringResource(Res.string.schedule_subtitle_browsing_week, browsingWeekStr, currentWeekStr)
                        }
                    }

                    Text(
                        text = subtitleText,
                        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 13.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }

                // 操作按钮区
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 同步导入按钮
                    val syncOnClick = {
                        if (!uiState.isSyncing) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.onImportOrSyncClicked(onNeedLogin = onNavigateToLogin)
                        }
                    }
                    if (uiState.hasCustomWallpaper) {
                        AppIconButton(backdrop = backdrop, onClick = syncOnClick) {
                            SyncActionIcon(isSyncing = uiState.isSyncing, isLoggedIn = uiState.isLoggedIn)
                        }
                    } else {
                        IconButton(onClick = syncOnClick) {
                            SyncActionIcon(isSyncing = uiState.isSyncing, isLoggedIn = uiState.isLoggedIn)
                        }
                    }

                    // 设置按钮
                    val settingsOnClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNavigateToSettings()
                    }
                    if (uiState.hasCustomWallpaper) {
                        AppIconButton(backdrop = backdrop, onClick = settingsOnClick) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Settings),
                                contentDescription = stringResource(Res.string.schedule_action_settings),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = settingsOnClick) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Settings),
                                contentDescription = stringResource(Res.string.schedule_action_settings),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // 周次选择抽屉（置于 Scaffold 内供 OverlayBottomSheet 宿主渲染）
        WeekSelectorSheet(
            show = showWeekSelector,
            totalWeeks = safeTotalWeeks,
            currentWeekNumber = uiState.currentWeekNumber,
            selectedWeek = currentBrowsingWeek,
            weekCourseCountMap = uiState.weekCourseCountMap,
            onWeekSelected = { week ->
                showWeekSelector = false
                scope.launch {
                    pagerState.animateScrollToPage((week - 1).coerceIn(0, safeTotalWeeks - 1))
                }
            },
            onDismissRequest = { showWeekSelector = false }
        )

        // 课表单元详情抽屉（置于 Scaffold 内供 OverlayBottomSheet 宿主渲染）
        CellDetailSheet(
            cell = selectedCell,
            currentWeekNumber = currentBrowsingWeek,
            totalWeeks = uiState.totalWeeks,
            currentSemesterId = uiState.currentSemesterId,
            courseColors = uiState.courseColors,
            adjustmentsList = adjustmentsList,
            colorIndexResolver = { exam ->
                resolveExamColorIndex(exam, uiState.courseColorIndexMap)
            },
            onColorIndexSelected = { courseId, newIndex ->
                viewModel.updateCourseColor(courseId, newIndex)
                selectedCell = selectedCell?.let { cell ->
                    cell.copy(
                        courses = cell.courses.map { ev ->
                            if (ev.courseId == courseId) {
                                ev.copy(colorIndex = newIndex)
                            } else ev
                        }
                    )
                }
            },
            onMoveCourse = { adj ->
                viewModel.moveCourse(adj)
                selectedCell = null
            },
            onSwapCourses = { adjA, adjB ->
                viewModel.swapCourses(adjA, adjB)
                selectedCell = null
            },
            onMarkDeleted = { adj ->
                viewModel.markCourseDeleted(adj)
                selectedCell = null
            },
            onDeleteAdjustment = { adjId ->
                viewModel.deleteAdjustment(adjId)
                selectedCell = null
            },
            onClearAllAdjustments = {
                viewModel.clearAllAdjustments()
            },
            onGetAdjustmentForEvent = { cId, eventType, w, d, s ->
                viewModel.getAdjustmentForEvent(cId, eventType, w, d, s)
            },
            getCourseAtSlot = { w, d, s, e, excludeCourseId, excludeStartSection ->
                viewModel.getCourseAtSlot(
                    week = w,
                    day = d,
                    startSection = s,
                    endSection = e,
                    excludeCourseId = excludeCourseId,
                    excludeStartSection = excludeStartSection
                )
            },
            getExamAtSlot = { w, d, s, e ->
                viewModel.getExamAtSlot(w, d, s, e)
            },
            editMenuState = editMenuState,
            onDismissRequest = { selectedCell = null }
        )

        // 发现新版本主动弹窗（保留组件挂载以支持离场动效与玻璃表面）
        val release = updateRelease
        AppDialog(
            show = showUpdateDialog && release != null,
            title = release?.let { stringResource(Res.string.about_update_has_new, it.tagName) },
            backdrop = backdrop,
            onDismissRequest = { viewModel.dismissUpdateDialog() }
        ) {
            if (release != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    if (!release.body.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .squircleClip(12.dp)
                                .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = release.body.orEmpty().trim(),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppDialogButton(
                            onClick = { viewModel.dismissUpdateDialog() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(Res.string.about_update_dialog_btn_later),
                                style = MiuixTheme.textStyles.button
                            )
                        }
                        AppDialogButton(
                            onClick = {
                                viewModel.executeDownload { message ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(message)
                                    }
                                }
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(Res.string.about_update_dialog_btn_download),
                                style = MiuixTheme.textStyles.button
                            )
                        }
                    }
                }
            }
        }
    }
    CellDetailEditMenuOverlay(
        state = editMenuState,
        backdrop = sceneBackdrop
    )
    }
    }
    }
}

// 课表背景壁纸层
@Composable
private fun ScheduleWallpaperBackground(
    wallpaperBitmapFlow: kotlinx.coroutines.flow.StateFlow<androidx.compose.ui.graphics.ImageBitmap?>,
    hasCustomWallpaper: Boolean,
    wallpaperMaskDim: Float
) {
    val wallpaperBitmap by wallpaperBitmapFlow.collectAsState()
    val wallpaperAlpha by animateFloatAsState(
        targetValue = if (wallpaperBitmap != null && hasCustomWallpaper) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "wallpaper_fade"
    )
    val currentWallpaper = wallpaperBitmap
    if (currentWallpaper != null && wallpaperAlpha > 0f) {
        Image(
            bitmap = currentWallpaper,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = wallpaperAlpha },
            contentScale = ContentScale.Crop
        )
        // 遮罩色随文字反色：深色主题用黑遮罩，浅色主题用白遮罩
        val maskColor = if (MiuixTheme.colorScheme.onSurface.luminance() > 0.5f) Color.Black else Color.White
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(maskColor.copy(alpha = wallpaperMaskDim * wallpaperAlpha))
        )
    }
}

@Composable
private fun SyncActionIcon(
    isSyncing: Boolean,
    isLoggedIn: Boolean,
) {
    if (isSyncing) {
        InfiniteProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = MiuixTheme.colorScheme.primary
        )
    } else {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Download),
            contentDescription = stringResource(
                if (isLoggedIn) Res.string.schedule_action_sync else Res.string.schedule_action_import
            ),
            modifier = Modifier.size(24.dp)
        )
    }
}
