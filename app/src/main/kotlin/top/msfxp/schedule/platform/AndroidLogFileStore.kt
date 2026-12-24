package top.msfxp.schedule.platform

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import top.msfxp.schedule.util.AppLogFileStore
import top.msfxp.schedule.util.AppLogger
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.Executors

// Android 诊断日志文件存储与系统分享实现（上限 3MB，超过后按行保留最新 2MB）
class AndroidLogFileStore(
    private val context: Context
) : AppLogFileStore {
    private val executor = Executors.newSingleThreadExecutor()
    private val logDir: File
        get() = File(context.filesDir, "logs").apply { if (!exists()) mkdirs() }
    private val logFile: File
        get() = File(logDir, AppLogger.LOG_FILE_NAME)

    override fun appendLine(line: String) {
        executor.execute {
            try {
                val file = logFile
                file.appendText("$line\n", Charsets.UTF_8)
                trimIfNeeded(file)
            } catch (_: Exception) {
            }
        }
    }

    override fun readRecentLines(limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        return runCatching {
            val file = logFile
            if (!file.exists() || file.length() == 0L) return@runCatching emptyList()
            val tailBytes = readTailBytes(file, 128L * 1024L)
            val text = tailBytes.toString(Charsets.UTF_8)
            val lines = text.lines().filter { it.isNotBlank() }
            lines.takeLast(limit)
        }.getOrDefault(emptyList())
    }

    override fun clear() {
        executor.execute {
            try {
                val file = logFile
                if (file.exists()) file.writeText("", Charsets.UTF_8)
            } catch (_: Exception) {
            }
        }
    }

    override fun shareLogFile(title: String): Boolean {
        return runCatching {
            // 触发一次排队屏障，确保刚写入的日志已落盘
            executor.submit {}.get()
            val file = logFile
            if (!file.exists() || file.length() == 0L) return@runCatching false

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    // 超过 3MB 上限时，按行对齐截断保留最新 2MB
    private fun trimIfNeeded(file: File) {
        if (file.length() <= AppLogger.MAX_LOG_FILE_BYTES) return
        val keptBytes = readTailBytes(file, AppLogger.TRIM_TARGET_BYTES)
        val firstNewline = keptBytes.indexOf('\n'.code.toByte())
        val aligned = if (firstNewline >= 0 && firstNewline + 1 < keptBytes.size) {
            keptBytes.copyOfRange(firstNewline + 1, keptBytes.size)
        } else {
            keptBytes
        }
        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        tmpFile.writeBytes(aligned)
        if (!tmpFile.renameTo(file)) {
            file.writeBytes(aligned)
            tmpFile.delete()
        }
    }

    // 读取文件尾部最多 maxBytes 字节
    private fun readTailBytes(file: File, maxBytes: Long): ByteArray {
        RandomAccessFile(file, "r").use { raf ->
            val len = raf.length()
            val readLen = len.coerceAtMost(maxBytes).toInt()
            raf.seek(len - readLen)
            val buffer = ByteArray(readLen)
            raf.readFully(buffer)
            return buffer
        }
    }
}
