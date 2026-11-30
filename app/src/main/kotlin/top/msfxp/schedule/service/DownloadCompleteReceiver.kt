package top.msfxp.schedule.service

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import top.msfxp.schedule.util.AppActionHelper
import java.io.File

// 应用安装包下载完成广播接收器
class DownloadCompleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId == -1L || !AppActionHelper.isManagedApkDownload(context, downloadId)) {
            return
        }

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val query = DownloadManager.Query().setFilterById(downloadId)
        val cursor = downloadManager.query(query) ?: return

        cursor.use { c ->
            if (!c.moveToFirst()) return
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (statusIdx < 0 || c.getInt(statusIdx) != DownloadManager.STATUS_SUCCESSFUL) return

            AppActionHelper.clearManagedApkDownloadId(context)
            val apkUri = resolveApkUri(context, downloadManager, downloadId, c) ?: return
            AppActionHelper.showInstallReadyNotification(context, apkUri)
            AppActionHelper.installApk(context, apkUri)
        }
    }

    // 解析安装包安全 Content URI
    private fun resolveApkUri(
        context: Context,
        downloadManager: DownloadManager,
        downloadId: Long,
        cursor: android.database.Cursor
    ): Uri? {
        val dmUri = runCatching { downloadManager.getUriForDownloadedFile(downloadId) }.getOrNull()
        if (dmUri != null) return dmUri

        val localUriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
        if (localUriIdx >= 0) {
            val localUriStr = cursor.getString(localUriIdx)
            if (!localUriStr.isNullOrBlank()) {
                val path = runCatching { Uri.parse(localUriStr).path }.getOrNull().orEmpty()
                if (path.isNotBlank()) {
                    val file = File(path)
                    if (file.exists()) {
                        return runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        }.getOrNull()
                    }
                }
            }
        }
        return null
    }
}
