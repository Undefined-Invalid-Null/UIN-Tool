package com.UIN.Tool.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.UIN.Tool.log.Logger
import com.UIN.Tool.utils.UIConfig
import java.util.concurrent.TimeUnit

/**
 * G-28：小部件后台周期刷新。
 * 原状 updatePeriodMillis=0 + 仅应用内广播，应用死后小部件永不更新；
 * 现由 WorkManager 周期任务兜底（≥15min 系统下限，Doze 下延后但会执行），
 * 开关存 UIConfig.widget.autoRefresh（默认开），应用启动与开关变更时幂等应用。
 */
object WidgetRefreshScheduler {
    private const val TAG = "WidgetRefreshScheduler"
    private const val WORK_NAME = "uin.widget.autoRefresh"
    private const val BOOT_WORK_NAME = "uin.widget.bootRefresh"

    /** WorkManager 周期任务的系统下限 */
    const val INTERVAL_MINUTES = 15L

    /** 幂等应用当前开关：开 → enqueueUniquePeriodicWork(KEEP)，关 → cancelUniqueWork。 */
    fun apply(context: Context) {
        try {
            val wm = WorkManager.getInstance(context)
            if (UIConfig.isWidgetAutoRefreshEnabled()) {
                val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(
                    INTERVAL_MINUTES, TimeUnit.MINUTES
                ).build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
                Logger.d(TAG, "widget auto-refresh scheduled (${INTERVAL_MINUTES}min, KEEP)")
            } else {
                wm.cancelUniqueWork(WORK_NAME)
                Logger.d(TAG, "widget auto-refresh cancelled")
            }
        } catch (e: Exception) {
            Logger.e(TAG, "apply failed: ${e.message}", e)
        }
    }

    /**
     * L-7：开机 / 应用升级后的延迟刷新交给 WorkManager。
     *
     * 原来用 `Handler.postDelayed(5s)`，广播返回后进程随时可能被回收，
     * 5 秒后那次刷新就丢了（也没有 WakeLock 保证设备不睡）。
     * OneTimeWorkRequest 由 WorkManager 持有唤醒锁并负责重试，延迟也由系统调度。
     */
    fun enqueueBootRefresh(context: Context, delaySeconds: Long = 5L) {
        try {
            val request = OneTimeWorkRequestBuilder<WidgetBootRefreshWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                BOOT_WORK_NAME, ExistingWorkPolicy.REPLACE, request
            )
            Logger.d(TAG, "widget boot refresh enqueued (${delaySeconds}s)")
        } catch (e: Exception) {
            Logger.e(TAG, "enqueueBootRefresh failed: ${e.message}", e)
        }
    }
}

/** L-7：开机/升级后的刷新：主 Widget 与 1x1 一起刷，交给 WorkManager 保证执行。 */
class WidgetBootRefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        WidgetProvider.forceRefreshAllWidgets(applicationContext)
        Widget1x1Provider.refresh1x1Widgets(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Logger.e("WidgetBootRefreshWorker", "boot widget refresh failed: ${e.message}", e)
        Result.retry()
    }
}

/** 周期任务：与应用内同一渲染路径 forceRefreshAllWidgets。 */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        WidgetProvider.forceRefreshAllWidgets(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Logger.e("WidgetRefreshWorker", "periodic widget refresh failed: ${e.message}", e)
        Result.retry()
    }
}
