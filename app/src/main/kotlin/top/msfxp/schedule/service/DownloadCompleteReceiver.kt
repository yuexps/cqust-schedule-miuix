package top.msfxp.schedule.service

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.msfxp.schedule.util.AppActionHelper

// 应用安装包下载完成广播接收器：使用 goAsync 切到 IO 线程完成校验
class DownloadCompleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId == -1L || !AppActionHelper.isManagedApkDownload(context, downloadId)) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppActionHelper.handleDownloadCompleted(appContext, downloadId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
