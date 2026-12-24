package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.shared.resources.*
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.LogLevel
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 诊断日志查看二级页面
@Composable
fun DiagnosticLogsScreen(
    onBack: () -> Unit
) {
    val logs by AppLogger.entries.collectAsState()
    val shareTitle = stringResource(Res.string.logs_share_title)
    val shareFailedToast = stringResource(Res.string.logs_share_failed_toast)
    val clearedToast = stringResource(Res.string.logs_cleared_toast)

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(Res.string.logs_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = MiuixIcons.ChevronBackward,
                            contentDescription = stringResource(Res.string.common_back),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                actions = {
                    IconButton(
                        enabled = logs.isNotEmpty(),
                        onClick = {
                            AppLogger.clear()
                            PlatformExternalActions.showToast(clearedToast)
                        }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Delete,
                            contentDescription = stringResource(Res.string.logs_action_clear),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        enabled = logs.isNotEmpty(),
                        onClick = {
                            if (!AppLogger.shareLogFile(shareTitle)) {
                                PlatformExternalActions.showToast(shareFailedToast)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Share,
                            contentDescription = stringResource(Res.string.logs_action_share),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.logs_empty),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        } else {
            SelectionContainer {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs) { entry ->
                        val levelColor = when (entry.level) {
                            LogLevel.ERROR -> Color(0xFFD93025)
                            LogLevel.WARN -> Color(0xFFD97706)
                            LogLevel.INFO -> MiuixTheme.colorScheme.onSurface
                            LogLevel.DEBUG -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = entry.format(),
                                style = MiuixTheme.textStyles.footnote2.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                ),
                                color = levelColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
