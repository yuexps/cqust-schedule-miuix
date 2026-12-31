package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import top.yukonga.miuix.kmp.squircle.squircleBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.ScheduleGridDensity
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
import top.msfxp.schedule.util.nowLocalTime
import top.msfxp.schedule.util.todayLocalDate
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 个性化沉浸式编辑器预览画布（按真机宽高比等比缩放，复用主课表顶栏与 ScheduleGrid）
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
    gridDensity: ScheduleGridDensity = ScheduleGridDensity.STANDARD,
    showGridLines: Boolean,
    maskDim: Float,
    cardAlpha: Float,
    courseColors: List<CourseColor>,
    previewScale: Float = 0.76f,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MiuixTheme.colorScheme.surface
    val isDark = MiuixTheme.colorScheme.onSurface.luminance() > 0.5f
    val enableCardWallpaperBlur = hasCustomWallpaper && wallpaperBitmap != null && materialTier == AppMaterialTier.GLASS
    val previewBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val baseDensity = LocalDensity.current
    val previewDensity = Density(
        density = baseDensity.density * previewScale,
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
                .squircleBorder(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    cornerRadius = 28.dp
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

            // 前景：按真机比例与叠放布局等比渲染真实课表首页（含极简状态栏与手势条）
            CompositionLocalProvider(LocalDensity provides previewDensity) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topInset)
                    ) {
                        ScheduleGrid(
                        pageMondayDate = pageMondayDate,
                        weekNumber = weekNumber,
                        timeSlots = timeSlots,
                        cells = cells,
                        unarrangedCourses = unarrangedCourses,
                        isCurrentWeek = true,
                        courseColors = courseColors,
                        cardAlpha = cardAlpha,
                        sectionHeight = gridDensity.sectionHeightDp.dp,
                        unarrangedTopPadding = gridDensity.unarrangedTopPaddingDp.dp,
                        showGridLines = showGridLines,
                        hasCustomWallpaper = hasCustomWallpaper && wallpaperBitmap != null,
                        wallpaperBackdrop = if (enableCardWallpaperBlur) previewBackdrop else null,
                        onCellClick = {},
                        onUnarrangedCourseClick = {},
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = gridDensity.headerTopOffsetDp.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = gridDensity.topBarVerticalPaddingDp.dp)
                            .align(Alignment.TopCenter),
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasCustomWallpaper && wallpaperBitmap != null) {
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
                            } else {
                                IconButton(onClick = {}) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Download),
                                        contentDescription = stringResource(Res.string.schedule_action_import),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                IconButton(onClick = {}) {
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

                    // 顶部极简模拟状态栏（真实当前时间 + 信号与电池轮廓）
                    if (topInset > 0.dp) {
                        PreviewStatusBar(
                            height = topInset,
                            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }

                    // 底部极简手势指示条（仅在检测到手势导航高度区间时显示）
                    if (bottomInset > 0.dp && bottomInset < 36.dp) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .width(108.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.30f))
                        )
                    }
                }
            }
        }
    }
}

// 预览卡片顶部极简状态栏装饰（真实时间 + 信号与电池简图）
@Composable
private fun PreviewStatusBar(
    height: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val timeText = remember {
        val now = nowLocalTime()
        "${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = timeText,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = tint,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 14.dp, height = 10.dp)) {
                val barWidth = size.width / 6f
                val gap = barWidth * 0.65f
                val heights = floatArrayOf(0.35f, 0.55f, 0.78f, 1.0f)
                heights.forEachIndexed { index, ratio ->
                    val barHeight = size.height * ratio
                    val x = index * (barWidth + gap)
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }
            }
            Canvas(modifier = Modifier.size(width = 22.dp, height = 11.dp)) {
                val strokePx = 1.2.dp.toPx()
                val bodyWidth = size.width - 3.dp.toPx()
                drawRoundRect(
                    color = tint.copy(alpha = 0.85f),
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(bodyWidth - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(width = strokePx)
                )
                val fillMargin = 2.5.dp.toPx()
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(fillMargin, fillMargin),
                    size = Size((bodyWidth - fillMargin * 2f) * 0.78f, size.height - fillMargin * 2f),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.7f),
                    topLeft = Offset(bodyWidth + 1.dp.toPx(), size.height * 0.30f),
                    size = Size(2.dp.toPx(), size.height * 0.40f),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                )
            }
        }
    }
}

// 默认无壁纸状态下的迷你课表缩略图
@Composable
fun DefaultScheduleThumbnail(
    courseColors: List<CourseColor>,
    modifier: Modifier = Modifier
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val bgTop = if (isDark) Color(0xFF1F232B) else Color(0xFFF3F6FC)
    val bgBottom = if (isDark) Color(0xFF181B22) else Color(0xFFE9EFFA)
    val lineColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.06f)
    val blockAlpha = if (isDark) 0.42f else 0.34f
    val block0 = (courseColors.getOrNull(4)?.light ?: Color(0xFF4A90E2)).copy(alpha = blockAlpha)
    val block1 = (courseColors.getOrNull(1)?.light ?: Color(0xFFF5A623)).copy(alpha = blockAlpha)
    val block2 = (courseColors.getOrNull(2)?.light ?: Color(0xFF50BFA5)).copy(alpha = blockAlpha)
    val block3 = (courseColors.getOrNull(3)?.light ?: Color(0xFF9B72CF)).copy(alpha = blockAlpha)

    Box(
        modifier = modifier
            .background(Brush.linearGradient(colors = listOf(bgTop, bgBottom)))
            .padding(6.dp)
    ) {
        // 3 列 × 3 行极简网格与课程色块
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.35f)
                        .background(block0, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(lineColor, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.1f)
                        .background(block2, RoundedCornerShape(4.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.95f)
                        .background(lineColor, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.5f)
                        .background(block1, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(lineColor, RoundedCornerShape(4.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.1f)
                        .background(block3, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.15f)
                        .background(lineColor, RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.2f)
                        .background(block0, RoundedCornerShape(4.dp))
                )
            }
        }
    }
}
