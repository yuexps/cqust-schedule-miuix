package top.msfxp.schedule

import android.app.Application
import android.util.Log
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import top.msfxp.schedule.di.appModule
import top.msfxp.schedule.platform.AndroidLogFileStore
import top.msfxp.schedule.platform.AndroidPlatformExternalHandler
import top.msfxp.schedule.platform.PlatformConfig
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.service.DndSchedulerWorker
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.LogLevel

// 应用程序入口，负责依赖注入与后台任务初始化
class ScheduleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PlatformConfig.appVersionName = BuildConfig.VERSION_NAME
        PlatformExternalActions.delegate = AndroidPlatformExternalHandler(this)
        AppLogger.platformPrinter = { level, tag, message, throwable ->
            when (level) {
                LogLevel.DEBUG -> Log.d(tag, message)
                LogLevel.INFO -> Log.i(tag, message)
                LogLevel.WARN -> Log.w(tag, message, throwable)
                LogLevel.ERROR -> Log.e(tag, message, throwable)
            }
        }
        AppLogger.attachFileStore(AndroidLogFileStore(this))

        // 记录未捕获崩溃到持久化诊断日志后交回系统默认处理器
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLogger.e("UncaughtException", "Fatal crash on thread ${thread.name}", throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }

        startKoin {
            if (BuildConfig.DEBUG) {
                androidLogger()
            }
            androidContext(this@ScheduleApplication)
            modules(appModule)
        }

        // 注册免打扰与闹钟每日周期调度
        DndSchedulerWorker.enqueuePeriodicWork(this)
    }
}
