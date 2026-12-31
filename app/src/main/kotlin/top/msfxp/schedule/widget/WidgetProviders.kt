package top.msfxp.schedule.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.msfxp.schedule.service.DndSchedulerWorker
import top.msfxp.schedule.util.AppLogger

// 课程表 2x2 桌面微件提供者
class ScheduleWidgetProvider : BaseScheduleWidgetProvider()

// 今日课程 4x2 桌面微件提供者
class TodayWideWidgetProvider : BaseScheduleWidgetProvider()

// 今明课程 4x2 桌面微件提供者
class TodayTomorrowWidgetProvider : BaseScheduleWidgetProvider()

// 桌面微件公共异步刷新基类
abstract class BaseScheduleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllAppWidgets(context)
                DndSchedulerWorker.triggerImmediately(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("WidgetProvider", "onUpdate failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
