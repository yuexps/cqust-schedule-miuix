package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.platform.DesktopWidgetType
import top.msfxp.schedule.platform.PlatformConfig
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.personalization_preview_course_1_room
import top.msfxp.schedule.shared.resources.personalization_preview_course_1_title
import top.msfxp.schedule.shared.resources.personalization_preview_course_2_room
import top.msfxp.schedule.shared.resources.personalization_preview_course_2_title
import top.msfxp.schedule.shared.resources.personalization_preview_course_3_room
import top.msfxp.schedule.shared.resources.personalization_preview_course_3_title
import top.msfxp.schedule.shared.resources.widget_preview_compact_desc
import top.msfxp.schedule.shared.resources.widget_preview_compact_title
import top.msfxp.schedule.shared.resources.widget_preview_ios_large_title
import top.msfxp.schedule.shared.resources.widget_preview_ios_medium_title
import top.msfxp.schedule.shared.resources.widget_preview_ios_small_title
import top.msfxp.schedule.shared.resources.widget_preview_label_today
import top.msfxp.schedule.shared.resources.widget_preview_label_tomorrow
import top.msfxp.schedule.shared.resources.widget_preview_sample_brand
import top.msfxp.schedule.shared.resources.widget_preview_sample_date
import top.msfxp.schedule.shared.resources.widget_preview_sample_now
import top.msfxp.schedule.shared.resources.widget_preview_sample_time_1
import top.msfxp.schedule.shared.resources.widget_preview_sample_time_2
import top.msfxp.schedule.shared.resources.widget_preview_sample_time_3
import top.msfxp.schedule.shared.resources.widget_preview_today_desc
import top.msfxp.schedule.shared.resources.widget_preview_today_title
import top.msfxp.schedule.shared.resources.widget_preview_today_tomorrow_desc
import top.msfxp.schedule.shared.resources.widget_preview_today_tomorrow_title
import top.msfxp.schedule.shared.resources.widget_settings_add_to_home
import top.msfxp.schedule.shared.resources.widget_settings_app_group_missing_desc
import top.msfxp.schedule.shared.resources.widget_settings_app_group_missing_title
import top.msfxp.schedule.shared.resources.widget_settings_debug_section
import top.msfxp.schedule.shared.resources.widget_settings_mock_preview
import top.msfxp.schedule.shared.resources.widget_settings_mock_preview_desc
import top.msfxp.schedule.shared.resources.widget_settings_mock_preview_success
import top.msfxp.schedule.shared.resources.widget_settings_pin_requested
import top.msfxp.schedule.shared.resources.widget_settings_pin_unsupported
import top.msfxp.schedule.shared.resources.widget_settings_refresh
import top.msfxp.schedule.shared.resources.widget_settings_refresh_success
import top.msfxp.schedule.shared.resources.widget_settings_restore_real
import top.msfxp.schedule.shared.resources.widget_settings_restore_real_desc
import top.msfxp.schedule.shared.resources.widget_settings_tip_android
import top.msfxp.schedule.shared.resources.widget_settings_tip_ios
import top.msfxp.schedule.shared.resources.widget_settings_tip_title
import top.msfxp.schedule.shared.resources.widget_settings_title
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private enum class WidgetPreviewType {
    TODAY_TOMORROW_4X2,
    TODAY_4X2,
    COMPACT_2X2,
    IOS_LARGE
}

private data class WidgetPreviewPage(
    val type: WidgetPreviewType,
    val titleRes: StringResource,
    val descRes: StringResource
)

// 桌面小部件预览与设置二级页面
@Composable
fun WidgetSettingsScreen(
    onBack: () -> Unit
) {
    val isAndroidWidgetSupported = PlatformConfig.capabilities.supportsDesktopWidget
    val isDataSharingAvailable = remember { PlatformExternalActions.isWidgetDataSharingAvailable() }
    val pages = remember(isAndroidWidgetSupported) {
        if (isAndroidWidgetSupported) {
            listOf(
                WidgetPreviewPage(
                    type = WidgetPreviewType.TODAY_TOMORROW_4X2,
                    titleRes = Res.string.widget_preview_today_tomorrow_title,
                    descRes = Res.string.widget_preview_today_tomorrow_desc
                ),
                WidgetPreviewPage(
                    type = WidgetPreviewType.TODAY_4X2,
                    titleRes = Res.string.widget_preview_today_title,
                    descRes = Res.string.widget_preview_today_desc
                ),
                WidgetPreviewPage(
                    type = WidgetPreviewType.COMPACT_2X2,
                    titleRes = Res.string.widget_preview_compact_title,
                    descRes = Res.string.widget_preview_compact_desc
                )
            )
        } else {
            listOf(
                WidgetPreviewPage(
                    type = WidgetPreviewType.COMPACT_2X2,
                    titleRes = Res.string.widget_preview_ios_small_title,
                    descRes = Res.string.widget_preview_compact_desc
                ),
                WidgetPreviewPage(
                    type = WidgetPreviewType.TODAY_4X2,
                    titleRes = Res.string.widget_preview_ios_medium_title,
                    descRes = Res.string.widget_preview_today_desc
                ),
                WidgetPreviewPage(
                    type = WidgetPreviewType.IOS_LARGE,
                    titleRes = Res.string.widget_preview_ios_large_title,
                    descRes = Res.string.widget_preview_today_tomorrow_desc
                )
            )
        }
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val listState = rememberLazyListState()
    val isContentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val settingsRepository = koinInject<SettingsRepository>()
    val appSettings by settingsRepository.appSettingsFlow.collectAsState()
    val refreshSuccessText = stringResource(Res.string.widget_settings_refresh_success)
    val mockPreviewSuccessText = stringResource(Res.string.widget_settings_mock_preview_success)
    val pinRequestedText = stringResource(Res.string.widget_settings_pin_requested)
    val pinUnsupportedText = stringResource(Res.string.widget_settings_pin_unsupported)

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
            topBar = {
                AppSmallTopAppBar(
                    title = stringResource(Res.string.widget_settings_title),
                    isContentScrolled = isContentScrolled,
                    backdrop = backdrop,
                    navigationIcon = {
                        AppIconButton(onClick = onBack) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                                contentDescription = stringResource(Res.string.common_back),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                overscrollEffect = null,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .appLayerBackdrop(backdrop)
                    .magicOsBackground()
                    .overScrollVertical()
                    .scrollEndHaptic()
            ) {
                // 分页小组件真实比例预览区
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth(),
                            pageSpacing = 12.dp
                        ) { index ->
                            val page = pages[index]
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (page.type == WidgetPreviewType.IOS_LARGE) 260.dp else 186.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when (page.type) {
                                    WidgetPreviewType.TODAY_TOMORROW_4X2 -> TodayTomorrowPreviewWidget()
                                    WidgetPreviewType.TODAY_4X2 -> TodayWidePreviewWidget()
                                    WidgetPreviewType.COMPACT_2X2 -> CompactPreviewWidget()
                                    WidgetPreviewType.IOS_LARGE -> LargePreviewWidget()
                                }
                            }
                        }

                        // 分页指示圆点
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(pages.size) { index ->
                                val isSelected = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .size(width = if (isSelected) 16.dp else 6.dp, height = 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MiuixTheme.colorScheme.primary
                                            else MiuixTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        )
                                )
                            }
                        }

                        // 当前规格名称与说明
                        val currentPage = pages[pagerState.currentPage]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(currentPage.titleRes),
                                style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(currentPage.descRes),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // iOS 签名缺少 App Group 时明确提示原因与解决方式
                if (!isDataSharingAvailable) {
                    item {
                        SmallTitle(text = stringResource(Res.string.widget_settings_app_group_missing_title))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .squircleClip(16.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.widget_settings_app_group_missing_desc),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                // 操作按钮：Android 提供一键添加到桌面 + 刷新，iOS 提供刷新
                if (isDataSharingAvailable) {
                    item {
                        if (isAndroidWidgetSupported) {
                            val activeType = pages[pagerState.currentPage].type
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (PlatformExternalActions.requestRefreshWidgets()) {
                                            scope.launch { snackbarHostState.showSnackbar(refreshSuccessText) }
                                        }
                                    }
                                ) {
                                    Text(text = stringResource(Res.string.widget_settings_refresh))
                                }
                                Button(
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val target = when (activeType) {
                                            WidgetPreviewType.TODAY_TOMORROW_4X2 -> DesktopWidgetType.TODAY_TOMORROW_4X2
                                            WidgetPreviewType.TODAY_4X2 -> DesktopWidgetType.TODAY_4X2
                                            WidgetPreviewType.COMPACT_2X2 -> DesktopWidgetType.COMPACT_2X2
                                            WidgetPreviewType.IOS_LARGE -> null
                                        }
                                        val accepted = target != null && PlatformExternalActions.requestPinWidget(target)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (accepted) pinRequestedText else pinUnsupportedText
                                            )
                                        }
                                    }
                                ) {
                                    Text(text = stringResource(Res.string.widget_settings_add_to_home))
                                }
                            }
                        } else {
                            Button(
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (PlatformExternalActions.requestRefreshWidgets()) {
                                        scope.launch { snackbarHostState.showSnackbar(refreshSuccessText) }
                                    }
                                }
                            ) {
                                Text(text = stringResource(Res.string.widget_settings_refresh))
                            }
                        }
                    }
                }

                // 添加指引说明卡片
                item {
                    SmallTitle(text = stringResource(Res.string.widget_settings_tip_title))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .squircleClip(16.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isAndroidWidgetSupported) Res.string.widget_settings_tip_android
                                else Res.string.widget_settings_tip_ios
                            ),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                // 联调测试分组，开启测试功能且支持共享时显示
                if (isDataSharingAvailable && appSettings.showTestFeatures) {
                    item {
                        SmallTitle(text = stringResource(Res.string.widget_settings_debug_section))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .squircleClip(16.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ArrowPreference(
                                    title = stringResource(Res.string.widget_settings_mock_preview),
                                    summary = stringResource(Res.string.widget_settings_mock_preview_desc),
                                    onClick = {
                                        if (PlatformExternalActions.requestPreviewMockWidgets()) {
                                            scope.launch { snackbarHostState.showSnackbar(mockPreviewSuccessText) }
                                        }
                                    }
                                )
                                ArrowPreference(
                                    title = stringResource(Res.string.widget_settings_restore_real),
                                    summary = stringResource(Res.string.widget_settings_restore_real_desc),
                                    onClick = {
                                        if (PlatformExternalActions.requestRefreshWidgets()) {
                                            scope.launch { snackbarHostState.showSnackbar(refreshSuccessText) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewShell(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .squircleClip(20.dp)
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        content()
    }
}

@Composable
private fun TodayTomorrowPreviewWidget() {
    WidgetPreviewShell(
        modifier = Modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .height(168.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(Res.string.widget_preview_label_today),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                PreviewWidgetRow(
                    title = stringResource(Res.string.personalization_preview_course_1_title),
                    time = stringResource(Res.string.widget_preview_sample_time_1),
                    room = stringResource(Res.string.personalization_preview_course_1_room),
                    accent = DefaultCourseColors[0].light,
                    isActive = true,
                    showStatusBadge = false
                )
                PreviewWidgetRow(
                    title = stringResource(Res.string.personalization_preview_course_2_title),
                    time = stringResource(Res.string.widget_preview_sample_time_2),
                    room = stringResource(Res.string.personalization_preview_course_2_room),
                    accent = DefaultCourseColors[2].light
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.16f))
            )
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(Res.string.widget_preview_label_tomorrow),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
                )
                PreviewWidgetRow(
                    title = stringResource(Res.string.personalization_preview_course_3_title),
                    time = stringResource(Res.string.widget_preview_sample_time_3),
                    room = stringResource(Res.string.personalization_preview_course_3_room),
                    accent = DefaultCourseColors[5].light
                )
            }
        }
    }
}

@Composable
private fun TodayWidePreviewWidget() {
    WidgetPreviewShell(
        modifier = Modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .height(168.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.widget_preview_label_today),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = stringResource(Res.string.widget_preview_sample_date),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
                PreviewWideTimelineRow(
                    title = stringResource(Res.string.personalization_preview_course_1_title),
                    timeRange = stringResource(Res.string.widget_preview_sample_time_1),
                    room = stringResource(Res.string.personalization_preview_course_1_room),
                    accent = DefaultCourseColors[0].light,
                    isActive = true
                )
                PreviewWideTimelineRow(
                    title = stringResource(Res.string.personalization_preview_course_2_title),
                    timeRange = stringResource(Res.string.widget_preview_sample_time_2),
                    room = stringResource(Res.string.personalization_preview_course_2_room),
                    accent = DefaultCourseColors[2].light
                )
            }
        }
    }
}

@Composable
private fun CompactPreviewWidget() {
    WidgetPreviewShell(
        modifier = Modifier.size(168.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.widget_preview_label_today),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = stringResource(Res.string.widget_preview_sample_date),
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                PreviewWidgetRow(
                    title = stringResource(Res.string.personalization_preview_course_1_title),
                    time = stringResource(Res.string.widget_preview_sample_time_1),
                    room = stringResource(Res.string.personalization_preview_course_1_room),
                    accent = DefaultCourseColors[0].light,
                    isActive = true,
                    showStatusBadge = false
                )
                PreviewWidgetRow(
                    title = stringResource(Res.string.personalization_preview_course_2_title),
                    time = stringResource(Res.string.widget_preview_sample_time_2),
                    room = stringResource(Res.string.personalization_preview_course_2_room),
                    accent = DefaultCourseColors[2].light
                )
            }
        }
    }
}

@Composable
private fun LargePreviewWidget() {
    WidgetPreviewShell(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .height(248.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.widget_preview_sample_brand),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                    color = MiuixTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(Res.string.widget_preview_sample_date),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            PreviewWidgetRow(
                title = stringResource(Res.string.personalization_preview_course_1_title),
                time = stringResource(Res.string.widget_preview_sample_time_1),
                room = stringResource(Res.string.personalization_preview_course_1_room),
                accent = DefaultCourseColors[0].light,
                isActive = true
            )
            PreviewWidgetRow(
                title = stringResource(Res.string.personalization_preview_course_2_title),
                time = stringResource(Res.string.widget_preview_sample_time_2),
                room = stringResource(Res.string.personalization_preview_course_2_room),
                accent = DefaultCourseColors[2].light
            )
            PreviewWidgetRow(
                title = stringResource(Res.string.personalization_preview_course_3_title),
                time = stringResource(Res.string.widget_preview_sample_time_3),
                room = stringResource(Res.string.personalization_preview_course_3_room),
                accent = DefaultCourseColors[5].light
            )
        }
    }
}

@Composable
private fun PreviewWideTimelineRow(
    title: String,
    timeRange: String,
    room: String,
    accent: Color,
    isActive: Boolean = false
) {
    val parts = remember(timeRange) { timeRange.split("-", "–").map { it.trim() } }
    val startTime = parts.getOrNull(0).orEmpty()
    val endTime = parts.getOrNull(1).orEmpty()
    val bgColor = if (isActive) {
        MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = startTime,
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MiuixTheme.colorScheme.onSurface
            )
            if (endTime.isNotEmpty()) {
                Text(
                    text = endTime,
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.5.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
                )
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .squircleClip(12.dp)
                .background(bgColor)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = room,
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isActive) {
                Text(
                    text = stringResource(Res.string.widget_preview_sample_now),
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MiuixTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun PreviewWidgetRow(
    title: String,
    time: String,
    room: String,
    accent: Color,
    isActive: Boolean = false,
    showStatusBadge: Boolean = true
) {
    val bgColor = if (isActive) {
        MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .squircleClip(12.dp)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    ),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isActive && showStatusBadge) {
                    Text(
                        text = stringResource(Res.string.widget_preview_sample_now),
                        style = MiuixTheme.textStyles.footnote2.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            Text(
                text = time,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.5.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = room,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.5.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
