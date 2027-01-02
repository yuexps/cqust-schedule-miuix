package top.msfxp.schedule

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import top.msfxp.schedule.platform.PlatformSubScreens
import top.msfxp.schedule.ui.settings.subscreens.CalendarSyncScreen
import top.msfxp.schedule.ui.settings.subscreens.ClassAutomationScreen
import top.msfxp.schedule.ui.settings.subscreens.PermissionManagementScreen
import top.msfxp.schedule.ui.settings.subscreens.PreClassReminderScreen
import top.msfxp.schedule.util.AppActionHelper

// 应用主入口 Activity
class MainActivity : ComponentActivity() {
    private var pendingShortcutAction by mutableStateOf<AppShortcutAction?>(null)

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
        handleShortcutIntent(intent)
        enableEdgeToEdge()
        setContent {
            App(
                platformSubScreens = platformSubScreens,
                shortcutAction = pendingShortcutAction,
                onShortcutConsumed = { pendingShortcutAction = null }
            )
        }
        handleInstallIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
        handleInstallIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppActionHelper.resumePendingInstallIfNeeded(this)
    }

    // 解析桌面长按快捷方式意图并立即清除 action 防止配置变更重放
    private fun handleShortcutIntent(intent: Intent?) {
        val action = when (intent?.action) {
            ACTION_SHORTCUT_REFRESH -> AppShortcutAction.REFRESH_SCHEDULE
            ACTION_SHORTCUT_WIDGETS -> AppShortcutAction.OPEN_WIDGETS
            ACTION_SHORTCUT_GRADES -> AppShortcutAction.OPEN_GRADES
            else -> null
        } ?: return
        intent?.action = null
        pendingShortcutAction = action
    }

    // 处理从下载完成通知进入的安装意图，统一走授权引导
    private fun handleInstallIntent(intent: Intent?) {
        val uriString = intent?.getStringExtra(AppActionHelper.EXTRA_INSTALL_APK_URI) ?: return
        intent.removeExtra(AppActionHelper.EXTRA_INSTALL_APK_URI)
        if (uriString.isNotBlank()) {
            AppActionHelper.installApk(this, Uri.parse(uriString))
        }
    }

    companion object {
        const val ACTION_SHORTCUT_REFRESH = "top.msfxp.schedule.action.SHORTCUT_REFRESH"
        const val ACTION_SHORTCUT_WIDGETS = "top.msfxp.schedule.action.SHORTCUT_WIDGETS"
        const val ACTION_SHORTCUT_GRADES = "top.msfxp.schedule.action.SHORTCUT_GRADES"
    }
}
