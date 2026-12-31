package top.msfxp.schedule.util

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.core.content.getSystemService
import top.msfxp.schedule.MainActivity
import top.msfxp.schedule.R
import top.msfxp.schedule.data.api.AppRelease
import top.msfxp.schedule.data.api.UpdateCheckService
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

// 外部应用跳转与交互辅助工具
object AppActionHelper {

    private const val UPDATE_CHANNEL_ID = "cqust_apk_update_channel"
    private const val UPDATE_NOTIFICATION_ID = 20002

    // 发起添加 QQ 群流程
    fun joinQQGroup(context: Context, key: String): Boolean {
        val uri = Uri.parse("mqqopensdkapi://bizAgent/qm/qr?url=http%3A%2F%2Fqm.qq.com%2Fcgi-bin%2Fqm%2Fqr%3Ffrom%3Dapp%26p%3Dandroid%26jump_from%3Dwebapi%26k%3D$key")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    // 复制文本至系统剪贴板
    fun copyToClipboard(context: Context, text: String, label: String = "Text") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard?.setPrimaryClip(clip)
    }

    // 打开系统外部浏览器访问链接
    fun openBrowser(context: Context, url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    const val EXTRA_INSTALL_APK_URI = "extra_install_apk_uri"
    private const val DEFAULT_DOWNLOAD_PAGE_URL = "https://cqust.msfxp.top/#/download?platform=android"
    private const val DEFAULT_DOWNLOAD_SUB_DIR = "重科课表"
    private const val PREFS_DOWNLOAD = "app_download_prefs"
    private const val KEY_LAST_APK_DOWNLOAD_ID = "last_apk_download_id"
    private const val KEY_LAST_APK_FILE_NAME = "last_apk_file_name"
    private const val KEY_LAST_APK_EXPECTED_SHA256 = "last_apk_expected_sha256"
    private const val KEY_LAST_APK_FALLBACK_URL = "last_apk_fallback_url"
    private const val KEY_LAST_APK_RELEASE_TAG = "last_apk_release_tag"
    private const val KEY_LAST_APK_HTML_URL = "last_apk_html_url"
    private const val KEY_PENDING_INSTALL_URI = "pending_install_apk_uri"

    private data class ManagedDownloadContext(
        val downloadId: Long,
        val fileName: String,
        val expectedSha256: String,
        val fallbackUrls: List<String>,
        val releaseTag: String,
        val htmlUrl: String
    )

    // 保存当前跟踪的 APK 下载任务与降级校验上下文
    private fun saveManagedDownloadContext(context: Context, ctx: ManagedDownloadContext) {
        context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_APK_DOWNLOAD_ID, ctx.downloadId)
            .putString(KEY_LAST_APK_FILE_NAME, ctx.fileName)
            .putString(KEY_LAST_APK_EXPECTED_SHA256, ctx.expectedSha256)
            .putString(KEY_LAST_APK_FALLBACK_URL, ctx.fallbackUrls.joinToString("\n"))
            .putString(KEY_LAST_APK_RELEASE_TAG, ctx.releaseTag)
            .putString(KEY_LAST_APK_HTML_URL, ctx.htmlUrl)
            .apply()
    }

    // 读取当前跟踪的 APK 下载上下文
    private fun readManagedDownloadContext(context: Context): ManagedDownloadContext {
        val prefs = context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
        val rawFallbacks = prefs.getString(KEY_LAST_APK_FALLBACK_URL, "").orEmpty()
        val fallbackUrls = rawFallbacks.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()
        return ManagedDownloadContext(
            downloadId = prefs.getLong(KEY_LAST_APK_DOWNLOAD_ID, -1L),
            fileName = prefs.getString(KEY_LAST_APK_FILE_NAME, "").orEmpty(),
            expectedSha256 = prefs.getString(KEY_LAST_APK_EXPECTED_SHA256, "").orEmpty(),
            fallbackUrls = fallbackUrls,
            releaseTag = prefs.getString(KEY_LAST_APK_RELEASE_TAG, "").orEmpty(),
            htmlUrl = prefs.getString(KEY_LAST_APK_HTML_URL, "").orEmpty()
        )
    }

    // 检查是否属于本 App 跟踪的 APK 下载任务
    fun isManagedApkDownload(context: Context, downloadId: Long): Boolean {
        val savedId = context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_APK_DOWNLOAD_ID, -1L)
        return savedId != -1L && savedId == downloadId
    }

    // 清除已处理的 APK 下载任务上下文
    fun clearManagedApkDownloadId(context: Context) {
        context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_APK_DOWNLOAD_ID)
            .remove(KEY_LAST_APK_FILE_NAME)
            .remove(KEY_LAST_APK_EXPECTED_SHA256)
            .remove(KEY_LAST_APK_FALLBACK_URL)
            .remove(KEY_LAST_APK_RELEASE_TAG)
            .remove(KEY_LAST_APK_HTML_URL)
            .apply()
    }

    // 查询系统下载管理器中是否仍有进行中的 APK 下载任务
    fun isApkDownloadInProgress(context: Context): Boolean {
        val savedId = context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_APK_DOWNLOAD_ID, -1L)
        if (savedId == -1L) return false

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
        val cursor = runCatching { dm.query(DownloadManager.Query().setFilterById(savedId)) }.getOrNull()
        if (cursor == null) {
            clearManagedApkDownloadId(context)
            return false
        }
        return cursor.use { c ->
            if (!c.moveToFirst()) {
                clearManagedApkDownloadId(context)
                return@use false
            }
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val status = if (statusIdx >= 0) c.getInt(statusIdx) else -1
            val inProgress = status == DownloadManager.STATUS_PENDING ||
                status == DownloadManager.STATUS_RUNNING ||
                status == DownloadManager.STATUS_PAUSED
            if (!inProgress) {
                clearManagedApkDownloadId(context)
            }
            inProgress
        }
    }

    // 在主线程弹出短提示
    private fun showToastOnMain(context: Context, message: String, duration: Int = android.widget.Toast.LENGTH_SHORT) {
        val appContext = context.applicationContext
        val showAction = {
            android.widget.Toast.makeText(appContext, message, duration).show()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showAction()
        } else {
            Handler(Looper.getMainLooper()).post(showAction)
        }
    }

    // 记录等待安装的 APK URI，供授权返回后自动继续安装
    fun savePendingInstallApkUri(context: Context, uriString: String) {
        context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_INSTALL_URI, uriString)
            .apply()
    }

    // 获取并清除待安装的 APK URI
    fun consumePendingInstallApkUri(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_DOWNLOAD, Context.MODE_PRIVATE)
        val uri = prefs.getString(KEY_PENDING_INSTALL_URI, null)
        if (!uri.isNullOrBlank()) {
            prefs.edit().remove(KEY_PENDING_INSTALL_URI).apply()
        }
        return uri
    }

    // 调起应用安装器，未授权时先跳转设置并在返回后继续
    fun installApk(context: Context, apkUri: Uri) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            savePendingInstallApkUri(context, apkUri.toString())
            android.widget.Toast.makeText(
                context,
                context.getString(top.msfxp.schedule.R.string.about_install_permission_tip),
                android.widget.Toast.LENGTH_LONG
            ).show()
            val settingsIntent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(settingsIntent)
            } catch (_: Exception) {
                launchInstallIntent(context, apkUri)
            }
            return
        }

        launchInstallIntent(context, apkUri)
    }

    // 执行安装意图
    fun launchInstallIntent(context: Context, apkUri: Uri) {
        try {
            android.widget.Toast.makeText(
                context,
                context.getString(top.msfxp.schedule.R.string.about_install_started_toast),
                android.widget.Toast.LENGTH_SHORT
            ).show()
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        } catch (_: Exception) {
            android.widget.Toast.makeText(
                context,
                context.getString(top.msfxp.schedule.R.string.about_install_failed_toast),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    // 用户授权返回时检查并恢复待安装任务
    fun resumePendingInstallIfNeeded(context: Context) {
        if (context.packageManager.canRequestPackageInstalls()) {
            val pendingUri = consumePendingInstallApkUri(context)
            if (!pendingUri.isNullOrBlank()) {
                launchInstallIntent(context, Uri.parse(pendingUri))
            }
        }
    }

    // 确保更新通知渠道已创建
    private fun ensureUpdateNotificationChannel(context: Context): NotificationManager? {
        val nm = context.getSystemService<NotificationManager>() ?: return null
        if (nm.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                context.getString(R.string.channel_apk_update),
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }
        return nm
    }

    // 发送安装包就绪通知，经 MainActivity 统一走授权安装链路
    fun showInstallReadyNotification(context: Context, apkUri: Uri) {
        val nm = ensureUpdateNotificationChannel(context) ?: return
        val installIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_INSTALL_APK_URI, apkUri.toString())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_graduation_cap)
            .setContentTitle(context.getString(R.string.about_install_ready_title))
            .setContentText(context.getString(R.string.about_install_ready_content))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()
        nm.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    // 发送下载或校验失败通知，点击跳转官网浏览器下载
    private fun showDownloadFailedNotification(context: Context, htmlUrl: String, isVerifyFailed: Boolean) {
        val nm = ensureUpdateNotificationChannel(context) ?: return
        val targetUrl = htmlUrl.ifBlank { DEFAULT_DOWNLOAD_PAGE_URL }
        val browseIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID + 1,
            browseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val contentText = if (isVerifyFailed) {
            context.getString(R.string.about_apk_verify_failed_content)
        } else {
            context.getString(R.string.about_download_failed_content)
        }
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_graduation_cap)
            .setContentTitle(context.getString(R.string.about_download_failed_title))
            .setContentText(contentText)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()
        nm.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    // 清洗版本标签用于安全文件名
    private fun sanitizeFileNamePart(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        return cleaned.ifBlank { "latest" }
    }

    // 调用系统下载管理器入队文件至 /Download/重科课表/ 并返回任务 ID
    private fun enqueueSystemDownload(
        context: Context,
        url: String,
        fileName: String,
        title: String,
        description: String,
        subDir: String = DEFAULT_DOWNLOAD_SUB_DIR
    ): Long? {
        return try {
            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return null
            val safeName = sanitizeFileNamePart(fileName)
            val subPath = if (subDir.isBlank()) safeName else "$subDir/$safeName"
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setMimeType("application/vnd.android.package-archive")
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, subPath)
                setTitle(title)
                setDescription(description)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            downloadManager.enqueue(request)
        } catch (e: Exception) {
            AppLogger.w("AppUpdate", "Failed to enqueue system download", e)
            null
        }
    }

    // 计算文件 SHA-256 十六进制摘要
    private fun computeFileSha256(file: File): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    // 校验本地安装包包名与签名证书
    private fun isTrustedPackageArchive(context: Context, apkFile: File): Boolean {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archiveInfo: PackageInfo = runCatching {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        }.getOrNull() ?: return false

        if (archiveInfo.packageName != context.packageName) return false

        val installedInfo: PackageInfo = runCatching {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        }.getOrNull() ?: return false

        val archiveSigners = archiveInfo.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        val installedSigners = installedInfo.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        return !archiveSigners.isNullOrEmpty() && archiveSigners == installedSigners
    }

    // 校验 APK 的 SHA-256 完整性与签名证书一致性
    fun verifyApkFile(context: Context, apkFile: File, expectedSha256: String): Boolean {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) return false
        val normalizedExpected = expectedSha256.trim().lowercase()
        if (normalizedExpected.isNotEmpty()) {
            val actualSha256 = computeFileSha256(apkFile)?.lowercase() ?: return false
            if (actualSha256 != normalizedExpected) {
                AppLogger.w("AppUpdate", "APK sha256 mismatch")
                return false
            }
        }
        val trusted = isTrustedPackageArchive(context, apkFile)
        if (!trusted) {
            AppLogger.w("AppUpdate", "APK signature or package verification failed")
        }
        return trusted
    }

    // 检查本地已下载的完整安装包并返回 Content URI，损坏文件自动删除
    fun getExistingApkUri(
        context: Context,
        fileName: String,
        expectedSha256: String = "",
        subDir: String = DEFAULT_DOWNLOAD_SUB_DIR
    ): Uri? {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) ?: return null
        val safeName = sanitizeFileNamePart(fileName)
        val targetFile = if (subDir.isBlank()) {
            File(downloadDir, safeName)
        } else {
            File(File(downloadDir, subDir), safeName)
        }

        if (!targetFile.exists() || !targetFile.isFile) {
            return null
        }

        if (targetFile.length() <= 0L || !verifyApkFile(context, targetFile, expectedSha256)) {
            if (!targetFile.delete()) {
                AppLogger.w("AppUpdate", "Failed to delete invalid cached APK")
            }
            return null
        }

        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
        }.getOrNull()
    }

    // 打开版本发布下载页
    fun openReleasePage(
        context: Context,
        release: AppRelease,
        onNotify: (String) -> Unit
    ): Boolean {
        val url = release.htmlUrl.ifBlank { DEFAULT_DOWNLOAD_PAGE_URL }
        val opened = openBrowser(context, url)
        if (!opened) {
            onNotify(context.getString(R.string.about_browser_open_failed))
        }
        return opened
    }

    // 解析下载完成的本地 APK 文件
    private fun resolveDownloadedFile(cursor: Cursor, fallbackFileName: String): File? {
        val localUriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
        if (localUriIdx >= 0) {
            val localUriStr = cursor.getString(localUriIdx)
            if (!localUriStr.isNullOrBlank()) {
                val path = runCatching { Uri.parse(localUriStr).path }.getOrNull().orEmpty()
                if (path.isNotBlank()) {
                    val file = File(path)
                    if (file.exists() && file.isFile) return file
                }
            }
        }
        if (fallbackFileName.isNotBlank()) {
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloadDir != null) {
                val file = File(File(downloadDir, DEFAULT_DOWNLOAD_SUB_DIR), sanitizeFileNamePart(fallbackFileName))
                if (file.exists() && file.isFile) return file
            }
        }
        return null
    }

    // 依次尝试剩余真实候选源重下，全部失败后再通知打开 Release 网页
    private fun retryWithFallbackOrNotify(context: Context, managed: ManagedDownloadContext, isVerifyFailed: Boolean) {
        val title = context.getString(R.string.about_download_notification_title, managed.releaseTag)
        val desc = context.getString(R.string.about_download_notification_desc)
        val remaining = managed.fallbackUrls.toMutableList()
        while (remaining.isNotEmpty()) {
            val nextUrl = remaining.removeAt(0)
            val nextDownloadId = enqueueSystemDownload(
                context = context,
                url = nextUrl,
                fileName = managed.fileName,
                title = title,
                description = desc
            )
            if (nextDownloadId != null) {
                saveManagedDownloadContext(
                    context = context,
                    ctx = managed.copy(downloadId = nextDownloadId, fallbackUrls = remaining)
                )
                showToastOnMain(context, context.getString(R.string.about_download_fallback_toast))
                return
            }
        }
        clearManagedApkDownloadId(context)
        val failText = if (isVerifyFailed) {
            context.getString(R.string.about_apk_verify_failed_content)
        } else {
            context.getString(R.string.about_download_failed_content)
        }
        showToastOnMain(context, failText, android.widget.Toast.LENGTH_LONG)
        showDownloadFailedNotification(context, managed.htmlUrl, isVerifyFailed)
    }

    // 在 IO 线程处理系统下载完成回调，完成双源降级、校验与授权安装通知
    fun handleDownloadCompleted(context: Context, downloadId: Long) {
        if (!isManagedApkDownload(context, downloadId)) return

        val managed = readManagedDownloadContext(context)
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val cursor = runCatching { dm.query(DownloadManager.Query().setFilterById(downloadId)) }.getOrNull() ?: return

        cursor.use { c ->
            if (!c.moveToFirst()) return
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val status = if (statusIdx >= 0) c.getInt(statusIdx) else -1

            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val file = resolveDownloadedFile(c, managed.fileName)
                    if (file == null || !verifyApkFile(context, file, managed.expectedSha256)) {
                        if (file != null && !file.delete()) {
                            AppLogger.w("AppUpdate", "Failed to delete invalid downloaded APK")
                        }
                        retryWithFallbackOrNotify(context, managed, isVerifyFailed = true)
                        return
                    }
                    val apkUri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }.getOrNull() ?: run {
                        retryWithFallbackOrNotify(context, managed, isVerifyFailed = true)
                        return
                    }
                    clearManagedApkDownloadId(context)
                    showInstallReadyNotification(context, apkUri)
                    Handler(Looper.getMainLooper()).post {
                        installApk(context.applicationContext, apkUri)
                    }
                }
                DownloadManager.STATUS_FAILED -> {
                    retryWithFallbackOrNotify(context, managed, isVerifyFailed = false)
                }
            }
        }
    }

    // 处理 Release 安装包下载、防重入或本地已校验安装包直接安装
    fun processReleaseDownload(
        context: Context,
        release: AppRelease,
        onNotify: (String) -> Unit
    ): Boolean {
        if (isApkDownloadInProgress(context)) {
            onNotify(context.getString(R.string.about_download_in_progress_toast))
            return true
        }

        val matchedAsset = UpdateCheckService.resolveApkAsset(
            release = release,
            preferredAbis = Build.SUPPORTED_ABIS.toList()
        )
        if (matchedAsset == null) {
            return openReleasePage(context, release, onNotify)
        }

        val candidateUrls = UpdateCheckService.resolveDownloadUrls(matchedAsset)
        if (candidateUrls.isEmpty()) {
            return openReleasePage(context, release, onNotify)
        }
        val fileName = sanitizeFileNamePart(matchedAsset.name)

        val existingUri = getExistingApkUri(context, fileName, expectedSha256 = matchedAsset.resolvedSha256)
        if (existingUri != null) {
            onNotify(context.getString(R.string.about_apk_already_downloaded_toast))
            installApk(context, existingUri)
            return true
        }

        val title = context.getString(R.string.about_download_notification_title, release.tagName)
        val desc = context.getString(R.string.about_download_notification_desc)
        val htmlUrl = release.htmlUrl.ifBlank { DEFAULT_DOWNLOAD_PAGE_URL }
        for (i in candidateUrls.indices) {
            val url = candidateUrls[i]
            val downloadId = enqueueSystemDownload(
                context = context,
                url = url,
                fileName = fileName,
                title = title,
                description = desc
            )
            if (downloadId != null) {
                saveManagedDownloadContext(
                    context = context,
                    ctx = ManagedDownloadContext(
                        downloadId = downloadId,
                        fileName = fileName,
                        expectedSha256 = matchedAsset.resolvedSha256,
                        fallbackUrls = candidateUrls.drop(i + 1),
                        releaseTag = release.tagName,
                        htmlUrl = htmlUrl
                    )
                )
                onNotify(context.getString(R.string.about_download_started_toast))
                return true
            }
        }

        return openReleasePage(context, release, onNotify)
    }
}
