package top.msfxp.schedule.service

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CancellationException
import top.msfxp.schedule.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.msfxp.schedule.widget.updateAllAppWidgets

// 监听开机、应用更新及精确闹钟授权变更以重建课表提醒与微件
class BootRescheduleReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootRescheduleReceiver"
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DndSchedulerWorker.triggerImmediately(ctx)
                updateAllAppWidgets(ctx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e(TAG, "Reschedule on $action failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
