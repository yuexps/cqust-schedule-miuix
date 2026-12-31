package top.msfxp.schedule.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.msfxp.schedule.R
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.DefaultTimeSlots
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.NonStandardTimeSlots
import top.msfxp.schedule.data.model.SemesterDateHelper
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.findSectionTimeSlot
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.domain.EffectiveScheduleResolver
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.atTimeEpochMillis
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.msfxp.schedule.util.nowLocalTime
import top.msfxp.schedule.util.plusDays
import top.msfxp.schedule.util.todayLocalDate
import java.util.concurrent.TimeUnit

// 定时注册每日课前提醒与上课免打扰闹钟
class DndSchedulerWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams), KoinComponent {

    private val scheduleRepository: ScheduleRepository by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val examRepository: ExamRepository by inject()

    companion object {
        private const val WORK_NAME = "cqust_daily_dnd_scheduler"
        private const val IMMEDIATE_WORK_NAME = "cqust_immediate_dnd_scheduler"

        private val MAX_SECTION_COUNT = DefaultTimeSlots.size

        // 需排程与注销的节次集合，含非标准作息节次
        private val SCHEDULABLE_SECTIONS =
            NonStandardTimeSlots.map { it.sectionNumber } + (1..MAX_SECTION_COUNT).toList()
        private const val MAX_EXAM_PER_DAY = 6

        // 注册后台周期性调度任务
        fun enqueuePeriodicWork(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<DndSchedulerWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }

        // 立即触发一次全量课程闹钟扫描与注册
        fun triggerImmediately(context: Context) {
            val workRequest = OneTimeWorkRequestBuilder<DndSchedulerWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }

        // 计算基于节次时隙的唯一请求码
        fun buildRequestCode(tag: String, date: LocalDate, section: Int): Int {
            val tagCode = when (tag) {
                "REMIND" -> 1
                "NOTIFY" -> 2
                "DND_START" -> 3
                "DND_END" -> 4
                "EXAM_REMIND" -> 5
                "EXAM_NOTIFY" -> 6
                else -> (tag.hashCode() and 0x0F) + 7
            }
            val daySlot = (date.toEpochDays().toInt() % 3660 + 3660) % 3660
            val sectionSlot = (section + 32).coerceIn(0, 63)
            return ((tagCode shl 18) or (daySlot shl 6) or sectionSlot) and 0x7FFFFFFF
        }
    }

    // 课表调度运行环境数据
    private data class ScheduleContext(
        val semester: top.msfxp.schedule.data.model.Semester,
        val allEvents: List<CourseEventWithMeta>,
        val adjustments: List<CourseAdjustment>,
        val settings: top.msfxp.schedule.data.model.AppSettings,
        val exams: List<ExamRecord>
    )

    // 扫描今明两天课程并注册精确闹钟
    override suspend fun doWork(): Result {
        return try {
            val settings = settingsRepository.getAppSettingsOnce()
            val currentSemester = scheduleRepository.getCurrentSemesterOnce() ?: return Result.success()
            val tableId = scheduleRepository.getOrCreateDefaultTableId()
            val allEvents = scheduleRepository.getAllEventsForSemester(tableId, currentSemester.id)
            val adjustments = scheduleRepository.getAdjustmentsOnce(tableId, semesterId = currentSemester.id)
            val alarmManager = context.getSystemService<AlarmManager>() ?: return Result.success()

            val scheduleContext = ScheduleContext(
                semester = currentSemester,
                allEvents = allEvents,
                adjustments = adjustments,
                settings = settings,
                exams = examRepository.getExamsOnce(tableId, currentSemester.id)
            )

            val today = todayLocalDate()
            for (targetDate in (0..6).map { today.plusDays(it) }) {
                syncAlarmsForDate(targetDate, scheduleContext, alarmManager)
                syncExamReminders(targetDate, scheduleContext, alarmManager)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("DndSchedulerWorker", "Sync alarms failed, retrying", e)
            Result.retry()
        }
    }

    // 同步指定日期各节次时隙闹钟，有课更新无课注销
    private suspend fun syncAlarmsForDate(
        targetDate: LocalDate,
        scheduleContext: ScheduleContext,
        alarmManager: AlarmManager
    ) {
        val semester = scheduleContext.semester
        val weekNumber = SemesterDateHelper.calculateRawWeekNumber(semester.effectiveStartDate, targetDate, semester.totalWeeks)
        val isToday = targetDate == todayLocalDate()
        val settings = scheduleContext.settings

        if (weekNumber == null) {
            cancelAllSlotsForDate(alarmManager, targetDate)
            if (isToday && CourseAlarmReceiver.isAudioModeActiveByApp(context)) {
                AudioModeControlService.applyMode(context, false, settings.autoControlMode)
            }
            return
        }

        val dayOfWeek = targetDate.isoDayOfWeekNumber
        val dayEvents = EffectiveScheduleResolver.resolveDayEvents(
            allEvents = scheduleContext.allEvents,
            adjustments = scheduleContext.adjustments,
            weekNumber = weekNumber,
            dayOfWeek = dayOfWeek
        )

        // 课前提醒同节次优先实践课，免打扰按合并区间排程
        val startEvents = dayEvents
            .groupBy { it.startSection }
            .mapValues { (_, group) -> group.firstOrNull { it.isPractical } ?: group.first() }
        val mergedDndRanges = EffectiveScheduleResolver.mergeDndSectionRanges(dayEvents)
        val dndStartSections = mergedDndRanges.map { it.first }.toSet()
        val dndEndSections = mergedDndRanges.map { it.second }.toSet()

        // 课中停课或调走导致当前无有效上课时，立即解除应用开启的免打扰
        if (isToday && CourseAlarmReceiver.isAudioModeActiveByApp(context)) {
            val nowTime = nowLocalTime()
            val isCurrentlyInClass = settings.autoDndEnabled && mergedDndRanges.any { (startSec, endSec) ->
                val startSlot = findSectionTimeSlot(startSec)
                val endSlot = findSectionTimeSlot(endSec) ?: startSlot
                val startTime = parseSlotTime(startSlot?.startTime, LocalTime(0, 0))
                val endTime = parseSlotTime(endSlot?.endTime, LocalTime(0, 0))
                nowTime in startTime..endTime
            }
            if (!isCurrentlyInClass) {
                AudioModeControlService.applyMode(context, false, settings.autoControlMode)
            }
        }

        // 非标准作息节次与标准作息节次一并排程
        for (section in SCHEDULABLE_SECTIONS) {
            val startEvent = startEvents[section]
            if (startEvent != null && settings.reminderEnabled) {
                scheduleReminder(startEvent, targetDate, settings.remindBeforeMinutes, alarmManager)
            } else {
                cancelAlarm(alarmManager, buildRequestCode("REMIND", targetDate, section))
            }

            if (section in dndStartSections && settings.autoDndEnabled) {
                scheduleDndStart(section, targetDate, alarmManager)
            } else {
                cancelAlarm(alarmManager, buildRequestCode("DND_START", targetDate, section))
            }

            if (section in dndEndSections && settings.autoDndEnabled) {
                scheduleDndEnd(section, targetDate, alarmManager)
            } else {
                cancelAlarm(alarmManager, buildRequestCode("DND_END", targetDate, section))
            }
        }
    }

    // 注册当日考试提醒闹钟
    private fun syncExamReminders(
        targetDate: LocalDate,
        scheduleContext: ScheduleContext,
        alarmManager: AlarmManager
    ) {
        for (index in 0 until MAX_EXAM_PER_DAY) {
            cancelAlarm(alarmManager, buildRequestCode("EXAM_REMIND", targetDate, index))
        }
        if (!scheduleContext.settings.reminderEnabled) return

        val dateStr = targetDate.toString()
        val exams = scheduleContext.exams.filter { it.isScheduled && it.examDate == dateStr }
        exams.take(MAX_EXAM_PER_DAY).forEachIndexed { index, exam ->
            val startTime = parseExamTime(exam.startTime) ?: return@forEachIndexed
            val triggerMillis = targetDate.atTimeEpochMillis(startTime) -
                scheduleContext.settings.remindBeforeMinutes * 60_000L
            if (triggerMillis <= System.currentTimeMillis()) return@forEachIndexed

            val reqCode = buildRequestCode("EXAM_REMIND", targetDate, index)
            val notifyId = buildRequestCode("EXAM_NOTIFY", targetDate, index)
            val seatText = exam.seatNo?.takeIf { it.isNotBlank() }
                ?.let { context.getString(R.string.exam_seat_number_format, it) }
                .orEmpty()
            val positionText = listOf(exam.displayPosition, seatText)
                .filter { it.isNotBlank() }
                .joinToString(" ")

            val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
                putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, exam.courseName)
                putExtra(CourseAlarmReceiver.EXTRA_COURSE_POSITION, positionText)
                putExtra(CourseAlarmReceiver.EXTRA_NOTIFICATION_ID, notifyId)
                putExtra(CourseAlarmReceiver.EXTRA_IS_EXAM, true)
                putExtra(CourseAlarmReceiver.EXTRA_DATE, dateStr)
            }
            setExactAlarm(alarmManager, triggerMillis, createPendingIntent(reqCode, intent))
        }
    }

    // 解析考试起始时刻
    private fun parseExamTime(text: String?): LocalTime? {
        if (text.isNullOrBlank()) return null
        return runCatching { LocalTime.parse(text) }.getOrNull()
    }

    // 注册单门课程的课前提醒闹钟
    private fun scheduleReminder(
        event: CourseEventWithMeta,
        targetDate: LocalDate,
        remindMinutes: Int,
        alarmManager: AlarmManager
    ) {
        val slot = findSectionTimeSlot(event.startSection)
        val startTime = parseSlotTime(slot?.startTime, LocalTime(8, 30))
        val triggerMillis = targetDate.atTimeEpochMillis(startTime) - remindMinutes * 60_000L

        if (triggerMillis <= System.currentTimeMillis()) return

        val reqCode = buildRequestCode("REMIND", targetDate, event.startSection)
        val notifyId = buildRequestCode("NOTIFY", targetDate, event.startSection)
        val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, event.inlineTitle)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_POSITION, event.displayLocation)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_TEACHER, event.teacher)
            putExtra(CourseAlarmReceiver.EXTRA_NOTIFICATION_ID, notifyId)
            putExtra(CourseAlarmReceiver.EXTRA_SECTION, event.startSection)
            putExtra(CourseAlarmReceiver.EXTRA_DATE, targetDate.toString())
        }
        setExactAlarm(alarmManager, triggerMillis, createPendingIntent(reqCode, intent))
    }

    // 注册课堂免打扰开启闹钟
    private fun scheduleDndStart(
        startSection: Int,
        targetDate: LocalDate,
        alarmManager: AlarmManager
    ) {
        val slot = findSectionTimeSlot(startSection)
        val startTime = parseSlotTime(slot?.startTime, LocalTime(8, 30))
        val triggerMillis = targetDate.atTimeEpochMillis(startTime)

        if (triggerMillis <= System.currentTimeMillis()) return

        val reqCode = buildRequestCode("DND_START", targetDate, startSection)
        val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
            putExtra(CourseAlarmReceiver.EXTRA_DND_ACTION, CourseAlarmReceiver.DND_ACTION_START)
            putExtra(CourseAlarmReceiver.EXTRA_SECTION, startSection)
            putExtra(CourseAlarmReceiver.EXTRA_DATE, targetDate.toString())
        }
        setExactAlarm(alarmManager, triggerMillis, createPendingIntent(reqCode, intent))
    }

    // 注册课堂免打扰恢复闹钟
    private fun scheduleDndEnd(
        endSection: Int,
        targetDate: LocalDate,
        alarmManager: AlarmManager
    ) {
        val slot = findSectionTimeSlot(endSection)
        val endTime = parseSlotTime(slot?.endTime, LocalTime(9, 15))
        val triggerMillis = targetDate.atTimeEpochMillis(endTime)

        if (triggerMillis <= System.currentTimeMillis()) return

        val reqCode = buildRequestCode("DND_END", targetDate, endSection)
        val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
            putExtra(CourseAlarmReceiver.EXTRA_DND_ACTION, CourseAlarmReceiver.DND_ACTION_END)
        }
        setExactAlarm(alarmManager, triggerMillis, createPendingIntent(reqCode, intent))
    }

    // 注销指定日期的所有时隙闹钟
    private fun cancelAllSlotsForDate(alarmManager: AlarmManager, targetDate: LocalDate) {
        for (section in SCHEDULABLE_SECTIONS) {
            cancelAlarm(alarmManager, buildRequestCode("REMIND", targetDate, section))
            cancelAlarm(alarmManager, buildRequestCode("DND_START", targetDate, section))
            cancelAlarm(alarmManager, buildRequestCode("DND_END", targetDate, section))
        }
    }

    // 注销指定 RequestCode 的 PendingIntent 闹钟
    private fun cancelAlarm(alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, CourseAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    // 构造唯一 PendingIntent 广播
    private fun createPendingIntent(requestCode: Int, intent: Intent): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // 解析节次时间字符串
    private fun parseSlotTime(timeStr: String?, defaultTime: LocalTime): LocalTime {
        if (timeStr.isNullOrBlank()) return defaultTime
        return try {
            LocalTime.parse(timeStr)
        } catch (e: Exception) {
            AppLogger.w("DndSchedulerWorker", "Parse slot time failed, fallback to default", e)
            defaultTime
        }
    }

    // 设置精确或低电耗定时闹钟
    private fun setExactAlarm(alarmManager: AlarmManager, triggerMillis: Long, operation: PendingIntent) {
        if (alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            } catch (e: SecurityException) {
                AppLogger.w("DndSchedulerWorker", "Exact alarm denied, fallback to inexact alarm", e)
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
        }
    }
}
