package com.hangn05.fixximitool.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hangn05.fixximitool.FixXimiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBootOrReplace = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        val isRevive = action == ACTION_RESTART_BRIDGE

        if (!isBootOrReplace && !isRevive) return

        val pendingResult = goAsync()
        val app = context.applicationContext as FixXimiApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val config = app.container.prefsStore.getGuardConfig()
                if (isRevive) {
                    if (config.foregroundBridgeEnabled && !GuardForegroundService.isRunning.value) {
                        runCatching { GuardForegroundService.start(context) }
                    }
                    return@launch
                }

                if (config.foregroundBridgeEnabled) {
                    runCatching {
                        GuardForegroundService.start(context, triggerSource = "BOOT_COMPLETED")
                    }
                } else {
                    app.container.fixEngineCoordinator.recoverDrift("BOOT_COMPLETED")
                }
                if (config.autoWatchdogEnabled) {
                    WatchdogWorker.schedule(context, config.checkIntervalMinutes)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_RESTART_BRIDGE = "com.hangn05.fixximitool.ACTION_RESTART_BRIDGE"
    }
}
