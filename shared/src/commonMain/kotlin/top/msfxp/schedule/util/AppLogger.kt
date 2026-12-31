package top.msfxp.schedule.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.concurrent.Volatile
import kotlin.time.Instant

// 日志级别枚举
enum class LogLevel(val tag: String, val label: String) {
    DEBUG("D", "DEBUG"),
    INFO("I", "INFO "),
    WARN("W", "WARN "),
    ERROR("E", "ERROR")
}

// 单条内存诊断日志
data class AppLogEntry(
    val timestampMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val rawLine: String? = null
) {
    private val formattedText: String by lazy(LazyThreadSafetyMode.NONE) {
        if (!rawLine.isNullOrEmpty()) return@lazy rawLine
        val dt = Instant.fromEpochMilliseconds(timestampMillis)
            .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
        val ms = ((timestampMillis % 1000L) + 1000L) % 1000L
        val time = buildString {
            append(dt.year.toString().padStart(4, '0'))
            append('-')
            append(dt.month.number.toString().padStart(2, '0'))
            append('-')
            append(dt.day.toString().padStart(2, '0'))
            append(' ')
            append(dt.hour.toString().padStart(2, '0'))
            append(':')
            append(dt.minute.toString().padStart(2, '0'))
            append(':')
            append(dt.second.toString().padStart(2, '0'))
            append('.')
            append(ms.toString().padStart(3, '0'))
        }
        "$time [${level.label}] [$tag] $message"
    }

    // 格式化为标准单行诊断日志
    fun format(): String = formattedText
}

// 平台日志文件存储接口：实现内禁止调用 AppLogger 以防递归
interface AppLogFileStore {
    fun appendLine(line: String)
    fun readRecentLines(limit: Int): List<String>
    fun clear()
    fun shareLogFile(title: String): Boolean
}

// 跨平台诊断日志管理器：禁止记录学号、密码、Cookie、Token 等敏感信息
object AppLogger {
    const val MAX_LOG_FILE_BYTES: Long = 3L * 1024L * 1024L
    const val TRIM_TARGET_BYTES: Long = 2L * 1024L * 1024L
    const val LOG_FILE_NAME: String = "app_diagnostic.log"
    private const val MAX_ENTRIES = 500
    private val LOG_LINE_REGEX =
        Regex("""^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3} \[(DEBUG|INFO |WARN |ERROR)\] \[([^\]]+)\] (.*)$""")
    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    // 平台控制台输出委托
    @Volatile
    var platformPrinter: ((LogLevel, String, String, Throwable?) -> Unit)? = null

    // 平台持久化文件存储委托
    @Volatile
    var fileStore: AppLogFileStore? = null

    // 绑定并异步预加载历史日志，禁止主线程同步阻塞冷启动
    fun attachFileStore(store: AppLogFileStore) {
        fileStore = store
        ioScope.launch {
            val restored = store.readRecentLines(MAX_ENTRIES).mapNotNull { parseEntryLine(it) }
            if (restored.isEmpty()) return@launch
            while (true) {
                val current = _entries.value
                val merged = (restored + current).takeLast(MAX_ENTRIES)
                if (_entries.compareAndSet(current, merged)) break
            }
        }
    }

    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message, null)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message, null)
    fun w(tag: String, message: String, throwable: Throwable? = null) = log(LogLevel.WARN, tag, message, throwable)
    fun e(tag: String, message: String, throwable: Throwable? = null) = log(LogLevel.ERROR, tag, message, throwable)

    // 写入一条日志并按上限裁剪旧条目
    private fun log(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
        val finalMessage = if (throwable != null) {
            val causeSuffix = throwable.cause?.let { ", cause=${it::class.simpleName}" }.orEmpty()
            val detail = throwable.message?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
            "$message (${throwable::class.simpleName}$detail$causeSuffix)"
        } else {
            message
        }
        val entry = AppLogEntry(
            timestampMillis = currentEpochMillis(),
            level = level,
            tag = tag,
            message = finalMessage
        )
        while (true) {
            val current = _entries.value
            val next = if (current.size >= MAX_ENTRIES) {
                current.drop(current.size - MAX_ENTRIES + 1) + entry
            } else {
                current + entry
            }
            if (_entries.compareAndSet(current, next)) break
        }
        fileStore?.appendLine(entry.format())
        platformPrinter?.invoke(level, tag, message, throwable)
    }

    // 分享持久化日志文件
    fun shareLogFile(title: String): Boolean = fileStore?.shareLogFile(title) ?: false

    // 清空内存与持久化日志
    fun clear() {
        _entries.value = emptyList()
        fileStore?.clear()
    }

    // 从历史日志行还原为展示条目
    private fun parseEntryLine(line: String): AppLogEntry? {
        val trimmed = line.trimEnd()
        if (trimmed.isEmpty()) return null
        val match = LOG_LINE_REGEX.find(trimmed) ?: return AppLogEntry(
                timestampMillis = currentEpochMillis(),
                level = LogLevel.INFO,
                tag = "History",
                message = trimmed,
                rawLine = trimmed
            )
        val level = when (match.groupValues[1].trim()) {
            "DEBUG" -> LogLevel.DEBUG
            "INFO" -> LogLevel.INFO
            "WARN" -> LogLevel.WARN
            "ERROR" -> LogLevel.ERROR
            else -> LogLevel.INFO
        }
        return AppLogEntry(
            timestampMillis = currentEpochMillis(),
            level = level,
            tag = match.groupValues[2],
            message = match.groupValues[3],
            rawLine = trimmed
        )
    }
}
