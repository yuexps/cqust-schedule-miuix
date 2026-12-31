package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.background
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.course_pick_color_summary
import top.msfxp.schedule.shared.resources.course_pick_color_title
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 课程调色板选择底部抽屉
@Composable
fun CoursePaletteSubSheet(
    show: Boolean = true,
    event: CourseEventWithMeta,
    courseColors: List<CourseColor>,
    onColorSelected: (Int) -> Unit,
    onBack: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null
) {
    var selectedIdx by remember(event.colorIndex) { mutableIntStateOf(event.colorIndex) }

    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.course_pick_color_title),
        startAction = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(start = 16.dp)
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                    contentDescription = stringResource(Res.string.common_back),
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(Res.string.course_pick_color_summary, event.courseName),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )

            // 4x4 网格
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (row in 0..3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (col in 0..3) {
                            val slotIdx = row * 4 + col
                            val colorItem = courseColors.getOrNull(slotIdx) ?: DefaultCourseColors[0]
                            val isSelected = selectedIdx == slotIdx

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .squircleClip(12.dp)
                                    .background(colorItem.light)
                                    .squircleBorder(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.35f),
                                        cornerRadius = 12.dp
                                    )
                                    .clickable {
                                        selectedIdx = slotIdx
                                        onColorSelected(slotIdx)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${slotIdx + 1}",
                                        style = MiuixTheme.textStyles.footnote2.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
