package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.about_browser_open_failed
import top.msfxp.schedule.shared.resources.about_desc_check_update_checking
import top.msfxp.schedule.shared.resources.about_desc_check_update_idle
import top.msfxp.schedule.shared.resources.about_desc_check_update_latest
import top.msfxp.schedule.shared.resources.about_desc_logs
import top.msfxp.schedule.shared.resources.about_desc_qq_group
import top.msfxp.schedule.shared.resources.about_desc_repo
import top.msfxp.schedule.shared.resources.about_item_check_update
import top.msfxp.schedule.shared.resources.about_item_disclaimer
import top.msfxp.schedule.shared.resources.about_item_logs
import top.msfxp.schedule.shared.resources.about_item_qq_group
import top.msfxp.schedule.shared.resources.about_item_repo
import top.msfxp.schedule.shared.resources.about_qq_group_copied_toast
import top.msfxp.schedule.shared.resources.about_qq_group_copy_label
import top.msfxp.schedule.shared.resources.about_share_action
import top.msfxp.schedule.shared.resources.about_share_text
import top.msfxp.schedule.shared.resources.about_share_title
import top.msfxp.schedule.shared.resources.about_title
import top.msfxp.schedule.shared.resources.about_update_already_latest
import top.msfxp.schedule.shared.resources.about_update_check_failed
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_download
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_later
import top.msfxp.schedule.shared.resources.about_update_has_new
import top.msfxp.schedule.shared.resources.about_version_format
import top.msfxp.schedule.shared.resources.app_name
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.ic_launcher_foreground
import top.msfxp.schedule.shared.resources.login_disclaimer
import top.msfxp.schedule.shared.resources.perm_show_test_features_desc
import top.msfxp.schedule.shared.resources.perm_show_test_features_title
import top.msfxp.schedule.shared.resources.sync_failed_default
import top.msfxp.schedule.ui.settings.AboutViewModel
import top.msfxp.schedule.ui.settings.UpdateCheckState
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val QQ_GROUP_KEY = "rIdKEU42PuQ9p4al09NyyXjRWlm62N_f"
private const val QQ_GROUP_NUMBER = "767082393"
private const val GITHUB_REPO_URL = "https://github.com/yuexps/cqust-schedule-miuix"

// 关于应用二级页面
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToLogs: () -> Unit = {},
    viewModel: AboutViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // 监听检查更新结果反馈
    LaunchedEffect(uiState.checkState) {
        when (uiState.checkState) {
            UpdateCheckState.LATEST -> {
                snackbarHostState.showSnackbar(
                    getString(Res.string.about_update_already_latest, uiState.localVersionName)
                )
            }
            UpdateCheckState.FAILED -> {
                val reason = uiState.errorMessageRes?.let { getString(it) }
                    ?: uiState.errorMessage
                    ?: getString(Res.string.sync_failed_default)
                snackbarHostState.showSnackbar(
                    getString(Res.string.about_update_check_failed, reason)
                )
            }
            else -> {}
        }
    }

    // 监听降级等即时 Toast 提示事件
    LaunchedEffect(Unit) {
        viewModel.toastMessageRes.collect { res ->
            val msg = getString(res)
            PlatformExternalActions.showToast(msg)
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            val shareTitle = stringResource(Res.string.about_share_title)
            val shareText = stringResource(Res.string.about_share_text)
            AppSmallTopAppBar(
                title = stringResource(Res.string.about_title),
                isContentScrolled = listState.canScrollBackward,
                backdrop = backdrop,
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                            contentDescription = stringResource(Res.string.common_back),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                actions = {
                    AppIconButton(
                        onClick = {
                            PlatformExternalActions.shareText(
                                text = shareText,
                                title = shareTitle
                            )
                        }
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Share),
                            contentDescription = stringResource(Res.string.about_share_action),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                end = 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(surfaceColor)
                .overScrollVertical()
                .scrollEndHaptic()
        ) {
            // 头部应用信息
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .border(
                                width = 0.5.dp,
                                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(17.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(Res.drawable.ic_launcher_foreground),
                            contentDescription = stringResource(Res.string.app_name),
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.22f)
                        )
                    }

                    Text(
                        text = stringResource(Res.string.app_name),
                        style = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onSurface
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.about_version_format, uiState.localVersionName),
                            style = MiuixTheme.textStyles.footnote2.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            // 核心功能与链接入口列表
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 开源仓库
                        val browserOpenFailedMsg = stringResource(Res.string.about_browser_open_failed)
                        ArrowPreference(
                            title = stringResource(Res.string.about_item_repo),
                            summary = stringResource(Res.string.about_desc_repo),
                            onClick = {
                                val opened = PlatformExternalActions.openBrowser(GITHUB_REPO_URL)
                                if (!opened) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(browserOpenFailedMsg)
                                    }
                                }
                            }
                        )

                        // 检查更新
                        val updateSummary = when (uiState.checkState) {
                            UpdateCheckState.CHECKING -> stringResource(Res.string.about_desc_check_update_checking)
                            UpdateCheckState.LATEST -> stringResource(Res.string.about_desc_check_update_latest)
                            UpdateCheckState.HAS_NEW_VERSION -> stringResource(
                                Res.string.about_update_has_new,
                                uiState.latestRelease?.tagName.orEmpty()
                            )
                            UpdateCheckState.FAILED -> {
                                val reason = uiState.errorMessageRes?.let { stringResource(it) }
                                    ?: uiState.errorMessage
                                    ?: stringResource(Res.string.sync_failed_default)
                                stringResource(Res.string.about_update_check_failed, reason)
                            }
                            else -> stringResource(Res.string.about_desc_check_update_idle)
                        }

                        ArrowPreference(
                            title = stringResource(Res.string.about_item_check_update),
                            summary = updateSummary,
                            onClick = {
                                viewModel.onCheckUpdateClicked()
                            }
                        )

                        // QQ交流群
                        val qqCopyLabel = stringResource(Res.string.about_qq_group_copy_label)
                        val qqCopiedToast = stringResource(Res.string.about_qq_group_copied_toast)
                        ArrowPreference(
                            title = stringResource(Res.string.about_item_qq_group),
                            summary = stringResource(Res.string.about_desc_qq_group),
                            onClick = {
                                val success = PlatformExternalActions.joinQQGroup(QQ_GROUP_KEY)
                                if (!success) {
                                    PlatformExternalActions.copyToClipboard(
                                        text = QQ_GROUP_NUMBER,
                                        label = qqCopyLabel
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar(qqCopiedToast)
                                    }
                                }
                            }
                        )

                        // 诊断日志
                        ArrowPreference(
                            title = stringResource(Res.string.about_item_logs),
                            summary = stringResource(Res.string.about_desc_logs),
                            onClick = onNavigateToLogs
                        )

                        // 测试功能开关
                        SwitchPreference(
                            title = stringResource(Res.string.perm_show_test_features_title),
                            summary = stringResource(Res.string.perm_show_test_features_desc),
                            checked = uiState.showTestFeatures,
                            onCheckedChange = { viewModel.updateShowTestFeatures(it) }
                        )
                    }
                }
            }

            // 免责声明卡片
            item {
                SmallTitle(text = stringResource(Res.string.about_item_disclaimer))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    val disclaimerRaw = stringResource(Res.string.login_disclaimer)
                    val disclaimerLines = remember(disclaimerRaw) {
                        disclaimerRaw.lines().filter { it.isNotBlank() }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        disclaimerLines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .offset(y = 8.dp)
                                        .clip(CircleShape)
                                        .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f))
                                )
                                Text(
                                    text = line,
                                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 20.sp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 检查到新版本弹窗
        val release = uiState.latestRelease
        AppDialog(
            show = uiState.showUpdateDialog && release != null,
            title = release?.let { stringResource(Res.string.about_update_has_new, it.tagName) },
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
                                .clip(RoundedCornerShape(12.dp))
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
    }
}
