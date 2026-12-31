package top.msfxp.schedule.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.api.AppRelease
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_download
import top.msfxp.schedule.shared.resources.about_update_dialog_btn_later
import top.msfxp.schedule.shared.resources.about_update_force_hint
import top.msfxp.schedule.shared.resources.about_update_force_title
import top.msfxp.schedule.shared.resources.about_update_has_new
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 通用版本更新提示弹窗：常驻挂载并保留上次数据以维持退场动效
@Composable
fun AppUpdateDialog(
    show: Boolean,
    release: AppRelease?,
    onDismissRequest: () -> Unit,
    onDownloadClick: () -> Unit,
    isForceUpdate: Boolean = false,
    backdrop: Backdrop? = LocalBackdrop.current
) {
    var lastRelease by remember { mutableStateOf(release) }
    if (release != null) {
        lastRelease = release
    }
    val displayRelease = release ?: lastRelease
    val dialogTitle = displayRelease?.let {
        if (isForceUpdate) {
            stringResource(Res.string.about_update_force_title, it.tagName)
        } else {
            stringResource(Res.string.about_update_has_new, it.tagName)
        }
    }

    AppDialog(
        show = show && displayRelease != null,
        title = dialogTitle,
        backdrop = backdrop,
        // 强更时拦截空白遮罩与返回键关闭
        onDismissRequest = if (isForceUpdate) {
            {}
        } else {
            onDismissRequest
        }
    ) {
        if (displayRelease != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                if (isForceUpdate) {
                    val hintText = displayRelease.forceUpdateReason.ifBlank {
                        stringResource(Res.string.about_update_force_hint)
                    }
                    Text(
                        text = hintText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                        lineHeight = 20.sp
                    )
                    if (!displayRelease.body.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (!displayRelease.body.isNullOrBlank()) {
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
                            text = displayRelease.body.orEmpty().trim(),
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
                    if (!isForceUpdate) {
                        AppDialogButton(
                            onClick = onDismissRequest,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(Res.string.about_update_dialog_btn_later),
                                style = MiuixTheme.textStyles.button
                            )
                        }
                    }
                    AppDialogButton(
                        onClick = onDownloadClick,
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
