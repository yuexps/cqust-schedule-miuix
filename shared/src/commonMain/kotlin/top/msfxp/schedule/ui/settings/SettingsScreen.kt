package top.msfxp.schedule.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.common_confirm
import top.msfxp.schedule.shared.resources.common_day_suffix
import top.msfxp.schedule.shared.resources.common_monday_format
import top.msfxp.schedule.shared.resources.common_month_suffix
import top.msfxp.schedule.shared.resources.common_year_suffix
import top.msfxp.schedule.shared.resources.school_name
import top.msfxp.schedule.shared.resources.settings_auto_calibrate_monday_hint
import top.msfxp.schedule.shared.resources.settings_avatar_default
import top.msfxp.schedule.shared.resources.settings_current_semester_entry
import top.msfxp.schedule.shared.resources.settings_desc_about
import top.msfxp.schedule.shared.resources.settings_desc_calendar_sync
import top.msfxp.schedule.shared.resources.settings_desc_class_automation
import top.msfxp.schedule.shared.resources.settings_desc_permission_management
import top.msfxp.schedule.shared.resources.settings_desc_personalization
import top.msfxp.schedule.shared.resources.settings_desc_pre_class_reminder
import top.msfxp.schedule.shared.resources.settings_desc_widgets
import top.msfxp.schedule.shared.resources.settings_dialog_logout_message
import top.msfxp.schedule.shared.resources.settings_dialog_logout_title
import top.msfxp.schedule.shared.resources.settings_dialog_set_start_date
import top.msfxp.schedule.shared.resources.settings_item_about
import top.msfxp.schedule.shared.resources.settings_item_calendar_sync
import top.msfxp.schedule.shared.resources.settings_item_class_automation
import top.msfxp.schedule.shared.resources.settings_item_permission_management
import top.msfxp.schedule.shared.resources.settings_item_personalization
import top.msfxp.schedule.shared.resources.settings_item_pre_class_reminder
import top.msfxp.schedule.shared.resources.settings_item_start_date
import top.msfxp.schedule.shared.resources.settings_item_widgets
import top.msfxp.schedule.shared.resources.settings_login_prompt
import top.msfxp.schedule.shared.resources.settings_login_sub_prompt
import top.msfxp.schedule.shared.resources.settings_overview_entry
import top.msfxp.schedule.shared.resources.settings_section_about
import top.msfxp.schedule.shared.resources.settings_section_general
import top.msfxp.schedule.shared.resources.settings_section_notifications
import top.msfxp.schedule.shared.resources.settings_semester_code_format
import top.msfxp.schedule.shared.resources.settings_semester_display_format
import top.msfxp.schedule.shared.resources.settings_sheet_switch_semester
import top.msfxp.schedule.shared.resources.settings_title
import top.msfxp.schedule.ui.theme.appThemeDimens
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.MagicOsSectionTitle
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.msfxp.schedule.ui.theme.magicOsCardSurface
import top.msfxp.schedule.ui.theme.magicOsHeroBrush
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.ui.theme.appGlassCardColor
import top.msfxp.schedule.ui.theme.isMagicOsDark
import top.msfxp.schedule.ui.theme.isMagicOsTheme
import top.msfxp.schedule.util.daysInMonth
import top.msfxp.schedule.util.formatYmd
import top.msfxp.schedule.util.previousOrSameMonday
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Calendar1
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.DoNotDisturb
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Shield
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Widget
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

// 设置主界面
@Composable
fun SettingsScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToOverview: () -> Unit,
    onNavigateToPreClassReminder: () -> Unit,
    onNavigateToCalendarSync: () -> Unit,
    onNavigateToClassAutomation: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onNavigateToPersonalization: () -> Unit,
    onNavigateToWidgets: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showSetDateDialog by remember { mutableStateOf(false) }
    var showSemesterPickerSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.syncMessage) {
        uiState.syncMessage?.let { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
            viewModel.clearSyncMessage()
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()
    val isContentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Scaffold(
        snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
        topBar = {
            AppSmallTopAppBar(
                title = stringResource(Res.string.settings_title),
                isContentScrolled = isContentScrolled,
                backdrop = backdrop,
                navigationIcon = {
                    if (onBack != null) {
                        AppIconButton(onClick = onBack) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                                contentDescription = stringResource(Res.string.common_back),
                                modifier = Modifier.size(24.dp)
                            )
                        }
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
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .appLayerBackdrop(backdrop)
                .magicOsBackground()
                .overScrollVertical()
                .scrollEndHaptic()
        ) {
            // 用户信息卡片
            item {
                UserProfileCard(
                    settings = uiState.appSettings,
                    onNavigateToLogin = onNavigateToLogin,
                    onLogoutClick = { showLogoutDialog = true }
                )
            }

            // 统计与学期卡片
            item {
                OverviewAndSemesterCard(
                    courseCount = uiState.courseCount,
                    currentSemester = uiState.currentSemester,
                    onNavigateToOverview = onNavigateToOverview,
                    onSemesterClick = {
                        if (uiState.availableSemesters.isNotEmpty()) {
                            showSemesterPickerSheet = true
                        } else if (!uiState.appSettings.isLoggedIn) {
                            onNavigateToLogin()
                        }
                    }
                )
            }

            // 课表常规设置
            item {
                GeneralSettingsSection(
                    startDate = uiState.currentSemester.effectiveStartDate.toString(),
                    onStartDateClick = { showSetDateDialog = true },
                    onPersonalizationClick = onNavigateToPersonalization,
                    onWidgetsClick = onNavigateToWidgets
                )
            }

            // 通知与自动化
            item {
                AutomationSettingsSection(
                    onPreClassReminderClick = onNavigateToPreClassReminder,
                    onCalendarSyncClick = onNavigateToCalendarSync,
                    onClassAutomationClick = onNavigateToClassAutomation,
                    onPermissionsClick = onNavigateToPermissions
                )
            }

            // 关于
            item {
                AboutSection(onAboutClick = onNavigateToAbout)
            }
        }

        // 退出登录确认弹窗
        LogoutConfirmDialog(
            show = showLogoutDialog,
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout(onNavigateToLogin)
            },
            onDismiss = { showLogoutDialog = false }
        )

        // 学期选择抽屉
        SemesterPickerBottomSheet(
            show = showSemesterPickerSheet && uiState.availableSemesters.isNotEmpty(),
            uiState = uiState,
            onSelectSemester = { semId ->
                viewModel.switchSemester(
                    semesterId = semId,
                    onNeedLogin = onNavigateToLogin,
                    onFinished = { showSemesterPickerSheet = false }
                )
            },
            onDismiss = {
                if (uiState.switchingSemesterId == null) {
                    showSemesterPickerSheet = false
                }
            }
        )

        // 行课起始日期设置抽屉
        StartDatePickerDialog(
            show = showSetDateDialog,
            initialDate = uiState.currentSemester.effectiveStartDate,
            onConfirm = { mondayDate ->
                val formatted = mondayDate.formatYmd()
                viewModel.updateSemesterStartDate(formatted)
                showSetDateDialog = false
            },
            onDismiss = { showSetDateDialog = false }
        )
    }
    }
}

// 荣耀账号风格的蓝调渐变信息卡
@Composable
private fun UserProfileCard(
    settings: top.msfxp.schedule.data.model.AppSettings,
    onNavigateToLogin: () -> Unit,
    onLogoutClick: () -> Unit
) {
    if (!isMagicOsTheme()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .squircleClip(appThemeDimens().profileCorner)
                .clickable(
                    enabled = !settings.isLoggedIn || settings.studentId.isBlank(),
                    onClick = onNavigateToLogin
                ),
            cornerRadius = appThemeDimens().cardCorner
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (settings.isLoggedIn && settings.studentName.isNotBlank()) {
                            settings.studentName.take(1)
                        } else if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                            settings.studentId.takeLast(2)
                        } else {
                            stringResource(Res.string.settings_avatar_default)
                        },
                        style = MiuixTheme.textStyles.title2.copy(
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onPrimary
                        )
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = settings.studentName.ifBlank { settings.studentId },
                                style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            if (settings.studentName.isNotBlank()) {
                                Text(
                                    text = "(${settings.studentId})",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1
                                )
                            }
                        }
                        if (settings.major.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = settings.major,
                                    style = MiuixTheme.textStyles.footnote2.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = MiuixTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(Res.string.school_name),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(Res.string.settings_login_prompt),
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(Res.string.settings_login_sub_prompt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
                if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                    IconButton(onClick = onLogoutClick) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Import),
                            contentDescription = stringResource(Res.string.settings_dialog_logout_title),
                            modifier = Modifier.size(24.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
            }
        }
        return
    }
    val heroShape = RoundedCornerShape(appThemeDimens().profileCorner)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(magicOsHeroBrush())
            .clickable(
                enabled = !settings.isLoggedIn || settings.studentId.isBlank(),
                onClick = onNavigateToLogin
            )
    ) {
        // 低对比度圆形光斑营造 MagicOS 壁纸般的空间层次
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(148.dp)
                .background(Color.White.copy(alpha = 0.09f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(104.dp)
                .background(Color(0xFFB7C8FF).copy(alpha = 0.11f), CircleShape)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 通透的玻璃头像徽章
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f))
                    .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (settings.isLoggedIn && settings.studentName.isNotBlank()) {
                        settings.studentName.take(1)
                    } else if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                        settings.studentId.takeLast(2)
                    } else {
                        stringResource(Res.string.settings_avatar_default)
                    },
                    style = MiuixTheme.textStyles.title2.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
            }

            // 用户与学籍信息
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = settings.studentName.ifBlank { settings.studentId },
                            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1
                        )
                        if (settings.studentName.isNotBlank()) {
                            Text(
                                text = "(${settings.studentId})",
                                style = MiuixTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                    }
                    if (settings.major.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = settings.major,
                                style = MiuixTheme.textStyles.footnote2.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp
                                ),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(Res.string.school_name),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                } else {
                    Text(
                        text = stringResource(Res.string.settings_login_prompt),
                        style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = stringResource(Res.string.settings_login_sub_prompt),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                }
            }

            if (settings.isLoggedIn && settings.studentId.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                        .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                        .clickable(onClick = onLogoutClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Import),
                        contentDescription = stringResource(Res.string.settings_dialog_logout_title),
                        modifier = Modifier.size(21.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

// 课程总览与学期卡片
@Composable
private fun OverviewAndSemesterCard(
    courseCount: Int,
    currentSemester: top.msfxp.schedule.data.model.Semester?,
    onNavigateToOverview: () -> Unit,
    onSemesterClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .magicOsCardSurface(),
        cornerRadius = appThemeDimens().cardCorner
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 已同步课程总览
            Column(
                modifier = Modifier
                    .weight(1f)
                    .squircleClip(12.dp)
                    .clickable { onNavigateToOverview() }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.height(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$courseCount",
                        style = MiuixTheme.textStyles.title2.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.settings_overview_entry),
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            // 垂直分割线
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(38.dp)
                    .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.7f))
            )

            // 当前学期信息
            Column(
                modifier = Modifier
                    .weight(1f)
                    .squircleClip(12.dp)
                    .clickable(onClick = onSemesterClick)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val semesterShortTitle = when {
                    currentSemester != null && currentSemester.name.isNotBlank() && currentSemester.name.length <= 4 ->
                        "${currentSemester.schoolYear}-${currentSemester.name}"
                    currentSemester != null && currentSemester.schoolYear.isNotBlank() -> currentSemester.schoolYear
                    currentSemester != null -> currentSemester.label
                    else -> "-"
                }

                Box(
                    modifier = Modifier.height(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = semesterShortTitle,
                        style = MiuixTheme.textStyles.title2.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.settings_current_semester_entry),
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

// 设置项前置图标：柔和彩色底配发光线条，统一 MagicOS 控制中心气质
@Composable
private fun MagicSettingIcon(
    symbol: VariableSymbol,
    lightTint: Color,
    darkTint: Color = lightTint
) {
    if (!isMagicOsTheme()) return
    val dark = isMagicOsDark()
    val tint = if (dark) darkTint else lightTint
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = if (dark) 0.18f else 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

// 课表常规设置分组
@Composable
private fun GeneralSettingsSection(
    startDate: String,
    onStartDateClick: () -> Unit,
    onPersonalizationClick: () -> Unit,
    onWidgetsClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MagicOsSectionTitle(text = stringResource(Res.string.settings_section_general))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .magicOsCardSurface(),
            cornerRadius = appThemeDimens().cardCorner
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(Res.string.settings_item_start_date),
                    summary = "$startDate ${stringResource(Res.string.common_monday_format)}",
                    startAction = {
                        MagicSettingIcon(
                            symbol = MiuixIcons.Symbol.Calendar1,
                            lightTint = Color(0xFF2C65F5),
                            darkTint = Color(0xFF8BB0FF)
                        )
                    },
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    onClick = onStartDateClick
                )

                ArrowPreference(
                    title = stringResource(Res.string.settings_item_personalization),
                    summary = stringResource(Res.string.settings_desc_personalization),
                    startAction = {
                        MagicSettingIcon(
                            symbol = MiuixIcons.Symbol.Theme,
                            lightTint = Color(0xFF7C5CE5),
                            darkTint = Color(0xFFB8A4FF)
                        )
                    },
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    onClick = onPersonalizationClick
                )

                val showWidgetEntry = remember {
                    top.msfxp.schedule.platform.PlatformExternalActions.isWidgetExtensionAvailable()
                }
                if (showWidgetEntry) {
                    ArrowPreference(
                        title = stringResource(Res.string.settings_item_widgets),
                        summary = stringResource(Res.string.settings_desc_widgets),
                        startAction = {
                            MagicSettingIcon(
                                symbol = MiuixIcons.Symbol.Widget,
                                lightTint = Color(0xFF0C9B92),
                                darkTint = Color(0xFF65DDD2)
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onWidgetsClick
                    )
                }
            }
        }
    }
}

// 通知与自动化设置分组
@Composable
private fun AutomationSettingsSection(
    onPreClassReminderClick: () -> Unit,
    onCalendarSyncClick: () -> Unit,
    onClassAutomationClick: () -> Unit,
    onPermissionsClick: () -> Unit
) {
    val capabilities = top.msfxp.schedule.platform.PlatformConfig.capabilities
    val hasAnyItem = capabilities.supportsPreClassReminder ||
        capabilities.supportsCalendarSync ||
        capabilities.supportsClassAutomation ||
        capabilities.supportsPermissionManagement
    if (!hasAnyItem) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MagicOsSectionTitle(text = stringResource(Res.string.settings_section_notifications))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .magicOsCardSurface(),
            cornerRadius = appThemeDimens().cardCorner
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (capabilities.supportsPreClassReminder) {
                    ArrowPreference(
                        title = stringResource(Res.string.settings_item_pre_class_reminder),
                        summary = stringResource(Res.string.settings_desc_pre_class_reminder),
                        startAction = {
                            MagicSettingIcon(
                                symbol = MiuixIcons.Symbol.Notifications,
                                lightTint = Color(0xFFD98200),
                                darkTint = Color(0xFFFFC56B)
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onPreClassReminderClick
                    )
                }

                if (capabilities.supportsCalendarSync) {
                    ArrowPreference(
                        title = stringResource(Res.string.settings_item_calendar_sync),
                        summary = stringResource(Res.string.settings_desc_calendar_sync),
                        startAction = {
                            MagicSettingIcon(
                                symbol = MiuixIcons.Symbol.Calendar1,
                                lightTint = Color(0xFFD8547A),
                                darkTint = Color(0xFFFF9EBC)
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onCalendarSyncClick
                    )
                }

                if (capabilities.supportsClassAutomation) {
                    ArrowPreference(
                        title = stringResource(Res.string.settings_item_class_automation),
                        summary = stringResource(Res.string.settings_desc_class_automation),
                        startAction = {
                            MagicSettingIcon(
                                symbol = MiuixIcons.Symbol.DoNotDisturb,
                                lightTint = Color(0xFF5369E8),
                                darkTint = Color(0xFF9BAEFF)
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onClassAutomationClick
                    )
                }

                if (capabilities.supportsPermissionManagement) {
                    ArrowPreference(
                        title = stringResource(Res.string.settings_item_permission_management),
                        summary = stringResource(Res.string.settings_desc_permission_management),
                        startAction = {
                            MagicSettingIcon(
                                symbol = MiuixIcons.Symbol.Shield,
                                lightTint = Color(0xFF139775),
                                darkTint = Color(0xFF72DDBB)
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onPermissionsClick
                    )
                }
            }
        }
    }
}

// 关于应用设置分组
@Composable
private fun AboutSection(onAboutClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MagicOsSectionTitle(text = stringResource(Res.string.settings_section_about))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .magicOsCardSurface(),
            cornerRadius = appThemeDimens().cardCorner
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(Res.string.settings_item_about),
                    summary = stringResource(Res.string.settings_desc_about),
                    startAction = {
                        MagicSettingIcon(
                            symbol = MiuixIcons.Symbol.Info,
                            lightTint = Color(0xFF66758C),
                            darkTint = Color(0xFFA9B6CA)
                        )
                    },
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    onClick = onAboutClick
                )
            }
        }
    }
}

// 退出登录确认弹窗
@Composable
private fun LogoutConfirmDialog(
    show: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AppDialog(
        show = show,
        title = stringResource(Res.string.settings_dialog_logout_title),
        summary = stringResource(Res.string.settings_dialog_logout_message),
        onDismissRequest = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(Res.string.common_cancel),
                    style = MiuixTheme.textStyles.button
                )
            }
            AppDialogButton(
                onClick = onConfirm,
                role = GlassDialogButtonRole.Destructive,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(Res.string.settings_dialog_logout_title),
                    style = MiuixTheme.textStyles.button
                )
            }
        }
    }
}

// 学期选择抽屉
@Composable
private fun SemesterPickerBottomSheet(
    show: Boolean,
    uiState: SettingsUiState,
    onSelectSemester: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.settings_sheet_switch_semester),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.availableSemesters.forEach { sem ->
                val isSelected = sem.id == uiState.currentSemester?.id
                val isSwitchingThis = sem.id == uiState.switchingSemesterId
                val displayName = if (sem.schoolYear.isNotBlank() && sem.name.isNotBlank()) {
                    stringResource(Res.string.settings_semester_display_format, sem.schoolYear, sem.name)
                } else {
                    sem.label.ifBlank { sem.id }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleClip(14.dp)
                        .background(
                            if (isSelected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant)
                        )
                        .clickable(enabled = uiState.switchingSemesterId == null) {
                            if (isSelected) {
                                onDismiss()
                            } else {
                                onSelectSemester(sem.id)
                            }
                        }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MiuixTheme.textStyles.body1.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(Res.string.settings_semester_code_format, sem.id),
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (isSelected) MiuixTheme.colorScheme.primary.copy(alpha = 0.8f) else MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                        if (isSwitchingThis) {
                            Spacer(modifier = Modifier.width(8.dp))
                            InfiniteProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MiuixTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

// 行课起始日期设置抽屉
@Composable
private fun StartDatePickerDialog(
    show: Boolean,
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedYear by remember(show, initialDate) { mutableIntStateOf(initialDate.year) }
    var selectedMonth by remember(show, initialDate) { mutableIntStateOf(initialDate.month.number) }
    var selectedDay by remember(show, initialDate) { mutableIntStateOf(initialDate.day) }

    val maxDaysInMonth = remember(selectedYear, selectedMonth) {
        try {
            daysInMonth(selectedYear, selectedMonth)
        } catch (_: Exception) {
            31
        }
    }

    LaunchedEffect(maxDaysInMonth) {
        if (selectedDay > maxDaysInMonth) {
            selectedDay = maxDaysInMonth
        }
    }

    val pickedDate = remember(selectedYear, selectedMonth, selectedDay) {
        try {
            LocalDate(selectedYear, selectedMonth, selectedDay)
        } catch (_: Exception) {
            null
        }
    }

    val calculatedMonday = remember(pickedDate) {
        pickedDate?.previousOrSameMonday()
    }

    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.settings_dialog_set_start_date),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                    contentDescription = stringResource(Res.string.common_cancel)
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    if (calculatedMonday != null) {
                        onConfirm(calculatedMonday)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(Res.string.common_confirm)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 年月日滚轮选择器
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 年
                    Row(
                        modifier = Modifier.weight(1.25f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        NumberPicker(
                            value = selectedYear,
                            onValueChange = { selectedYear = it },
                            range = 2020..2035,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(Res.string.common_year_suffix),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 2.dp, end = 4.dp)
                        )
                    }

                    // 月
                    Row(
                        modifier = Modifier.weight(1.0f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        NumberPicker(
                            value = selectedMonth,
                            onValueChange = { selectedMonth = it },
                            range = 1..12,
                            wrapAround = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(Res.string.common_month_suffix),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 2.dp, end = 4.dp)
                        )
                    }

                    // 日
                    Row(
                        modifier = Modifier.weight(1.0f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        NumberPicker(
                            value = selectedDay,
                            onValueChange = { selectedDay = it },
                            range = 1..maxDaysInMonth,
                            wrapAround = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(Res.string.common_day_suffix),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                    }
                }
            }

            // 自动校准周一提示
            if (calculatedMonday != null) {
                val formattedMonday = calculatedMonday.formatYmd()
                Text(
                    text = stringResource(Res.string.settings_auto_calibrate_monday_hint, formattedMonday),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
