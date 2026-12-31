package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.CourseAdjustmentWithMeta
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.adjustments_action_clear_all
import top.msfxp.schedule.shared.resources.adjustments_clear_dialog_message
import top.msfxp.schedule.shared.resources.adjustments_clear_dialog_title
import top.msfxp.schedule.shared.resources.adjustments_empty_title
import top.msfxp.schedule.shared.resources.adjustments_original_label
import top.msfxp.schedule.shared.resources.adjustments_restore_single
import top.msfxp.schedule.shared.resources.adjustments_screen_title
import top.msfxp.schedule.shared.resources.adjustments_suspended_desc
import top.msfxp.schedule.shared.resources.adjustments_target_label
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.course_label_classroom
import top.msfxp.schedule.shared.resources.course_pending_location
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.AppGlassCard
import top.msfxp.schedule.util.CourseLocationFormatter
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 调课记录列表子抽屉
@Composable
fun CourseAdjustmentRecordsSubSheet(
    show: Boolean = true,
    adjustments: List<CourseAdjustmentWithMeta>,
    courseColors: List<CourseColor>,
    onDeleteAdjustment: (Long) -> Unit,
    onClearAllAdjustments: () -> Unit,
    onBack: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null
) {
    var showClearDialog by remember { mutableStateOf(false) }

    val dayNames = listOf(
        stringResource(Res.string.day_monday),
        stringResource(Res.string.day_tuesday),
        stringResource(Res.string.day_wednesday),
        stringResource(Res.string.day_thursday),
        stringResource(Res.string.day_friday),
        stringResource(Res.string.day_saturday),
        stringResource(Res.string.day_sunday)
    )

    AppBottomSheet(
        show = show,
        title = stringResource(Res.string.adjustments_screen_title),
        startAction = {
            IconButton(onClick = onBack) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                    contentDescription = stringResource(Res.string.common_back),
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        endAction = {
            if (adjustments.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Clear),
                        contentDescription = stringResource(Res.string.adjustments_action_clear_all)
                    )
                }
            }
        },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            if (adjustments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.adjustments_empty_title),
                        style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 200.dp)
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(adjustments, key = { it.adjustment.id }) { item ->
                        val adj = item.adjustment
                        val origDayStr = if (adj.originalDay in 1..7) dayNames[adj.originalDay - 1] else stringResource(Res.string.course_pending_location)
                        val targetDayStr = if (adj.targetDay in 1..7) dayNames[adj.targetDay - 1] else stringResource(Res.string.course_pending_location)
                        val itemColor = courseColors.getCourseColor(item.colorIndex).light

                        AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(itemColor)
                                        )
                                        Text(
                                            text = item.courseName,
                                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                                            color = MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (item.isPractical && item.projectName.isNotBlank()) {
                                        Text(
                                            text = "(${item.projectName})",
                                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Normal),
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (adj.isSuspended) {
                                        Text(
                                            text = stringResource(
                                                Res.string.adjustments_suspended_desc,
                                                adj.originalWeek,
                                                origDayStr,
                                                adj.originalStartSection,
                                                adj.originalEndSection
                                            ),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        val origLocation = CourseLocationFormatter.formatDisplay(adj.originalLocation)
                                            .ifBlank { stringResource(Res.string.course_label_classroom) }
                                        val targetLocation = CourseLocationFormatter.formatDisplay(adj.targetLocation)
                                            .ifBlank { origLocation }
                                        Text(
                                            text = stringResource(
                                                Res.string.adjustments_original_label,
                                                adj.originalWeek,
                                                origDayStr,
                                                adj.originalStartSection,
                                                adj.originalEndSection,
                                                origLocation
                                            ),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(
                                                Res.string.adjustments_target_label,
                                                adj.targetWeek,
                                                targetDayStr,
                                                adj.targetStartSection,
                                                adj.targetEndSection,
                                                targetLocation
                                            ),
                                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                            color = MiuixTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onDeleteAdjustment(adj.id) },
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                        contentDescription = stringResource(Res.string.adjustments_restore_single),
                                        tint = MiuixTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppDialog(
        show = showClearDialog,
        title = stringResource(Res.string.adjustments_clear_dialog_title),
        summary = stringResource(Res.string.adjustments_clear_dialog_message),
        onDismissRequest = { showClearDialog = false }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppDialogButton(
                onClick = { showClearDialog = false },
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(Res.string.common_cancel))
            }
            AppDialogButton(
                onClick = {
                    onClearAllAdjustments()
                    showClearDialog = false
                },
                role = GlassDialogButtonRole.Destructive,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(Res.string.adjustments_action_clear_all),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
