package top.msfxp.schedule.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSISOLatin1StringEncoding
import platform.Foundation.NSPropertyListImmutable
import platform.Foundation.NSPropertyListSerialization
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.SemesterDateHelper
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.data.model.parseCoursePaletteJson
import top.msfxp.schedule.data.model.resolveExamColorIndex
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.ioDispatcher
import top.msfxp.schedule.util.iosCoroutineExceptionHandler
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.msfxp.schedule.util.plusDays
import top.msfxp.schedule.util.todayLocalDate

private const val TAG = "IosWidgetSnapshot"
const val IOS_WIDGET_APP_GROUP = "group.top.msfxp.schedule.ios"
private const val SNAPSHOT_FILE_NAME = "widget-snapshot.json"
private const val SNAPSHOT_VERSION = 1
private const val EXPORT_DAYS_AHEAD = 30

private var globalWidgetReloadHandler: (() -> Unit)? = null
private var activeWidgetSnapshotExporter: IosWidgetSnapshotExporter? = null

// 供 Swift 侧注册 WidgetCenter.shared.reloadTimelines 回调
fun registerIosWidgetReloadHandler(handler: () -> Unit) {
    globalWidgetReloadHandler = handler
}

// 供平台桥接手动触发真实课表快照刷新
fun requestIosWidgetRefresh(): Boolean {
    return activeWidgetSnapshotExporter?.triggerManualRefresh() ?: false
}

// 供平台桥接写入模拟课表快照用于小组件联调
fun requestIosWidgetMockPreview(): Boolean {
    return activeWidgetSnapshotExporter?.exportMockSnapshot() ?: false
}

@Serializable
data class WidgetSnapshotItem(
    val title: String,
    val subtitle: String,
    val startTime: String,
    val endTime: String,
    val colorHex: String,
    val isExam: Boolean = false
)

@Serializable
data class WidgetSnapshotDay(
    val date: String,
    val weekday: Int,
    val weekNumber: Int?,
    val isVacation: Boolean,
    val items: List<WidgetSnapshotItem>
)

@Serializable
data class WidgetSnapshotPayload(
    val version: Int = SNAPSHOT_VERSION,
    val generatedDate: String,
    val expiresDate: String,
    val days: List<WidgetSnapshotDay>
)

// iOS 小组件 JSON 快照导出器：供 WidgetKit 离线读取，避免加载 Room
class IosWidgetSnapshotExporter(
    private val scheduleRepository: ScheduleRepository,
    private val settingsRepository: SettingsRepository,
    private val examRepository: ExamRepository
) {
    private val json = Json { encodeDefaults = true }
    private val observerScope = CoroutineScope(SupervisorJob() + iosCoroutineExceptionHandler + ioDispatcher)
    private var isObserving = false
    private var lastPayloadJson: String? = null

    @OptIn(FlowPreview::class)
    fun startObserving() {
        activeWidgetSnapshotExporter = this
        if (isObserving) return
        isObserving = true
        combine(
            settingsRepository.appSettingsFlow,
            scheduleRepository.currentSemesterFlow,
            scheduleRepository.allCoursesFlow,
            scheduleRepository.currentAdjustmentsFlow,
            examRepository.currentSemesterExamsFlow
        ) { settings, semester, courses, adjustments, exams ->
            listOf(
                settings.customCourseColorsJson,
                semester?.id.orEmpty(),
                semester?.startDate.orEmpty(),
                semester?.totalWeeks.toString(),
                courses.hashCode().toString(),
                adjustments.hashCode().toString(),
                exams.hashCode().toString()
            ).joinToString("|")
        }
            .distinctUntilChanged()
            .debounce(500L)
            .onEach { exportSnapshot() }
            .catch { e -> AppLogger.w(TAG, "Widget snapshot observer error: ${e.message}") }
            .launchIn(observerScope)
    }

    fun triggerManualRefresh(): Boolean {
        val hasAppGroup = NSFileManager.defaultManager
            .containerURLForSecurityApplicationGroupIdentifier(IOS_WIDGET_APP_GROUP) != null
        if (!hasAppGroup) return false
        observerScope.launch { exportSnapshot(force = true) }
        return true
    }

    fun exportMockSnapshot(): Boolean {
        return try {
            val today = todayLocalDate()
            val tomorrow = today.plusDays(1)
            val payload = WidgetSnapshotPayload(
                generatedDate = today.toString(),
                expiresDate = tomorrow.toString(),
                days = listOf(
                    WidgetSnapshotDay(
                        date = today.toString(),
                        weekday = today.isoDayOfWeekNumber,
                        weekNumber = 16,
                        isVacation = false,
                        items = listOf(
                            WidgetSnapshotItem(
                                title = "高等数学",
                                subtitle = "笃行楼 201 · 张老师",
                                startTime = "08:30",
                                endTime = "10:10",
                                colorHex = "#4A90E2"
                            ),
                            WidgetSnapshotItem(
                                title = "大学物理",
                                subtitle = "慎思楼 305 · 李老师",
                                startTime = "10:30",
                                endTime = "12:10",
                                colorHex = "#50BFA5"
                            )
                        )
                    ),
                    WidgetSnapshotDay(
                        date = tomorrow.toString(),
                        weekday = tomorrow.isoDayOfWeekNumber,
                        weekNumber = 16,
                        isVacation = false,
                        items = listOf(
                            WidgetSnapshotItem(
                                title = "程序设计基础",
                                subtitle = "实验楼 B304 · 王老师",
                                startTime = "14:00",
                                endTime = "15:40",
                                colorHex = "#9B72CF"
                            )
                        )
                    )
                )
            )
            val encoded = json.encodeToString(payload)
            val written = writeSnapshotAtomically(encoded)
            if (written) {
                lastPayloadJson = null
                globalWidgetReloadHandler?.invoke()
            }
            written
        } catch (e: Exception) {
            AppLogger.w(TAG, "Export mock widget snapshot failed: ${e.message}")
            false
        }
    }

    suspend fun exportSnapshot(force: Boolean = false): Boolean {
        return try {
            val payload = buildSnapshotPayload()
            val encoded = json.encodeToString(payload)
            if (!force && encoded == lastPayloadJson) return false

            val written = writeSnapshotAtomically(encoded)
            if (written) {
                lastPayloadJson = encoded
                globalWidgetReloadHandler?.invoke()
            }
            written
        } catch (e: Exception) {
            AppLogger.w(TAG, "Export widget snapshot failed: ${e.message}")
            false
        }
    }

    private suspend fun buildSnapshotPayload(): WidgetSnapshotPayload {
        val today = todayLocalDate()
        val semester = scheduleRepository.getCurrentSemesterOnce()
        val semesterId = semester?.id.orEmpty()
        val totalWeeks = semester?.totalWeeks ?: 20
        val startDate = semester.effectiveStartDate
        val tableId = scheduleRepository.getOrCreateDefaultTableId()

        val settings = settingsRepository.getAppSettingsOnce()
        val palette = parseCoursePaletteJson(settings.customCourseColorsJson)
        val allEvents = if (semesterId.isBlank()) {
            emptyList()
        } else {
            scheduleRepository.getAllEventsForSemester(tableId, semesterId)
        }
        val adjustments = if (semesterId.isBlank()) {
            emptyList()
        } else {
            scheduleRepository.getAdjustmentsOnce(tableId, semesterId)
        }
        val colorIndexMap = if (semesterId.isBlank()) {
            emptyMap()
        } else {
            scheduleRepository.getAllCoursesWithEventsOnce(tableId, semesterId)
                .associate { it.course.id to it.course.colorIndex }
        }
        val examsByDate: Map<String, List<ExamRecord>> = if (semesterId.isBlank()) {
            emptyMap()
        } else {
            examRepository.getExamsOnce(tableId, semesterId)
                .filter { it.isScheduled && !it.examDate.isNullOrBlank() }
                .groupBy { it.examDate.orEmpty() }
        }

        val days = (-1..EXPORT_DAYS_AHEAD).map { offset ->
            val targetDate = today.plusDays(offset)
            val weekNumber = SemesterDateHelper.calculateRawWeekNumber(startDate, targetDate, totalWeeks)
            val isVacation = weekNumber == null
            val items = if (isVacation || semesterId.isBlank()) {
                emptyList()
            } else {
                buildDayItems(
                    targetDate = targetDate,
                    weekNumber = weekNumber,
                    allEvents = allEvents,
                    adjustments = adjustments,
                    palette = palette,
                    colorIndexMap = colorIndexMap,
                    dayExams = examsByDate[targetDate.toString()].orEmpty()
                )
            }
            WidgetSnapshotDay(
                date = targetDate.toString(),
                weekday = targetDate.isoDayOfWeekNumber,
                weekNumber = weekNumber,
                isVacation = isVacation,
                items = items
            )
        }

        return WidgetSnapshotPayload(
            generatedDate = today.toString(),
            expiresDate = today.plusDays(EXPORT_DAYS_AHEAD).toString(),
            days = days
        )
    }

    private fun buildDayItems(
        targetDate: LocalDate,
        weekNumber: Int,
        allEvents: List<top.msfxp.schedule.data.model.CourseEventWithMeta>,
        adjustments: List<top.msfxp.schedule.data.model.CourseAdjustment>,
        palette: List<CourseColor>,
        colorIndexMap: Map<String, Int>,
        dayExams: List<ExamRecord>
    ): List<WidgetSnapshotItem> {
        val courses = scheduleRepository.buildTodayCourseItems(
            allEvents = allEvents,
            adjustments = adjustments,
            dayOfWeek = targetDate.isoDayOfWeekNumber,
            currentWeek = weekNumber
        )
        val courseItems = courses.map { item ->
            val color = palette.getCourseColor(item.event.colorIndex).light
            WidgetSnapshotItem(
                title = item.event.courseName,
                subtitle = listOf(item.event.displayLocation.trim(), item.event.teacher.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
                startTime = item.startTime,
                endTime = item.endTime,
                colorHex = color.toHexRgb(),
                isExam = false
            )
        }
        val examItems = dayExams.map { exam ->
            val color = palette.getCourseColor(resolveExamColorIndex(exam, colorIndexMap)).light
            val start = exam.startTime.orEmpty()
            val end = exam.endTime.orEmpty()
            val seat = exam.seatNo?.takeIf { it.isNotBlank() }?.let { "${it}号座位" }.orEmpty()
            WidgetSnapshotItem(
                title = "[考] ${exam.courseName}",
                subtitle = listOf(exam.displayPosition, seat)
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
                startTime = start,
                endTime = end,
                colorHex = color.toHexRgb(),
                isExam = true
            )
        }
        return (courseItems + examItems)
            .sortedWith(compareBy({ parseMinutes(it.startTime) }, { if (it.isExam) 0 else 1 }))
    }

    // 从包内 embedded.mobileprovision 提取当前实际生效的 App Group 列表
    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun readProvisionedAppGroups(): List<String> {
        val url = NSBundle.mainBundle.URLForResource("embedded", withExtension = "mobileprovision")
            ?: return emptyList()
        val rawData = NSData.dataWithContentsOfURL(url) ?: return emptyList()
        val rawText = NSString.create(data = rawData, encoding = NSISOLatin1StringEncoding)
            ?.toString()
            ?: return emptyList()
        val start = rawText.indexOf("<?xml")
        val endTag = "</plist>"
        val end = rawText.indexOf(endTag, startIndex = start.coerceAtLeast(0))
        if (start < 0 || end < 0) return emptyList()
        val xmlText = rawText.substring(start, end + endTag.length)
        val xmlData = NSString.create(string = xmlText).dataUsingEncoding(NSUTF8StringEncoding)
            ?: return emptyList()
        val plist = NSPropertyListSerialization.propertyListWithData(
            data = xmlData,
            options = NSPropertyListImmutable,
            format = null,
            error = null
        ) as? Map<*, *> ?: return emptyList()
        val entitlements = plist["Entitlements"] as? Map<*, *> ?: return emptyList()
        val groups = entitlements["com.apple.security.application-groups"] as? List<*>
            ?: return emptyList()
        return groups.mapNotNull { it as? String }
            .filter { it.isNotBlank() && !it.contains('*') }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun resolveAppGroupContainerUrl(): NSURL? {
        val manager = NSFileManager.defaultManager
        for (groupId in readProvisionedAppGroups()) {
            manager.containerURLForSecurityApplicationGroupIdentifier(groupId)
                ?.let { return it }
        }
        manager.containerURLForSecurityApplicationGroupIdentifier(IOS_WIDGET_APP_GROUP)
            ?.let { return it }
        val bundleId = NSBundle.mainBundle.bundleIdentifier?.takeIf { it.isNotBlank() }
            ?: return null
        val fallbackGroup = "group.$bundleId"
        return manager.containerURLForSecurityApplicationGroupIdentifier(fallbackGroup)
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun writeSnapshotAtomically(content: String): Boolean {
        val containerUrl: NSURL = resolveAppGroupContainerUrl()
            ?: run {
                AppLogger.d(TAG, "App Group container unavailable, skip snapshot write.")
                return false
            }
        val targetUrl = containerUrl.URLByAppendingPathComponent(SNAPSHOT_FILE_NAME) ?: return false
        val nsString = NSString.create(string = content)
        val data: NSData = nsString.dataUsingEncoding(NSUTF8StringEncoding) ?: return false
        return data.writeToURL(targetUrl, atomically = true)
    }

    private fun parseMinutes(text: String): Int {
        return try {
            val time = LocalTime.parse(text)
            time.hour * 60 + time.minute
        } catch (_: Exception) {
            Int.MAX_VALUE
        }
    }

    private fun androidx.compose.ui.graphics.Color.toHexRgb(): String {
        val r = (red * 255f).toInt().coerceIn(0, 255)
        val g = (green * 255f).toInt().coerceIn(0, 255)
        val b = (blue * 255f).toInt().coerceIn(0, 255)
        return "#" +
            r.toString(16).padStart(2, '0') +
            g.toString(16).padStart(2, '0') +
            b.toString(16).padStart(2, '0')
    }
}
