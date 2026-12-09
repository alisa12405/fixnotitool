package com.hangn05.fixximitool.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hangn05.fixximitool.FixXimiApp
import java.util.concurrent.TimeUnit

class WatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as FixXimiApp
        val config = app.container.prefsStore.getGuardConfig()
        if (!config.autoWatchdogEnabled) return Result.success()

        if (config.foregroundBridgeEnabled && !GuardForegroundService.isRunning.value) {
            runCatching { GuardForegroundService.start(applicationContext) }
        }

        app.container.fixEngineCoordinator.recoverDrift("WORK_MANAGER")
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "fixximi_periodic_watchdog"

        fun schedule(context: Context, intervalMinutes: Int) {
            val safeInterval = intervalMinutes.coerceAtLeast(15).toLong()
            val request = PeriodicWorkRequestBuilder<WatchdogWorker>(safeInterval, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
