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
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.create
import platform.Foundation.dataWithBytes
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.seekToEndOfFile
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeData
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import top.msfxp.schedule.util.AppLogFileStore
import top.msfxp.schedule.util.AppLogger

// iOS 诊断日志文件存储与系统分享实现（上限 3MB，超过后按行保留最新 2MB）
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
        if (!fileManager.fileExistsAtPath(path)) return emptyList()
        val text = NSString.stringWithContentsOfFile(
            path = path,
            encoding = NSUTF8StringEncoding,
            error = null
        ) ?: return emptyList()
        return text.lines().filter { it.isNotBlank() }.takeLast(limit)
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

    // 超过 3MB 上限时，按行对齐截断保留最新 2MB
    private fun trimIfNeeded(path: String) {
        val attrs = fileManager.attributesOfItemAtPath(path, error = null) ?: return
        val size = (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: return
        if (size <= AppLogger.MAX_LOG_FILE_BYTES) return

        val data = NSData.dataWithContentsOfFile(path) ?: return
        val text = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString() ?: return
        val bytes = text.encodeToByteArray()
        val target = AppLogger.TRIM_TARGET_BYTES.toInt()
        if (bytes.size <= target) return
        val tail = bytes.copyOfRange(bytes.size - target, bytes.size)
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
}
