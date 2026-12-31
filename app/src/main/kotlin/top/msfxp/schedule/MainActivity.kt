package top.msfxp.schedule

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import top.msfxp.schedule.platform.PlatformSubScreens
import top.msfxp.schedule.ui.settings.subscreens.CalendarSyncScreen
import top.msfxp.schedule.ui.settings.subscreens.ClassAutomationScreen
import top.msfxp.schedule.ui.settings.subscreens.PermissionManagementScreen
import top.msfxp.schedule.ui.settings.subscreens.PreClassReminderScreen
import top.msfxp.schedule.util.AppActionHelper

// 应用主入口 Activity
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val platformSubScreens = PlatformSubScreens(
            preClassReminder = { onBack -> PreClassReminderScreen(onBack = onBack) },
            calendarSync = { onBack -> CalendarSyncScreen(onBack = onBack) },
            classAutomation = { onBack, _ ->
                ClassAutomationScreen(onBack = onBack)
            },
            permissionManagement = { onBack -> PermissionManagementScreen(onBack = onBack) }
        )
        enableEdgeToEdge()
        setContent {
            App(platformSubScreens)
        }
        handleInstallIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleInstallIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppActionHelper.resumePendingInstallIfNeeded(this)
    }

    // 处理从下载完成通知进入的安装意图，统一走授权引导
    private fun handleInstallIntent(intent: Intent?) {
        val uriString = intent?.getStringExtra(AppActionHelper.EXTRA_INSTALL_APK_URI) ?: return
        intent.removeExtra(AppActionHelper.EXTRA_INSTALL_APK_URI)
        if (uriString.isNotBlank()) {
            AppActionHelper.installApk(this, Uri.parse(uriString))
        }
    }
}
