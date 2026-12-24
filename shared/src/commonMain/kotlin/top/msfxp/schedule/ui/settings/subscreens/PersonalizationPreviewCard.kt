package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.ScheduleGridCell
import top.msfxp.schedule.data.model.TimeSlot
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.shared.resources.schedule_action_import
import top.msfxp.schedule.shared.resources.schedule_action_settings
import top.msfxp.schedule.shared.resources.schedule_header_date_format
import top.msfxp.schedule.shared.resources.schedule_subtitle_current_week
import top.msfxp.schedule.shared.resources.schedule_title_week_format
import top.msfxp.schedule.ui.schedule.components.ScheduleGrid
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.LocalMaterialTier
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.msfxp.schedule.util.todayLocalDate
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PreviewDensityScale = 0.76f

// 个性化沉浸式编辑器预览画布（等比缩放并复用真实顶栏与 ScheduleGrid）
@Composable
internal fun PersonalizationPreviewCard(
    pageMondayDate: LocalDate,
    weekNumber: Int,
    timeSlots: List<TimeSlot>,
    cells: List<ScheduleGridCell>,
    unarrangedCourses: List<CourseEventWithMeta>,
    wallpaperBitmap: ImageBitmap?,
    hasCustomWallpaper: Boolean,
    materialTier: AppMaterialTier,
    showGridLines: Boolean,
    maskDim: Float,
    cardAlpha: Float,
    courseColors: List<CourseColor>,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MiuixTheme.colorScheme.surface
    val isDark = MiuixTheme.colorScheme.onSurface.luminance() > 0.5f
    val enableCardWallpaperBlur = hasCustomWallpaper && wallpaperBitmap != null && materialTier == AppMaterialTier.GLASS
    val previewBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val baseDensity = LocalDensity.current
    val previewDensity = Density(
        density = baseDensity.density * PreviewDensityScale,
        fontScale = baseDensity.fontScale
    )

    val today = todayLocalDate()
    val weekdayRes = listOf(
        Res.string.day_monday,
        Res.string.day_tuesday,
        Res.string.day_wednesday,
        Res.string.day_thursday,
        Res.string.day_friday,
        Res.string.day_saturday,
        Res.string.day_sunday
    )
    val weekdayText = stringResource(weekdayRes.getOrElse(today.isoDayOfWeekNumber - 1) { Res.string.day_monday })
    val dateText = stringResource(Res.string.schedule_header_date_format, today.year, today.month.number, today.day)
    val weekText = stringResource(Res.string.schedule_title_week_format, weekNumber)
    val subtitleText = stringResource(Res.string.schedule_subtitle_current_week, weekText, weekdayText)

    CompositionLocalProvider(LocalMaterialTier provides materialTier) {
        Box(
            modifier = modifier
                .squircleClip(28.dp)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(28.dp)
                )
        ) {
            // 背景采样层：真实壁纸 + 实时遮罩
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (enableCardWallpaperBlur) Modifier.layerBackdrop(previewBackdrop) else Modifier)
                    .background(surfaceColor)
            ) {
                if (hasCustomWallpaper && wallpaperBitmap != null) {
                    Image(
                        bitmap = wallpaperBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    val maskColor = if (isDark) Color.Black else Color.White
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(maskColor.copy(alpha = maskDim))
                    )
                }
            }

            // 前景：按比例缩小渲染的真实课表首页
            CompositionLocalProvider(LocalDensity provides previewDensity) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = dateText,
                                style = MiuixTheme.textStyles.title1.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp
                                ),
                                color = MiuixTheme.colorScheme.onSurface
                            )
                            Text(
                                text = subtitleText,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppIconButton(
                                onClick = {},
                                backdrop = if (enableCardWallpaperBlur) previewBackdrop else null
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Download),
                                    contentDescription = stringResource(Res.string.schedule_action_import),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            AppIconButton(
                                onClick = {},
                                backdrop = if (enableCardWallpaperBlur) previewBackdrop else null
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Settings),
                                    contentDescription = stringResource(Res.string.schedule_action_settings),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    ScheduleGrid(
                        pageMondayDate = pageMondayDate,
                        weekNumber = weekNumber,
                        timeSlots = timeSlots,
                        cells = cells,
                        unarrangedCourses = unarrangedCourses,
                        isCurrentWeek = true,
                        courseColors = courseColors,
                        cardAlpha = cardAlpha,
                        showGridLines = showGridLines,
                        hasCustomWallpaper = hasCustomWallpaper && wallpaperBitmap != null,
                        wallpaperBackdrop = if (enableCardWallpaperBlur) previewBackdrop else null,
                        onCellClick = {},
                        onUnarrangedCourseClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}
