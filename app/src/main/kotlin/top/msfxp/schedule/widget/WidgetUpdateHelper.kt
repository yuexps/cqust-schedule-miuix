package top.msfxp.schedule.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.msfxp.schedule.MainActivity
import top.msfxp.schedule.R
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.SemesterDateHelper
import top.msfxp.schedule.data.model.TodayCourseItem
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.data.model.parseCoursePaletteJson
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.data.model.resolveExamColorIndex
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.msfxp.schedule.util.nowLocalTime
import top.msfxp.schedule.util.plusDays
import top.msfxp.schedule.util.todayLocalDate

// 微件日程条目
data class WidgetAgendaItem(
    val title: String,
    val subtitle: String,
    val roomText: String,
    val timeText: String,
    val startTimeText: String,
    val endTimeText: String,
    val colorArgb: Int,
    val isFinished: Boolean,
    val startMinutes: Int,
    val endMinutes: Int,
    val isExam: Boolean = false
)

// 桌面微件依赖注入容器
private object WidgetDependencyContainer : KoinComponent {
    val scheduleRepository: ScheduleRepository by inject()
    val settingsRepository: SettingsRepository by inject()
    val examRepository: ExamRepository by inject()
}

// 全量更新课程表桌面微件
suspend fun updateAllAppWidgets(context: Context) = withContext(Dispatchers.IO) {
    try {
        val scheduleRepo = WidgetDependencyContainer.scheduleRepository
        val currentSemester = scheduleRepo.getCurrentSemesterOnce()
        val totalWeeks = currentSemester?.totalWeeks ?: 20
        val startDate = currentSemester.effectiveStartDate

        val today = todayLocalDate()
        val currentWeek = SemesterDateHelper.calculateRawWeekNumber(startDate, today, totalWeeks)
        val isVacation = currentWeek == null
        val tableId = scheduleRepo.getOrCreateDefaultTableId()

        val todayCourses = if (currentWeek == null) emptyList() else scheduleRepo.getTodayCourses(tableId, currentSemester?.id.orEmpty(), today.isoDayOfWeekNumber, currentWeek)
        val todayExams = if (isVacation) emptyList() else try {
            WidgetDependencyContainer.examRepository
                .getExamsOnce(tableId, currentSemester?.id.orEmpty())
                .filter { it.isScheduled && it.examDate == today.toString() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("WidgetUpdateHelper", "Load today exams failed", e)
            emptyList()
        }

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val compactIds = appWidgetManager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
        val todayWideIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TodayWideWidgetProvider::class.java))
        val todayTomorrowIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TodayTomorrowWidgetProvider::class.java))
        if (compactIds.isEmpty() && todayWideIds.isEmpty() && todayTomorrowIds.isEmpty()) return@withContext

        val settings = try {
            WidgetDependencyContainer.settingsRepository.getAppSettingsOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("WidgetUpdateHelper", "Load app settings failed", e)
            null
        }
        val palette = parseCoursePaletteJson(settings?.customCourseColorsJson)
        val semesterId = currentSemester?.id.orEmpty()
        val courseColorIndexMap = try {
            if (semesterId.isBlank()) {
                emptyMap()
            } else {
                scheduleRepo.getAllCoursesWithEventsOnce(tableId, semesterId)
                    .associate { it.course.id to it.course.colorIndex }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("WidgetUpdateHelper", "Load course color index map failed", e)
            emptyMap()
        }
        val todayAgenda = buildAgendaItems(context, todayCourses, todayExams, palette, courseColorIndexMap)

        if (compactIds.isNotEmpty()) {
            appWidgetManager.updateAppWidget(
                compactIds,
                renderScheduleWidget(context, today, currentWeek, todayAgenda, isVacation)
            )
        }
        if (todayWideIds.isNotEmpty()) {
            appWidgetManager.updateAppWidget(
                todayWideIds,
                renderTodayWideWidget(context, today, currentWeek, todayAgenda, isVacation)
            )
        }
        if (todayTomorrowIds.isNotEmpty()) {
            val tomorrow = today.plusDays(1)
            val tomorrowWeek = SemesterDateHelper.calculateRawWeekNumber(startDate, tomorrow, totalWeeks)
            val tomorrowVacation = tomorrowWeek == null
            val tomorrowCourses = if (tomorrowWeek == null) emptyList() else {
                scheduleRepo.getTodayCourses(tableId, semesterId, tomorrow.isoDayOfWeekNumber, tomorrowWeek)
            }
            val tomorrowExams = if (tomorrowVacation) emptyList() else try {
                WidgetDependencyContainer.examRepository
                    .getExamsOnce(tableId, semesterId)
                    .filter { it.isScheduled && it.examDate == tomorrow.toString() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.w("WidgetUpdateHelper", "Load tomorrow exams failed", e)
                emptyList()
            }
            val tomorrowAgenda = buildAgendaItems(
                context = context,
                todayCourses = tomorrowCourses,
                todayExams = tomorrowExams,
                palette = palette,
                courseColorIndexMap = courseColorIndexMap,
                ignoreFinished = true
            )
            val views = renderTodayTomorrowWidget(
                context = context,
                today = today,
                tomorrow = tomorrow,
                todayAgenda = todayAgenda,
                tomorrowAgenda = tomorrowAgenda,
                isTodayVacation = isVacation,
                isTomorrowVacation = tomorrowVacation
            )
            appWidgetManager.updateAppWidget(todayTomorrowIds, views)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppLogger.e("WidgetUpdateHelper", "updateAllAppWidgets failed", e)
    }
}

// 推送模拟课程数据到所有已添加的桌面小组件（仅用于联调预览）
suspend fun pushMockAppWidgets(context: Context) = withContext(Dispatchers.IO) {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val compactIds = appWidgetManager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
    val todayWideIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TodayWideWidgetProvider::class.java))
    val todayTomorrowIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TodayTomorrowWidgetProvider::class.java))
    if (compactIds.isEmpty() && todayWideIds.isEmpty() && todayTomorrowIds.isEmpty()) return@withContext

    val today = todayLocalDate()
    val tomorrow = today.plusDays(1)
    val now = nowLocalTime()
    val nowMin = now.hour * 60 + now.minute
    val firstStart = (nowMin - 15).coerceIn(0, 23 * 60)
    val firstEnd = (nowMin + 42).coerceIn(firstStart + 10, 23 * 60 + 59)
    val secondStart = (firstEnd + 20).coerceIn(0, 23 * 60 + 30)
    val secondEnd = (secondStart + 90).coerceIn(secondStart + 10, 23 * 60 + 59)

    val fmt: (Int) -> String = { mins ->
        val h = (mins / 60).coerceIn(0, 23)
        val m = (mins % 60).coerceIn(0, 59)
        "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }
    val mockToday = listOf(
        WidgetAgendaItem(
            title = context.getString(R.string.widget_preview_course1_name),
            subtitle = context.getString(R.string.widget_preview_course1_room),
            roomText = context.getString(R.string.widget_preview_course1_room),
            timeText = "${fmt(firstStart)}-${fmt(firstEnd)}",
            startTimeText = fmt(firstStart),
            endTimeText = fmt(firstEnd),
            colorArgb = 0xFF2563EB.toInt(),
            isFinished = false,
            startMinutes = firstStart,
            endMinutes = firstEnd
        ),
        WidgetAgendaItem(
            title = context.getString(R.string.widget_preview_course2_name),
            subtitle = context.getString(R.string.widget_mock_course2_room),
            roomText = context.getString(R.string.widget_mock_course2_room),
            timeText = "${fmt(secondStart)}-${fmt(secondEnd)}",
            startTimeText = fmt(secondStart),
            endTimeText = fmt(secondEnd),
            colorArgb = 0xFF10B981.toInt(),
            isFinished = false,
            startMinutes = secondStart,
            endMinutes = secondEnd
        )
    )
    val mockTomorrow = listOf(
        WidgetAgendaItem(
            title = context.getString(R.string.test_course_default_name),
            subtitle = context.getString(R.string.test_course_default_location),
            roomText = context.getString(R.string.test_course_default_location),
            timeText = "08:30-10:10",
            startTimeText = "08:30",
            endTimeText = "10:10",
            colorArgb = 0xFF8B5CF6.toInt(),
            isFinished = false,
            startMinutes = 8 * 60 + 30,
            endMinutes = 10 * 60 + 10
        )
    )

    if (compactIds.isNotEmpty()) {
        appWidgetManager.updateAppWidget(
            compactIds,
            renderScheduleWidget(context, today, 16, mockToday, false)
        )
    }
    if (todayWideIds.isNotEmpty()) {
        appWidgetManager.updateAppWidget(
            todayWideIds,
            renderTodayWideWidget(context, today, 16, mockToday, false)
        )
    }
    if (todayTomorrowIds.isNotEmpty()) {
        appWidgetManager.updateAppWidget(
            todayTomorrowIds,
            renderTodayTomorrowWidget(context, today, tomorrow, mockToday, mockTomorrow, false, false)
        )
    }
}

// 渲染 2x2 课程表微件布局
fun renderScheduleWidget(
    context: Context,
    today: LocalDate,
    currentWeek: Int?,
    agendaItems: List<WidgetAgendaItem>,
    isVacation: Boolean
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_schedule)
    views.setOnClickPendingIntent(R.id.widget_root, getOpenAppPendingIntent(context))
    views.setTextViewText(R.id.tv_date_weekday, getDayOfWeekString(context, today.isoDayOfWeekNumber))
    views.setTextViewText(R.id.tv_week_label, formatWeekLabel(context, currentWeek, isVacation))

    val activeItems = agendaItems.filter { !it.isFinished }
    if (isVacation || activeItems.isEmpty()) {
        views.setViewVisibility(R.id.layout_courses, View.GONE)
        views.setViewVisibility(R.id.layout_empty, View.VISIBLE)
        views.setTextViewText(R.id.tv_empty_desc, context.getString(R.string.widget_no_courses_today))
        return views
    }

    views.setViewVisibility(R.id.layout_empty, View.GONE)
    views.setViewVisibility(R.id.layout_courses, View.VISIBLE)

    val first = activeItems[0]
    views.setTextViewText(R.id.tv_name_1, first.title)
    views.setTextViewText(R.id.tv_time_1, first.timeText)
    views.setTextViewText(R.id.tv_room_teacher_1, first.subtitle)
    views.setImageViewBitmap(R.id.iv_indicator_1, createBarBitmap(context, first.colorArgb, 3f, 34f))

    if (activeItems.size >= 2) {
        val second = activeItems[1]
        views.setViewVisibility(R.id.row_course_2, View.VISIBLE)
        views.setTextViewText(R.id.tv_name_2, second.title)
        views.setTextViewText(R.id.tv_time_2, second.timeText)
        views.setTextViewText(R.id.tv_time_room_2, second.subtitle)
        views.setImageViewBitmap(R.id.iv_indicator_2, createBarBitmap(context, second.colorArgb, 3f, 34f))
    } else {
        views.setViewVisibility(R.id.row_course_2, View.GONE)
    }
    return views
}

// 渲染 4x2 今日课程微件布局（左侧时间轴 + 右侧状态提示，最多 2 条）
fun renderTodayWideWidget(
    context: Context,
    today: LocalDate,
    currentWeek: Int?,
    agendaItems: List<WidgetAgendaItem>,
    isVacation: Boolean
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_today_wide)
    views.setOnClickPendingIntent(R.id.widget_root, getOpenAppPendingIntent(context))
    val dayText = getDayOfWeekString(context, today.isoDayOfWeekNumber)
    views.setTextViewText(
        R.id.tv_today_title,
        context.getString(R.string.widget_header_day_format, context.getString(R.string.widget_label_today), dayText)
    )
    views.setTextViewText(R.id.tv_week_label, formatWeekLabel(context, currentWeek, isVacation))

    val activeItems = agendaItems.filter { !it.isFinished }.take(2)
    if (isVacation || activeItems.isEmpty()) {
        views.setViewVisibility(R.id.layout_courses, View.GONE)
        views.setViewVisibility(R.id.layout_empty, View.VISIBLE)
        return views
    }
    views.setViewVisibility(R.id.layout_empty, View.GONE)
    views.setViewVisibility(R.id.layout_courses, View.VISIBLE)

    val now = nowLocalTime()
    val nowMinutes = now.hour * 60 + now.minute

    val first = activeItems[0]
    views.setViewVisibility(R.id.row_wide_1, View.VISIBLE)
    views.setTextViewText(R.id.tv_wide_start_1, first.startTimeText)
    views.setTextViewText(R.id.tv_wide_end_1, first.endTimeText)
    views.setTextViewText(R.id.tv_wide_name_1, first.title)
    views.setTextViewText(R.id.tv_wide_meta_1, first.subtitle)
    views.setImageViewBitmap(R.id.iv_wide_indicator_1, createBarBitmap(context, first.colorArgb, 3f, 28f))

    val statusText = formatAgendaStatus(context, first, nowMinutes)
    if (statusText != null) {
        views.setViewVisibility(R.id.tv_wide_status_1, View.VISIBLE)
        views.setTextViewText(R.id.tv_wide_status_1, statusText)
    } else {
        views.setViewVisibility(R.id.tv_wide_status_1, View.GONE)
    }

    val second = activeItems.getOrNull(1)
    if (second == null) {
        views.setViewVisibility(R.id.row_wide_2, View.GONE)
    } else {
        views.setViewVisibility(R.id.row_wide_2, View.VISIBLE)
        views.setTextViewText(R.id.tv_wide_start_2, second.startTimeText)
        views.setTextViewText(R.id.tv_wide_end_2, second.endTimeText)
        views.setTextViewText(R.id.tv_wide_name_2, second.title)
        views.setTextViewText(R.id.tv_wide_meta_2, second.subtitle)
        views.setImageViewBitmap(R.id.iv_wide_indicator_2, createBarBitmap(context, second.colorArgb, 3f, 28f))
    }
    return views
}

// 渲染 4x2 今明课程双列微件布局（每列最多 2 条）
fun renderTodayTomorrowWidget(
    context: Context,
    today: LocalDate,
    tomorrow: LocalDate,
    todayAgenda: List<WidgetAgendaItem>,
    tomorrowAgenda: List<WidgetAgendaItem>,
    isTodayVacation: Boolean,
    isTomorrowVacation: Boolean
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_today_tomorrow)
    views.setOnClickPendingIntent(R.id.widget_root, getOpenAppPendingIntent(context))
    views.setTextViewText(
        R.id.tv_today_header,
        context.getString(
            R.string.widget_header_day_format,
            context.getString(R.string.widget_label_today),
            getDayOfWeekString(context, today.isoDayOfWeekNumber)
        )
    )
    views.setTextViewText(
        R.id.tv_tomorrow_header,
        context.getString(
            R.string.widget_header_day_format,
            context.getString(R.string.widget_label_tomorrow),
            getDayOfWeekString(context, tomorrow.isoDayOfWeekNumber)
        )
    )
    bindWidgetColumn(
        context = context,
        views = views,
        items = if (isTodayVacation) emptyList() else todayAgenda.filter { !it.isFinished }.take(2),
        emptyId = R.id.tv_today_empty,
        listId = R.id.layout_today_list,
        rowIds = intArrayOf(R.id.row_today_1, R.id.row_today_2),
        nameIds = intArrayOf(R.id.tv_today_name_1, R.id.tv_today_name_2),
        timeIds = intArrayOf(R.id.tv_today_time_1, R.id.tv_today_time_2),
        metaIds = intArrayOf(R.id.tv_today_meta_1, R.id.tv_today_meta_2),
        barIds = intArrayOf(R.id.iv_today_bar_1, R.id.iv_today_bar_2)
    )
    bindWidgetColumn(
        context = context,
        views = views,
        items = if (isTomorrowVacation) emptyList() else tomorrowAgenda.take(2),
        emptyId = R.id.tv_tomorrow_empty,
        listId = R.id.layout_tomorrow_list,
        rowIds = intArrayOf(R.id.row_tomorrow_1, R.id.row_tomorrow_2),
        nameIds = intArrayOf(R.id.tv_tomorrow_name_1, R.id.tv_tomorrow_name_2),
        timeIds = intArrayOf(R.id.tv_tomorrow_time_1, R.id.tv_tomorrow_time_2),
        metaIds = intArrayOf(R.id.tv_tomorrow_meta_1, R.id.tv_tomorrow_meta_2),
        barIds = intArrayOf(R.id.iv_tomorrow_bar_1, R.id.iv_tomorrow_bar_2)
    )
    return views
}

private fun bindWidgetColumn(
    context: Context,
    views: RemoteViews,
    items: List<WidgetAgendaItem>,
    emptyId: Int,
    listId: Int,
    rowIds: IntArray,
    nameIds: IntArray,
    timeIds: IntArray,
    metaIds: IntArray,
    barIds: IntArray
) {
    if (items.isEmpty()) {
        views.setViewVisibility(listId, View.GONE)
        views.setViewVisibility(emptyId, View.VISIBLE)
        return
    }
    views.setViewVisibility(emptyId, View.GONE)
    views.setViewVisibility(listId, View.VISIBLE)
    for (i in rowIds.indices) {
        val item = items.getOrNull(i)
        if (item == null) {
            views.setViewVisibility(rowIds[i], View.GONE)
        } else {
            views.setViewVisibility(rowIds[i], View.VISIBLE)
            views.setTextViewText(nameIds[i], item.title)
            views.setTextViewText(timeIds[i], item.timeText)
            views.setTextViewText(metaIds[i], item.subtitle)
            views.setImageViewBitmap(barIds[i], createBarBitmap(context, item.colorArgb, 3f, 28f))
        }
    }
}

private fun formatWeekLabel(context: Context, currentWeek: Int?, isVacation: Boolean): String {
    return if (isVacation || currentWeek == null) {
        context.getString(R.string.widget_vacation_label)
    } else {
        context.getString(R.string.widget_week_format, currentWeek)
    }
}

private fun formatAgendaStatus(context: Context, item: WidgetAgendaItem, nowMinutes: Int): String? {
    if (item.startMinutes == Int.MAX_VALUE || item.endMinutes == Int.MAX_VALUE) return null
    return when {
        nowMinutes in item.startMinutes until item.endMinutes ->
            context.getString(R.string.widget_status_ongoing, (item.endMinutes - nowMinutes).coerceAtLeast(1))
        nowMinutes < item.startMinutes -> {
            val diff = item.startMinutes - nowMinutes
            if (diff < 60) {
                context.getString(R.string.widget_status_upcoming, diff.coerceAtLeast(1))
            } else {
                context.getString(R.string.widget_status_hours_later, diff / 60)
            }
        }
        else -> null
    }
}

// 合并指定日期课程与考试为微件日程条目
private fun buildAgendaItems(
    context: Context,
    todayCourses: List<TodayCourseItem>,
    todayExams: List<ExamRecord>,
    palette: List<CourseColor>,
    courseColorIndexMap: Map<String, Int>,
    ignoreFinished: Boolean = false
): List<WidgetAgendaItem> {
    val now = nowLocalTime()
    val courseItems = todayCourses.map { item ->
        WidgetAgendaItem(
            title = item.event.courseName,
            subtitle = listOf(item.event.displayLocation.trim(), item.event.teacher.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "--" },
            roomText = item.event.displayLocation.trim(),
            timeText = "${item.startTime}-${item.endTime}",
            startTimeText = item.startTime,
            endTimeText = item.endTime,
            colorArgb = palette.getCourseColor(item.event.colorIndex).light.toArgb(),
            isFinished = if (ignoreFinished) false else item.isFinished,
            startMinutes = parseMinutes(item.startTime),
            endMinutes = parseMinutes(item.endTime)
        )
    }
    val examItems = todayExams.map { exam ->
        val startTime = exam.startTime.orEmpty()
        val endTime = exam.endTime.orEmpty()
        val seatText = exam.seatNo?.takeIf { it.isNotBlank() }
            ?.let { context.getString(R.string.exam_seat_number_format, it) }
            .orEmpty()
        WidgetAgendaItem(
            title = context.getString(R.string.calendar_exam_title_format, exam.courseName),
            subtitle = listOf(exam.displayPosition, seatText)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "--" },
            roomText = exam.displayPosition,
            timeText = "$startTime-$endTime",
            startTimeText = startTime,
            endTimeText = endTime,
            colorArgb = palette.getCourseColor(resolveExamColorIndex(exam, courseColorIndexMap)).light.toArgb(),
            isFinished = if (ignoreFinished) false else runCatching { LocalTime.parse(endTime) < now }.getOrDefault(false),
            startMinutes = parseMinutes(startTime),
            endMinutes = parseMinutes(endTime),
            isExam = true
        )
    }
    return (courseItems + examItems)
        .sortedWith(compareBy({ it.startMinutes }, { if (it.isExam) 0 else 1 }))
}

// 解析 HH:mm 文本为当日分钟数
private fun parseMinutes(text: String): Int {
    return runCatching {
        val time = LocalTime.parse(text)
        time.hour * 60 + time.minute
    }.getOrDefault(Int.MAX_VALUE)
}

// 生成抗锯齿圆角矩形纯色指示条
private fun createBarBitmap(context: Context, colorInt: Int, widthDp: Float, heightDp: Float): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = (widthDp * density).toInt().coerceAtLeast(1)
    val height = (heightDp * density).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorInt
        style = Paint.Style.FILL
    }
    val radius = width / 2f
    canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    return bitmap
}

// 转换星期数字为本地化星期名称
private fun getDayOfWeekString(context: Context, day: Int): String {
    return when (day) {
        1 -> context.getString(R.string.day_monday)
        2 -> context.getString(R.string.day_tuesday)
        3 -> context.getString(R.string.day_wednesday)
        4 -> context.getString(R.string.day_thursday)
        5 -> context.getString(R.string.day_friday)
        6 -> context.getString(R.string.day_saturday)
        7 -> context.getString(R.string.day_sunday)
        else -> ""
    }
}

// 构建点击微件唤起主界面的待处理意图
private fun getOpenAppPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
