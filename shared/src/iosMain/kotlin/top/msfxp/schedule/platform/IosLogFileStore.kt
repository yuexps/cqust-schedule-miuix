@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.msfxp.schedule.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.dataWithBytes
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.readDataToEndOfFile
import platform.Foundation.seekToEndOfFile
import platform.Foundation.seekToFileOffset
import platform.Foundation.writeData
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy
import top.msfxp.schedule.util.AppLogFileStore
import top.msfxp.schedule.util.AppLogger

// iOS 诊断日志文件存储与分享，上限 3MB 超出后按行保留最新 2MB
class IosLogFileStore : AppLogFileStore {
    private val fileManager = NSFileManager.defaultManager
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private fun resolveLogFilePath(): String? {
        val baseUrl = fileManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null
        ) ?: return null
        val basePath = baseUrl.path ?: return null
        val dirPath = "$basePath/logs"
        if (!fileManager.fileExistsAtPath(dirPath)) {
            fileManager.createDirectoryAtPath(
                path = dirPath,
                withIntermediateDirectories = true,
                attributes = null,
                error = null
            )
        }
        return "$dirPath/${AppLogger.LOG_FILE_NAME}"
    }

    override fun appendLine(line: String) {
        writeScope.launch {
            writeMutex.withLock {
                val path = resolveLogFilePath() ?: return@withLock
                val content = "$line\n"
                val bytes = content.encodeToByteArray()
                val data = bytes.usePinned { pinned ->
                    NSData.dataWithBytes(pinned.addressOf(0), bytes.size.toULong())
                }
                if (!fileManager.fileExistsAtPath(path)) {
                    data.writeToFile(path, atomically = true)
                    return@withLock
                }
                val handle = NSFileHandle.fileHandleForWritingAtPath(path)
                if (handle != null) {
                    handle.seekToEndOfFile()
                    handle.writeData(data)
                    handle.closeFile()
                }
                trimIfNeeded(path)
            }
        }
    }

    override fun readRecentLines(limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        val path = resolveLogFilePath() ?: return emptyList()
        val tailBytes = readTailBytes(path, 128L * 1024L) ?: return emptyList()
        return tailBytes.decodeToString().lines().filter { it.isNotBlank() }.takeLast(limit)
    }

    override fun clear() {
        writeScope.launch {
            writeMutex.withLock {
                val path = resolveLogFilePath() ?: return@withLock
                if (fileManager.fileExistsAtPath(path)) {
                    fileManager.removeItemAtPath(path, error = null)
                }
            }
        }
    }

    override fun shareLogFile(title: String): Boolean {
        val path = resolveLogFilePath() ?: return false
        if (!fileManager.fileExistsAtPath(path)) return false
        val fileUrl = NSURL.fileURLWithPath(path)
        dispatch_async(dispatch_get_main_queue()) {
            val rootController = UIApplication.sharedApplication.keyWindow?.rootViewController
                ?: return@dispatch_async
            var topController = rootController
            while (topController.presentedViewController != null) {
                topController = topController.presentedViewController ?: break
            }
            val activity = UIActivityViewController(
                activityItems = listOf(fileUrl),
                applicationActivities = null
            )
            topController.presentViewController(activity, animated = true, completion = null)
        }
        return true
    }

    // 超过 3MB 上限时，直接按尾部字节切片并按行对齐保留最新 2MB
    private fun trimIfNeeded(path: String) {
        val attrs = fileManager.attributesOfItemAtPath(path, error = null) ?: return
        val size = (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: return
        if (size <= AppLogger.MAX_LOG_FILE_BYTES) return

        val tail = readTailBytes(path, AppLogger.TRIM_TARGET_BYTES) ?: return
        val newlineIdx = tail.indexOf('\n'.code.toByte())
        val aligned = if (newlineIdx >= 0 && newlineIdx + 1 < tail.size) {
            tail.copyOfRange(newlineIdx + 1, tail.size)
        } else {
            tail
        }
        val trimmedData = aligned.usePinned { pinned ->
            NSData.dataWithBytes(pinned.addressOf(0), aligned.size.toULong())
        }
        trimmedData.writeToFile(path, atomically = true)
    }

    // 仅定位读取日志文件尾部最多 maxBytes 字节
    private fun readTailBytes(path: String, maxBytes: Long): ByteArray? {
        if (!fileManager.fileExistsAtPath(path)) return null
        val attrs = fileManager.attributesOfItemAtPath(path, error = null) ?: return null
        val fileSize = (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: return null
        if (fileSize <= 0L) return null

        val offset = (fileSize - maxBytes).coerceAtLeast(0L).toULong()
        val handle = NSFileHandle.fileHandleForReadingAtPath(path) ?: return null
        return try {
            handle.seekToFileOffset(offset)
            val data = handle.readDataToEndOfFile()
            val len = data.length.toInt()
            val src = data.bytes ?: return null
            if (len <= 0) return null
            ByteArray(len).also { buffer ->
                buffer.usePinned { pinned ->
                    memcpy(pinned.addressOf(0), src, data.length)
                }
            }
        } finally {
            handle.closeFile()
        }
    }
}
