package top.msfxp.schedule.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.getString
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.koin.dsl.module
import platform.Foundation.NSData
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import platform.posix.memcpy
import top.msfxp.schedule.data.api.AppRelease
import top.msfxp.schedule.data.db.MIGRATION_3_4
import top.msfxp.schedule.data.db.ScheduleDatabase
import top.msfxp.schedule.data.model.AutoControlMode
import top.msfxp.schedule.data.model.SemesterDateHelper
import top.msfxp.schedule.data.model.effectiveStartDate
import top.msfxp.schedule.data.model.findSectionTimeSlot
import top.msfxp.schedule.data.repository.ExamRepository
import top.msfxp.schedule.data.repository.ScheduleRepository
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.di.commonModule
import top.msfxp.schedule.domain.EffectiveScheduleResolver
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.calendar_exam_title_format
import top.msfxp.schedule.shared.resources.exam_seat_number_format
import top.msfxp.schedule.shared.resources.notification_class_starting
import top.msfxp.schedule.shared.resources.test_notification_title
import top.msfxp.schedule.shared.resources.test_notification_wakeup_title
import top.msfxp.schedule.util.atTimeEpochMillis
import top.msfxp.schedule.util.currentEpochMillis
import top.msfxp.schedule.util.iosCoroutineExceptionHandler
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.msfxp.schedule.util.plusDays
import top.msfxp.schedule.util.todayLocalDate
import kotlin.coroutines.resume

// 获取 iOS 应用沙盒 Documents 目录路径并排除 iCloud 备份
@OptIn(ExperimentalForeignApi::class)
fun iosDocumentsDirectoryPath(): String {
    val urls = NSFileManager.defaultManager.URLsForDirectory(
        directory = NSDocumentDirectory,
        inDomains = NSUserDomainMask
    )
    val docUrl = urls.firstOrNull() as? NSURL
    docUrl?.let { url ->
        runCatching {
            url.setResourceValue(value = true, forKey = NSURLIsExcludedFromBackupKey, error = null)
        }
    }
    return requireNotNull(docUrl?.path) { "Unable to resolve iOS NSDocumentDirectory" }
}

// 创建 iOS 端 Room 数据库实例
fun createIosScheduleDatabase(): ScheduleDatabase {
    val dbFilePath = "${iosDocumentsDirectoryPath()}/cqust_schedule_database.db"
    return Room.databaseBuilder<ScheduleDatabase>(name = dbFilePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(MIGRATION_3_4)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
}

// 创建 iOS 端 DataStore 实例
fun createIosPreferencesDataStore(): DataStore<Preferences> {
    val path = "${iosDocumentsDirectoryPath()}/cqust_schedule_prefs.preferences_pb"
    return PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() })
}

// iOS 端壁纸存储与 Skia 图片解码实现
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
object IosPlatformWallpaperStorage : PlatformWallpaperStorage {
    private const val MAX_WALLPAPER_DIMENSION = 2160
    private const val THUMBNAIL_MAX_DIMENSION = 400

    private val wallpaperPath: String
        get() = "${iosDocumentsDirectoryPath()}/schedule_wallpaper.jpg"

    override fun hasWallpaperFile(): Boolean =
        NSFileManager.defaultManager.fileExistsAtPath(wallpaperPath)

    private fun decodeScaledImageBitmap(bytes: ByteArray, maxDimension: Int): ImageBitmap? {
        if (bytes.isEmpty()) return null
        val source = runCatching { Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
        return try {
            val w = source.width
            val h = source.height
            val longest = maxOf(w, h)
            if (longest <= maxDimension || longest <= 0) {
                return source.toComposeImageBitmap()
            }
            val scale = maxDimension.toFloat() / longest.toFloat()
            val targetW = (w * scale).toInt().coerceAtLeast(1)
            val targetH = (h * scale).toInt().coerceAtLeast(1)
            val surface = Surface.makeRasterN32Premul(targetW, targetH)
            try {
                surface.canvas.drawImageRect(
                    source,
                    Rect.makeWH(targetW.toFloat(), targetH.toFloat())
                )
                val scaled = surface.makeImageSnapshot()
                try {
                    scaled.toComposeImageBitmap()
                } finally {
                    scaled.close()
                }
            } finally {
                surface.close()
            }
        } finally {
            source.close()
        }
    }

    override suspend fun loadWallpaperImage(): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!hasWallpaperFile()) return@withContext null
        runCatching {
            val nsData = NSData.dataWithContentsOfFile(wallpaperPath) ?: return@runCatching null
            val length = nsData.length.toInt()
            val srcBytes = nsData.bytes ?: return@runCatching null
            if (length <= 0) return@runCatching null
            val bytes = ByteArray(length)
            bytes.usePinned { pinned ->
                memcpy(pinned.addressOf(0), srcBytes, nsData.length)
            }
            decodeScaledImageBitmap(bytes, MAX_WALLPAPER_DIMENSION)
        }.getOrNull()
    }

    override suspend fun saveWallpaperBytes(bytes: ByteArray): ImageBitmap? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext null
        val decoded = runCatching { decodeScaledImageBitmap(bytes, MAX_WALLPAPER_DIMENSION) }.getOrNull()
            ?: return@withContext null
        val nsData = bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
        val written = nsData.writeToFile(wallpaperPath, atomically = true)
        if (!written) return@withContext null
        decoded
    }

    override suspend fun clearWallpaperFile(): Boolean = withContext(Dispatchers.IO) {
        if (hasWallpaperFile()) {
            NSFileManager.defaultManager.removeItemAtPath(wallpaperPath, error = null)
        }
        true
    }

    private fun customDirPath(): String {
        val dir = "${iosDocumentsDirectoryPath()}/custom_wallpapers"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = dir,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
        return dir
    }

    private fun readFileBytes(path: String): ByteArray? {
        val nsData = NSData.dataWithContentsOfFile(path) ?: return null
        val length = nsData.length.toInt()
        val srcBytes = nsData.bytes ?: return null
        if (length <= 0) return null
        val bytes = ByteArray(length)
        bytes.usePinned { pinned ->
            memcpy(pinned.addressOf(0), srcBytes, nsData.length)
        }
        return bytes
    }

    override suspend fun listCustomWallpapers(): List<CustomWallpaperEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = customDirPath()
            val names = NSFileManager.defaultManager.contentsOfDirectoryAtPath(dir, error = null)
                ?.filterIsInstance<String>()
                ?.filter { it.endsWith(".jpg") }
                ?.sortedDescending()
                .orEmpty()
            names.mapNotNull { name ->
                val bytes = readFileBytes("$dir/$name") ?: return@mapNotNull null
                runCatching {
                    decodeScaledImageBitmap(bytes, THUMBNAIL_MAX_DIMENSION)?.let { bmp ->
                        CustomWallpaperEntry(id = name, bitmap = bmp)
                    }
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun addCustomWallpaper(bytes: ByteArray): CustomWallpaperEntry? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext null
        val decoded = runCatching { decodeScaledImageBitmap(bytes, THUMBNAIL_MAX_DIMENSION) }.getOrNull()
            ?: return@withContext null
        val id = "custom_${currentEpochMillis()}.jpg"
        val path = "${customDirPath()}/$id"
        val nsData = bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
        val written = nsData.writeToFile(path, atomically = true)
        if (!written) null else CustomWallpaperEntry(id = id, bitmap = decoded)
    }

    override suspend fun deleteCustomWallpaper(id: String): Boolean = withContext(Dispatchers.IO) {
        val path = "${customDirPath()}/$id"
        if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
        true
    }

    override suspend fun selectCustomWallpaper(id: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val bytes = readFileBytes("${customDirPath()}/$id") ?: return@withContext null
        saveWallpaperBytes(bytes)
    }

    override suspend fun readCustomWallpaperBytes(id: String): ByteArray? = withContext(Dispatchers.IO) {
        readFileBytes("${customDirPath()}/$id")
    }
}

// iOS 端文案提供器实现
object IosPlatformStringProvider : PlatformStringProvider {
    override fun syncSuccess(regularCount: Int, practicalCount: Int): String =
        "同步成功：$regularCount 门理论课，$practicalCount 项实践环节"

    override fun calendarSyncSuccess(): String = "课表已更新"
    override fun syncFailedDefault(): String = "同步失败，请稍后重试"
    override fun loginEmptyStudentId(): String = "请输入学号"
    override fun loginEmptyPassword(): String = "请输入统一身份认证密码"
    override fun loginConnectingHint(): String = "正在连接教务系统..."
    override fun loginFailedGeneral(): String = "登录失败，请检查学号密码或网络连接"
    override fun testCourseDefaultName(): String = "高等数学A(一)"
    override fun testCourseDefaultLocation(): String = "虎溪校区 H1201"
    override fun testCourseDefaultTeacher(): String = "张老师"
}

// iOS 端版本发布跳转实现，官网可用时打开下载与自签页，降级后尊重 release.htmlUrl
object IosPlatformReleaseInstaller : PlatformReleaseInstaller {
    override fun processReleaseDownload(release: AppRelease, onNotify: (String) -> Unit): Boolean {
        val targetUrl = if (release.htmlUrl.isNotBlank() && !release.htmlUrl.contains("cqust.msfxp.top")) {
            release.htmlUrl
        } else {
            "https://cqust.msfxp.top/#/download?platform=ios"
        }
        val opened = IosPlatformExternalHandler.openBrowser(targetUrl)
        if (opened) onNotify("已在浏览器打开下载页面")
        return opened
    }
}

// 前台通知展示代理：App 在前台时仍弹出横幅与声音
private class IosForegroundNotificationDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit
    ) {
        withCompletionHandler(
            UNNotificationPresentationOptionBanner or
                UNNotificationPresentationOptionList or
                UNNotificationPresentationOptionSound
        )
    }
}

// 系统以弱引用保存代理，需自身持有；实例在函数内创建，避免触发全局初始化器的 ObjC 分配问题
private var iosNotificationCenterDelegate: IosForegroundNotificationDelegate? = null

// 注册通知中心代理，使前台也能展示课前提醒与测试通知
fun installIosNotificationCenterDelegate() {
    val delegate = iosNotificationCenterDelegate
        ?: IosForegroundNotificationDelegate().also { iosNotificationCenterDelegate = it }
    UNUserNotificationCenter.currentNotificationCenter().delegate = delegate
}

// iOS 本地通知调度器：7 天滑动窗口规避系统 64 条上限
class IosNotificationScheduler(
    private val settingsRepository: SettingsRepository,
    private val scheduleRepository: ScheduleRepository,
    private val examRepository: ExamRepository
) : PlatformAutomationTester {

    private companion object {
        const val COURSE_PREFIX = "cqust_course_"
        const val EXAM_PREFIX = "cqust_exam_"
    }

    private data class ReminderTriggerKey(
        val reminderEnabled: Boolean,
        val remindBeforeMinutes: Int,
        val semesterId: String?,
        val semesterStartDate: String?,
        val totalWeeks: Int?,
        val courseCount: Int,
        val adjustmentCount: Int,
        val examCount: Int,
        val contentHash: Int
    )

    private val scope = CoroutineScope(SupervisorJob() + iosCoroutineExceptionHandler + Dispatchers.IO)
    private val rescheduleMutex = Mutex()

    @OptIn(FlowPreview::class)
    fun startObserving() {
        scope.launch {
            combine(
                settingsRepository.appSettingsFlow,
                scheduleRepository.currentSemesterFlow,
                scheduleRepository.allCoursesFlow,
                scheduleRepository.currentAdjustmentsFlow,
                examRepository.currentSemesterExamsFlow
            ) { settings, semester, courses, adjustments, exams ->
                val contentHash = 31 * (31 * courses.hashCode() + adjustments.hashCode()) + exams.hashCode()
                ReminderTriggerKey(
                    reminderEnabled = settings.reminderEnabled,
                    remindBeforeMinutes = settings.remindBeforeMinutes,
                    semesterId = semester?.id,
                    semesterStartDate = semester?.startDate,
                    totalWeeks = semester?.totalWeeks,
                    courseCount = courses.size,
                    adjustmentCount = adjustments.size,
                    examCount = exams.size,
                    contentHash = contentHash
                )
            }
                .distinctUntilChanged()
                .debounce(300L)
                .collectLatest { trigger ->
                    if (trigger.reminderEnabled) {
                        requestNotificationPermissionIfNeeded()
                    }
                    rescheduleUpcomingNotifications()
                }
        }
    }

    fun requestNotificationPermissionIfNeeded(onResult: ((Boolean) -> Unit)? = null) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        center.requestAuthorizationWithOptions(options) { granted, _ ->
            // 系统回调线程中抛异常会直接终止进程
            runCatching { onResult?.invoke(granted) }
        }
    }

    // 清除课表与考试排程通知
    private suspend fun clearScheduledCourseAndExamNotifications(center: UNUserNotificationCenter) {
        val idsToRemove = suspendCancellableCoroutine<List<String>> { cont ->
            center.getPendingNotificationRequestsWithCompletionHandler { requests ->
                runCatching {
                    val matched = requests
                        ?.filterIsInstance<UNNotificationRequest>()
                        ?.map { it.identifier }
                        ?.filter { it.startsWith(COURSE_PREFIX) || it.startsWith(EXAM_PREFIX) }
                        .orEmpty()
                    if (cont.isActive) cont.resume(matched)
                }.onFailure {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        }
        if (idsToRemove.isNotEmpty()) {
            center.removePendingNotificationRequestsWithIdentifiers(idsToRemove)
        }
    }

    // 注册未来 7 天课前与考试提醒：上限 48 条，低于系统 64 条限制
    suspend fun rescheduleUpcomingNotifications() = withContext(Dispatchers.IO) {
        rescheduleMutex.withLock {
            val center = UNUserNotificationCenter.currentNotificationCenter()
            clearScheduledCourseAndExamNotifications(center)

            val settings = settingsRepository.getAppSettingsOnce()
            if (!settings.reminderEnabled) return@withLock

            val semester = scheduleRepository.getCurrentSemesterOnce() ?: return@withLock
            val tableId = scheduleRepository.getOrCreateDefaultTableId()
            val allEvents = scheduleRepository.getAllEventsForSemester(tableId, semester.id)
            val adjustments = scheduleRepository.getAdjustmentsOnce(tableId, semester.id)
            val exams = examRepository.getExamsOnce(tableId, semester.id)
            val remindMinutes = settings.remindBeforeMinutes
            val nowMillis = currentEpochMillis()
            val today = todayLocalDate()

            var scheduledCount = 0
            val maxPending = 48

            for (offset in 0..6) {
                if (scheduledCount >= maxPending) break
                val targetDate = today.plusDays(offset)
                val weekNumber = SemesterDateHelper.calculateRawWeekNumber(
                    startDate = semester.effectiveStartDate,
                    targetDate = targetDate,
                    totalWeeks = semester.totalWeeks
                ) ?: continue

                val dayEvents = EffectiveScheduleResolver.resolveDayEvents(
                    allEvents = allEvents,
                    adjustments = adjustments,
                    weekNumber = weekNumber,
                    dayOfWeek = targetDate.isoDayOfWeekNumber
                )
                val startEvents = dayEvents
                    .groupBy { it.startSection }
                    .mapValues { (_, group) -> group.firstOrNull { it.isPractical } ?: group.first() }

                for ((section, ev) in startEvents) {
                    if (scheduledCount >= maxPending) break
                    val slot = findSectionTimeSlot(section) ?: continue
                    val startTime = runCatching { LocalTime.parse(slot.startTime) }.getOrNull() ?: continue
                    val triggerMillis = targetDate.atTimeEpochMillis(startTime) - remindMinutes * 60_000L
                    if (triggerMillis <= nowMillis) continue

                    val triggerTotalMinutes = (startTime.hour * 60 + startTime.minute) - remindMinutes
                    if (triggerTotalMinutes < 0) continue

                    val comps = NSDateComponents().apply {
                        year = targetDate.year.toLong()
                        month = targetDate.month.number.toLong()
                        day = targetDate.day.toLong()
                        hour = (triggerTotalMinutes / 60).toLong()
                        minute = (triggerTotalMinutes % 60).toLong()
                        second = 0
                    }
                    val bodyText = buildNotificationBody(listOf(ev.displayLocation, ev.teacher))
                    val content = UNMutableNotificationContent().apply {
                        setTitle(ev.inlineTitle)
                        setBody(bodyText)
                        setSound(UNNotificationSound.defaultSound)
                    }
                    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
                        dateComponents = comps,
                        repeats = false
                    )
                    val reqId = "$COURSE_PREFIX${targetDate}_${section}"
                    val request = UNNotificationRequest.requestWithIdentifier(reqId, content, trigger)
                    center.addNotificationRequest(request, withCompletionHandler = null)
                    scheduledCount++
                }

                // 当日考试提醒
                val dateStr = targetDate.toString()
                val dayExams = exams.filter { it.isScheduled && it.examDate == dateStr }
                dayExams.forEachIndexed { idx, exam ->
                    if (scheduledCount >= maxPending) return@forEachIndexed
                    val startTime = exam.startTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                        ?: return@forEachIndexed
                    val triggerMillis = targetDate.atTimeEpochMillis(startTime) - remindMinutes * 60_000L
                    if (triggerMillis <= nowMillis) return@forEachIndexed
                    val triggerTotalMinutes = (startTime.hour * 60 + startTime.minute) - remindMinutes
                    if (triggerTotalMinutes < 0) return@forEachIndexed

                    val comps = NSDateComponents().apply {
                        year = targetDate.year.toLong()
                        month = targetDate.month.number.toLong()
                        day = targetDate.day.toLong()
                        hour = (triggerTotalMinutes / 60).toLong()
                        minute = (triggerTotalMinutes % 60).toLong()
                        second = 0
                    }
                    val seatText = exam.seatNo
                        ?.takeIf { it.isNotBlank() }
                        ?.let { getString(Res.string.exam_seat_number_format, it) }
                        .orEmpty()
                    val titleText = getString(Res.string.calendar_exam_title_format, exam.courseName)
                    val bodyText = buildNotificationBody(listOf(exam.displayPosition, seatText), separator = " ")
                    val content = UNMutableNotificationContent().apply {
                        setTitle(titleText)
                        setBody(bodyText)
                        setSound(UNNotificationSound.defaultSound)
                    }
                    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
                        dateComponents = comps,
                        repeats = false
                    )
                    val reqId = "$EXAM_PREFIX${targetDate}_$idx"
                    val request = UNNotificationRequest.requestWithIdentifier(reqId, content, trigger)
                    center.addNotificationRequest(request, withCompletionHandler = null)
                    scheduledCount++
                }
            }
        }
    }

    override fun sendTestNotification(courseName: String, position: String, teacher: String) {
        requestNotificationPermissionIfNeeded { granted ->
            if (!granted) return@requestNotificationPermissionIfNeeded
            scope.launch {
                postTestNotification(
                    identifier = "cqust_test_now",
                    title = getString(Res.string.test_notification_title, courseName),
                    body = buildNotificationBody(listOf(position, teacher)),
                    delaySeconds = 1.0
                )
            }
        }
    }

    override fun scheduleDelayed30sTestNotification(courseName: String, position: String, teacher: String) {
        requestNotificationPermissionIfNeeded { granted ->
            if (!granted) return@requestNotificationPermissionIfNeeded
            scope.launch {
                postTestNotification(
                    identifier = "cqust_test_30s",
                    title = getString(Res.string.test_notification_wakeup_title, courseName),
                    body = buildNotificationBody(listOf(position, teacher)),
                    delaySeconds = 30.0
                )
            }
        }
    }

    // 构建通知正文：拼接非空片段，全空时回退“即将开始上课”
    private suspend fun buildNotificationBody(parts: List<String>, separator: String = " · "): String =
        parts.filter { it.isNotBlank() }
            .joinToString(separator)
            .ifBlank { getString(Res.string.notification_class_starting) }

    // 发送延迟指定秒数的测试通知
    private suspend fun postTestNotification(
        identifier: String,
        title: String,
        body: String,
        delaySeconds: Double
    ) {
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
            setSound(UNNotificationSound.defaultSound)
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(delaySeconds, repeats = false)
        val request = UNNotificationRequest.requestWithIdentifier(identifier, content, trigger)
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request, null)
    }

    override suspend fun testToggleModeImmediately(mode: AutoControlMode) = Unit
    override fun scheduleDelayed30sDndTest() = Unit
}

// iOS 端 Koin 依赖注入模块
val iosModule = module {
    includes(commonModule)

    single { createIosScheduleDatabase() }
    single { createIosPreferencesDataStore() }
    single<PlatformWallpaperStorage> { IosPlatformWallpaperStorage }
    single<PlatformStringProvider> { IosPlatformStringProvider }
    single(createdAtStart = true) {
        IosCalendarSync(get(), get(), get()).apply {
            startObserving()
        }
    }
    single<PlatformCalendarSync> { get<IosCalendarSync>() }
    single<PlatformReleaseInstaller> { IosPlatformReleaseInstaller }

    single(createdAtStart = true) {
        IosNotificationScheduler(get(), get(), get()).apply {
            startObserving()
        }
    }
    single<PlatformAutomationTester> { get<IosNotificationScheduler>() }

    single(createdAtStart = true) {
        IosWidgetSnapshotExporter(get(), get(), get()).apply {
            startObserving()
        }
    }
}
