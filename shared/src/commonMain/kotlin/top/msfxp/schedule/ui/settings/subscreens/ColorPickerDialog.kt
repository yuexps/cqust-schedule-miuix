package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.toHexArgb
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.common_confirm
import top.msfxp.schedule.shared.resources.personalization_color_dialog_title
import top.msfxp.schedule.shared.resources.personalization_color_reset_slot
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.appGlassCardColor
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.squircle.squircleClip

// 课程颜色编辑抽屉
@Composable
fun ColorPickerDialog(
    show: Boolean,
    slotIndex: Int,
    initialColor: Color,
    defaultColor: CourseColor,
    onDismissRequest: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    var workingColor by remember(show, initialColor) { mutableStateOf(initialColor) }

    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.personalization_color_dialog_title, slotIndex + 1),
        onDismissRequest = onDismissRequest,
        startAction = {
            IconButton(onClick = onDismissRequest) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                    contentDescription = stringResource(Res.string.common_cancel)
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    onConfirm(workingColor)
                    onDismissRequest()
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 色值预览条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .squircleClip(12.dp)
                    .background(appGlassCardColor(MiuixTheme.colorScheme.surfaceVariant))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(workingColor)
                    )
                    Text(
                        text = workingColor.toHexArgb(),
                        style = MiuixTheme.textStyles.title3.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }

                // 恢复默认颜色按钮
                IconButton(
                    onClick = { workingColor = defaultColor.light }
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Clear),
                        contentDescription = stringResource(Res.string.personalization_color_reset_slot)
                    )
                }
            }

            // Miuix 原生调色盘
            ColorPalette(
                color = workingColor,
                onColorChanged = { workingColor = it },
                showPreview = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

