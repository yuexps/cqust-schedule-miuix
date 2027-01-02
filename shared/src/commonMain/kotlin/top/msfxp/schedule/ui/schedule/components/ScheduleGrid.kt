package top.msfxp.schedule.ui.schedule.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.model.DefaultTimeSlots
import top.msfxp.schedule.data.model.ScheduleGridCell
import top.msfxp.schedule.data.model.TimeSlot
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_month_suffix
import top.msfxp.schedule.shared.resources.course_tag_adjusted
import top.msfxp.schedule.shared.resources.day_fri_short
import top.msfxp.schedule.shared.resources.day_mon_short
import top.msfxp.schedule.shared.resources.day_sat_short
import top.msfxp.schedule.shared.resources.day_sun_short
import top.msfxp.schedule.shared.resources.day_thu_short
import top.msfxp.schedule.shared.resources.day_tue_short
import top.msfxp.schedule.shared.resources.day_wed_short
import top.msfxp.schedule.shared.resources.exam_seat_number_format
import top.msfxp.schedule.shared.resources.schedule_date_short_format
import top.msfxp.schedule.shared.resources.schedule_exam_badge
import top.msfxp.schedule.shared.resources.schedule_grid_unarranged_desc
import top.msfxp.schedule.shared.resources.schedule_grid_unarranged_title
import top.msfxp.schedule.ui.theme.currentMaterialTier
import top.msfxp.schedule.ui.theme.isMagicOsDark
import top.msfxp.schedule.ui.theme.isMagicOsTheme
import top.msfxp.schedule.ui.theme.magicOsCourseCardBackground
import top.msfxp.schedule.util.minutesUntil
import top.msfxp.schedule.util.nowLocalTime
import top.msfxp.schedule.util.plusDays
import top.msfxp.schedule.util.todayLocalDate
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val DefaultSectionHeight: Dp = 58.dp
private val DefaultUnarrangedTopPadding: Dp = 4.dp
private val TimeColumnWidth: Dp = 39.dp
private val CardCornerRadius: Dp = 12.dp
private const val CardBlurRadiusDp: Float = 14f

// 课表核心栅格视图
@Composable
fun ScheduleGrid(
    pageMondayDate: LocalDate,
    weekNumber: Int = 1,
    timeSlots: List<TimeSlot> = DefaultTimeSlots,
    cells: List<ScheduleGridCell>,
    unarrangedCourses: List<CourseEventWithMeta>,
    isCurrentWeek: Boolean,
    onCellClick: (ScheduleGridCell) -> Unit,
    onUnarrangedCourseClick: (CourseEventWithMeta) -> Unit,
    courseColors: List<CourseColor> = DefaultCourseColors,
    cardAlpha: Float = 1f,
    sectionHeight: Dp = DefaultSectionHeight,
    unarrangedTopPadding: Dp = DefaultUnarrangedTopPadding,
    showGridLines: Boolean = true,
    hasCustomWallpaper: Boolean = false,
    wallpaperBackdrop: Backdrop? = null,
    modifier: Modifier = Modifier
) {
    val totalDays = 7
    val today = remember { todayLocalDate() }
    val currentTime = remember { nowLocalTime() }

    val dayShortHeaders = listOf(
        stringResource(Res.string.day_mon_short),
        stringResource(Res.string.day_tue_short),
        stringResource(Res.string.day_wed_short),
        stringResource(Res.string.day_thu_short),
        stringResource(Res.string.day_fri_short),
        stringResource(Res.string.day_sat_short),
        stringResource(Res.string.day_sun_short)
    )

    val effectiveSlots = remember(timeSlots) {
        if (timeSlots.isNotEmpty()) timeSlots else DefaultTimeSlots
    }

    // 计算当前进行中或即将开始的节次
    val currentSectionNumber = remember(effectiveSlots, currentTime) {
        if (effectiveSlots.isEmpty()) return@remember -1

        val inClassSlot = effectiveSlots.firstOrNull { slot ->
            try {
                val start = LocalTime.parse(slot.startTime)
                val end = LocalTime.parse(slot.endTime)
                currentTime in start..end
            } catch (_: Exception) { false }
        }
        if (inClassSlot != null) return@remember inClassSlot.sectionNumber

        val upcomingSlot = effectiveSlots.firstOrNull { slot ->
            try {
                val start = LocalTime.parse(slot.startTime)
                currentTime < start && currentTime.minutesUntil(start) <= 25
            } catch (_: Exception) { false }
        }
        upcomingSlot?.sectionNumber ?: -1
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部月份与星期日期表头
        ScheduleGridHeader(
            pageMondayDate = pageMondayDate,
            today = today,
            dayShortHeaders = dayShortHeaders,
            totalDays = totalDays,
            hasCustomWallpaper = hasCustomWallpaper,
            wallpaperBackdrop = wallpaperBackdrop
        )

        // 课表矩阵滚动主体
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // 左侧节次时间轴
                    ScheduleTimeColumn(
                        effectiveSlots = effectiveSlots,
                        sectionHeight = sectionHeight,
                        currentSectionNumber = currentSectionNumber,
                        isCurrentWeek = isCurrentWeek,
                        hasCustomWallpaper = hasCustomWallpaper,
                        wallpaperBackdrop = wallpaperBackdrop
                    )

                    // 右侧课程网格区域
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(sectionHeight * DefaultTimeSlots.size)
                    ) {
                        // 背景网格分割线
                        if (showGridLines) {
                            val dividerColor = MiuixTheme.colorScheme.onSurface.copy(
                                alpha = if (isMagicOsTheme()) {
                                    if (isMagicOsDark()) 0.10f else 0.055f
                                } else {
                                    0.12f
                                }
                            )
                            val density = LocalDensity.current
                            val dashEffect = remember(density) {
                                with(density) {
                                    PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f)
                                }
                            }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val sectionHeightPx = sectionHeight.toPx()

                                for (i in 1..10) {
                                    val y = sectionHeightPx * i
                                    drawLine(dividerColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dashEffect)
                                }

                                val dayColumnWidthPx = size.width / totalDays
                                for (day in 1 until totalDays) {
                                    val x = dayColumnWidthPx * day
                                    drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx(), pathEffect = dashEffect)
                                }
                            }
                        }

                        // 渲染各天课表聚合单元卡片
                        val cellsByDay = remember(cells) { cells.groupBy { it.day } }
                        Row(modifier = Modifier.fillMaxSize()) {
                            for (dayIndex in 1..totalDays) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(horizontal = 2.dp)
                                ) {
                                    val dayCells = cellsByDay[dayIndex] ?: emptyList()
                                    dayCells.forEach { cell ->
                                        ScheduleCellCard(
                                            cell = cell,
                                            sectionHeight = sectionHeight,
                                            courseColors = courseColors,
                                            cardAlpha = cardAlpha,
                                            hasCustomWallpaper = hasCustomWallpaper,
                                            wallpaperBackdrop = wallpaperBackdrop,
                                            onClick = { onCellClick(cell) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 未排课或集中实践课程专区
                if (unarrangedCourses.isNotEmpty()) {
                    ScheduleUnarrangedCourseSection(
                        unarrangedCourses = unarrangedCourses,
                        courseColors = courseColors,
                        cardAlpha = cardAlpha,
                        topPadding = unarrangedTopPadding,
                        onUnarrangedCourseClick = onUnarrangedCourseClick
                    )
                }
            }
        }
    }
}

// 顶部月份与星期表头
@Composable
private fun ScheduleGridHeader(
    pageMondayDate: LocalDate,
    today: LocalDate,
    dayShortHeaders: List<String>,
    totalDays: Int,
    hasCustomWallpaper: Boolean,
    wallpaperBackdrop: Backdrop?
) {
    val isMagicTheme = isMagicOsTheme()
    val highlightShape = remember { RoundedCornerShape(if (isMagicTheme) 16.dp else 10.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(TimeColumnWidth)
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${pageMondayDate.month.number}",
                style = MiuixTheme.textStyles.title3.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isMagicTheme) 17.sp else 15.sp
                ),
                color = MiuixTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(Res.string.common_month_suffix),
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        for (i in 0 until totalDays) {
            val date = pageMondayDate.plusDays(i)
            val isToday = date == today

            val todayBgModifier = if (isToday) {
                if (isMagicTheme) {
                    Modifier.background(MiuixTheme.colorScheme.primary)
                } else if (hasCustomWallpaper && wallpaperBackdrop != null && currentMaterialTier() != AppMaterialTier.SOLID) {
                    Modifier
                        .textureBlur(
                            backdrop = wallpaperBackdrop,
                            shape = highlightShape,
                            blurRadius = CardBlurRadiusDp,
                            noiseCoefficient = 0f
                        )
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.42f))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                } else if (hasCustomWallpaper) {
                    Modifier
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.50f))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                } else {
                    Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                }
            } else Modifier
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .squircleClip(if (isMagicTheme) 16.dp else 10.dp)
                    .then(todayBgModifier)
                    .padding(vertical = if (isMagicTheme) 6.dp else 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = dayShortHeaders[i],
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.Bold
                        else if (isMagicTheme) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (isToday) {
                        if (isMagicTheme) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.primary
                    } else MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(Res.string.schedule_date_short_format, date.month.number, date.day),
                    style = MiuixTheme.textStyles.footnote2.copy(
                        fontWeight = if (isToday) FontWeight.Bold
                        else if (isMagicTheme) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 10.5.sp
                    ),
                    color = if (isToday) {
                        if (isMagicTheme) MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                        else MiuixTheme.colorScheme.primary
                    }
                    else MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

// 左侧节次时间轴列
@Composable
private fun ScheduleTimeColumn(
    effectiveSlots: List<TimeSlot>,
    sectionHeight: Dp,
    currentSectionNumber: Int,
    isCurrentWeek: Boolean,
    hasCustomWallpaper: Boolean,
    wallpaperBackdrop: Backdrop?
) {
    val isMagicTheme = isMagicOsTheme()
    val highlightShape = remember { RoundedCornerShape(if (isMagicTheme) CardCornerRadius else 7.dp) }
    Column(
        modifier = Modifier.width(TimeColumnWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (section in 1..DefaultTimeSlots.size) {
            val slot = effectiveSlots.find { it.sectionNumber == section }
            val isCurrentSection = section == currentSectionNumber && isCurrentWeek

            Box(
                modifier = Modifier
                    .height(sectionHeight)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val currentSectionBgModifier = if (isCurrentSection) {
                    if (isMagicTheme) {
                        Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f))
                    } else if (hasCustomWallpaper && wallpaperBackdrop != null && currentMaterialTier() != AppMaterialTier.SOLID) {
                        Modifier
                            .textureBlur(
                                backdrop = wallpaperBackdrop,
                                shape = highlightShape,
                                blurRadius = CardBlurRadiusDp
                            )
                            .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.42f))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                    } else if (hasCustomWallpaper) {
                        Modifier
                            .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.50f))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                    } else {
                        Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                    }
                } else Modifier
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .squircleClip(if (isMagicTheme) CardCornerRadius else 7.dp)
                        .then(currentSectionBgModifier)
                ) {
                    Text(
                        text = section.toString(),
                        style = MiuixTheme.textStyles.body2.copy(
                            fontWeight = if (isCurrentSection) FontWeight.Bold
                            else if (isMagicTheme) FontWeight.Medium else FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        ),
                        color = if (isCurrentSection) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
                    )
                    if (slot != null) {
                        Text(
                            text = slot.startTime,
                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                            color = if (isCurrentSection) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Text(
                            text = slot.endTime,
                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 8.5.sp),
                            color = if (isCurrentSection) MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)
                            else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

// 统一布局的课表单元卡片
@Composable
private fun ScheduleCellCard(
    cell: ScheduleGridCell,
    sectionHeight: Dp,
    courseColors: List<CourseColor>,
    cardAlpha: Float,
    hasCustomWallpaper: Boolean,
    wallpaperBackdrop: Backdrop?,
    onClick: () -> Unit
) {
    val cardVerticalMargin = 2.dp
    val sectionSpan = (cell.endSection - cell.startSection + 1).coerceAtLeast(1)
    val topOffset = sectionHeight * (cell.startSection - 1).coerceAtLeast(0) + cardVerticalMargin
    val blockHeight = (sectionHeight * sectionSpan - (cardVerticalMargin * 2)).coerceAtLeast(24.dp)
    val exam = cell.primaryExam
    val course = cell.primaryCourse

    val title = exam?.courseName ?: course?.courseName.orEmpty()
    val tagText = when {
        exam != null -> stringResource(Res.string.schedule_exam_badge)
        course?.isPractical == true && course.projectName.isNotBlank() -> "(${course.projectName})"
        else -> ""
    }
    val locationText = exam?.displayPosition ?: course?.displayLocation.orEmpty()
    val secondaryText = if (exam != null) {
        exam.seatNo?.takeIf { it.isNotBlank() }
            ?.let { stringResource(Res.string.exam_seat_number_format, it) }
            ?: listOfNotNull(exam.startTime, exam.endTime).joinToString("-")
    } else {
        course?.teacher.orEmpty()
    }
    val colorIndex = exam?.let { cell.examColorIndex } ?: course?.colorIndex ?: 0
    val baseColor = courseColors.getCourseColor(colorIndex).light
    val isMagicTheme = isMagicOsTheme()
    val materialTier = currentMaterialTier()
    val useWallpaperGlass = hasCustomWallpaper && wallpaperBackdrop != null && materialTier == AppMaterialTier.GLASS
    val effectiveAlpha = if (useWallpaperGlass) {
        (cardAlpha * 0.65f).coerceIn(0.40f, 0.85f)
    } else {
        cardAlpha
    }
    val useMagicTranslucent = isMagicTheme && hasCustomWallpaper
    val useWhiteText = !isMagicTheme || hasCustomWallpaper
    val cardColor = when {
        !isMagicTheme -> baseColor.copy(alpha = effectiveAlpha)
        hasCustomWallpaper -> {
            val translucentAlpha = if (useWallpaperGlass) {
                (effectiveAlpha * 0.58f).coerceIn(0.30f, 0.62f)
            } else {
                effectiveAlpha.coerceIn(0.28f, 0.72f)
            }
            baseColor.copy(alpha = translucentAlpha)
        }
        else -> magicOsCourseCardBackground(baseColor, cardAlpha)
    }
    val titleColor = if (!isMagicTheme || hasCustomWallpaper) Color.White else MiuixTheme.colorScheme.onSurface
    val bodyColor = when {
        !isMagicTheme -> Color.White.copy(alpha = 0.90f)
        hasCustomWallpaper -> Color.White.copy(alpha = 0.88f)
        else -> titleColor.copy(alpha = 0.68f)
    }
    val subtleColor = when {
        !isMagicTheme -> Color.White.copy(alpha = 0.82f)
        hasCustomWallpaper -> Color.White.copy(alpha = 0.74f)
        else -> titleColor.copy(alpha = 0.56f)
    }
    val badgeContainer = if (useWhiteText) Color.Black.copy(alpha = 0.24f) else baseColor.copy(alpha = 0.15f)
    val badgeContentColor = if (useWhiteText) Color.White else titleColor.copy(alpha = 0.82f)
    val cardCornerRadius = if (isMagicTheme) CardCornerRadius else 7.dp
    val cardShape = rememberSquircleShape(RoundedCornerShape(cardCornerRadius))
    val roundedCardShape = RoundedCornerShape(cardCornerRadius)
    val titleMaxLines = when {
        tagText.isNotBlank() -> 2
        cell.endSection - cell.startSection >= 1 -> 3
        else -> 2
    }

    Box(
        modifier = Modifier
            .offset(y = topOffset)
            .fillMaxWidth()
            .height(blockHeight)
            .then(
                if (useWallpaperGlass) {
                    Modifier
                        .textureBlur(
                            backdrop = wallpaperBackdrop,
                            shape = cardShape,
                            blurRadius = CardBlurRadiusDp,
                            noiseCoefficient = 0f
                        )
                        .background(cardColor, cardShape)
                        .edgeStroke(shape = cardShape, stroke = GlassEdgeStrokes.SmallLight)
                } else if (useMagicTranslucent) {
                    Modifier
                        .squircleClip(cardCornerRadius)
                        .background(cardColor)
                        .border(0.75.dp, Color.White.copy(alpha = 0.26f), roundedCardShape)
                } else if (isMagicTheme) {
                    Modifier
                        .squircleClip(cardCornerRadius)
                        .background(cardColor)
                        .border(0.75.dp, baseColor.copy(alpha = 0.18f), roundedCardShape)
                } else {
                    Modifier
                        .squircleClip(cardCornerRadius)
                        .background(cardColor)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        if (isMagicTheme && !hasCustomWallpaper) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(baseColor.copy(alpha = 0.9f))
            )
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 13.5.sp),
                    color = titleColor,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
                if (tagText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(1.5.dp))
                    Text(
                        text = tagText,
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp, fontWeight = FontWeight.Normal, lineHeight = 11.sp),
                        color = bodyColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (locationText.isNotBlank()) {
                    Text(
                        text = locationText,
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp, lineHeight = 11.5.sp),
                        color = bodyColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (secondaryText.isNotBlank()) {
                    Text(
                        text = secondaryText,
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 8.5.sp, lineHeight = 10.5.sp),
                        color = subtleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        val isAdjustedBadgeVisible = exam == null && course?.isAdjusted == true
        if (cell.hasMultiple || isAdjustedBadgeVisible) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAdjustedBadgeVisible) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(badgeContainer)
                            .padding(horizontal = 2.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.course_tag_adjusted),
                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                            color = badgeContentColor
                        )
                    }
                }
                if (cell.hasMultiple) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(badgeContainer)
                            .padding(horizontal = 2.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "+${cell.totalCount}",
                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                            color = badgeContentColor
                        )
                    }
                }
            }
        }
    }
}

// 未排课或集中实践展示条
@Composable
private fun ScheduleUnarrangedCourseSection(
    unarrangedCourses: List<CourseEventWithMeta>,
    courseColors: List<CourseColor>,
    cardAlpha: Float,
    topPadding: Dp,
    onUnarrangedCourseClick: (CourseEventWithMeta) -> Unit
) {
    val isMagicTheme = isMagicOsTheme()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = topPadding, bottom = 8.dp)
    ) {
        Text(
            text = stringResource(Res.string.schedule_grid_unarranged_title),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )

        val stopParentScrollConnection = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    return available.copy(y = 0f)
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(stopParentScrollConnection)
        ) {
            items(
                items = unarrangedCourses,
                key = { "${it.courseId}_${it.courseType}_${it.id}" }
            ) { ev ->
                val baseColor = courseColors.getCourseColor(ev.colorIndex).light
                val cardBg = if (isMagicTheme) {
                    magicOsCourseCardBackground(baseColor, cardAlpha)
                } else {
                    baseColor.copy(alpha = cardAlpha)
                }
                val contentColor = if (isMagicTheme) MiuixTheme.colorScheme.onSurface else Color.White

                Card(
                    modifier = Modifier
                        .width(if (isMagicTheme) 154.dp else 135.dp)
                        .height(if (isMagicTheme) 64.dp else 56.dp)
                        .clickable { onUnarrangedCourseClick(ev) },
                    cornerRadius = if (isMagicTheme) 18.dp else 7.dp,
                    insideMargin = if (isMagicTheme) {
                        PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    } else {
                        PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                    },
                    colors = CardDefaults.defaultColors(color = cardBg, contentColor = contentColor)
                ) {
                    if (isMagicTheme) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(32.dp)
                                    .background(baseColor, RoundedCornerShape(2.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = ev.courseName,
                                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp),
                                    color = contentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = ev.teacher.ifBlank { stringResource(Res.string.schedule_grid_unarranged_desc) },
                                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.5.sp),
                                    color = contentColor.copy(alpha = 0.58f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = ev.courseName,
                                style = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 13.5.sp),
                                color = contentColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.5.dp))
                            Text(
                                text = ev.teacher.ifBlank { stringResource(Res.string.schedule_grid_unarranged_desc) },
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                                color = contentColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}
