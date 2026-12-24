package top.msfxp.schedule.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import top.msfxp.schedule.util.AppLogger
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.msfxp.schedule.R
import top.msfxp.schedule.data.model.AutoControlMode
import top.msfxp.schedule.widget.updateAllAppWidgets
import java.util.concurrent.atomic.AtomicInteger

// 课程自动化音频模式切换短期前台服务（用于 Android 14+ / 17 后台音频强化提权）
class AudioModeControlService : Service() {

    companion object {
        private const val TAG = "AudioModeControlService"
        private const val CHANNEL_ID = "cqust_audio_control_service_channel"
        private const val NOTIFICATION_ID = 20001

        const val EXTRA_IS_ENABLED = "extra_is_enabled"
        const val EXTRA_MODE_TYPE = "extra_mode_type"

        // 切换系统音频或勿扰模式
        suspend fun applyMode(context: Context, isEnabled: Boolean, mode: AutoControlMode) {
            val intent = Intent(context, AudioModeControlService::class.java).apply {
                putExtra(EXTRA_IS_ENABLED, isEnabled)
                putExtra(EXTRA_MODE_TYPE, mode.value)
            }
            val started = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (e: Exception) {
                AppLogger.e(TAG, "Start AudioModeControlService failed, fallback to direct toggle", e)
                false
            }
            if (!started) {
                withContext(Dispatchers.IO) {
                    CourseAlarmReceiver.toggleMode(context, isEnabled, mode)
                    updateAllAppWidgets(context)
                }
            }
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val activeTasks = AtomicInteger(0)
    private val latestStartId = AtomicInteger(0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId.set(startId)
        ensureNotificationChannel()

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_graduation_cap)
            .setContentTitle(getString(R.string.notification_audio_control_running))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
        } else {
            0
        }

        val isEnabled = intent?.getBooleanExtra(EXTRA_IS_ENABLED, false) ?: false
        val modeStr = intent?.getStringExtra(EXTRA_MODE_TYPE)
        val mode = AutoControlMode.fromString(modeStr)

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
        } catch (e: Exception) {
            AppLogger.w(TAG, "startForeground failed, executing fallback and stopping service: ${e.message}")
            activeTasks.incrementAndGet()
            serviceScope.launch {
                try {
                    CourseAlarmReceiver.toggleMode(this@AudioModeControlService, isEnabled, mode)
                    updateAllAppWidgets(this@AudioModeControlService)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (ex: Exception) {
                    AppLogger.e(TAG, "Fallback toggleMode failed", ex)
                } finally {
                    if (activeTasks.decrementAndGet() <= 0) {
                        stopSelf(latestStartId.get())
                    }
                }
            }
            return START_NOT_STICKY
        }

        activeTasks.incrementAndGet()
        serviceScope.launch {
            try {
                CourseAlarmReceiver.toggleMode(this@AudioModeControlService, isEnabled, mode)
                updateAllAppWidgets(this@AudioModeControlService)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                AppLogger.e(TAG, "Execute toggleMode in foreground service failed", e)
            } finally {
                if (activeTasks.decrementAndGet() <= 0) {
                    try {
                        ServiceCompat.stopForeground(this@AudioModeControlService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    } catch (e: Exception) {
                        AppLogger.w(TAG, "stopForeground in finally failed: ${e.message}")
                    }
                    stopSelf(latestStartId.get())
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            AppLogger.w(TAG, "stopForeground on timeout failed: ${e.message}")
        }
        stopSelf(startId)
    }

    // 确保服务通知渠道已初始化
    private fun ensureNotificationChannel() {
        val nm = getSystemService<NotificationManager>() ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_audio_control_service),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }
}
