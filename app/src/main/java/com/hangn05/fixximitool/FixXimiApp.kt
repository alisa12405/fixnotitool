package com.hangn05.fixximitool

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.hangn05.fixximitool.di.AppContainer
import com.hangn05.fixximitool.worker.GuardForegroundService
import com.hangn05.fixximitool.worker.WatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FixXimiApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()

        appScope.launch {
            val config = container.prefsStore.getGuardConfig()
            if (config.autoWatchdogEnabled) {
                WatchdogWorker.schedule(this@FixXimiApp, config.checkIntervalMinutes)
            }
            if (config.foregroundBridgeEnabled &&
                container.debugBackend.hasWriteSecureSettings() &&
                !GuardForegroundService.isRunning.value
            ) {
                runCatching { GuardForegroundService.start(this@FixXimiApp) }
            }
        }
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        val bridgeChannel = NotificationChannel(
            CHANNEL_BRIDGE,
            "Cầu nối bảo vệ thông báo 24/7",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Giữ dịch vụ theo dõi MILLET_NO_RESTRICT_APP và GMS luôn hoạt động."
            setShowBadge(false)
        }
        val pairingChannel = NotificationChannel(
            CHANNEL_PAIRING,
            "Ghép đôi Wireless ADB",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Cho phép nhập mã ghép đôi 6 số trực tiếp trên màn hình Cài đặt."
        }
        val testNotiChannel = NotificationChannel(
            CHANNEL_TEST_NOTI,
            "Kiểm thử thông báo",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Dùng để kiểm tra nhanh thông báo nổi và âm thanh ngay trong app."
        }
        nm.createNotificationChannel(bridgeChannel)
        nm.createNotificationChannel(pairingChannel)
        nm.createNotificationChannel(testNotiChannel)
    }

    companion object {
        const val CHANNEL_BRIDGE = "bridge_channel"
        const val CHANNEL_PAIRING = "pairing_channel"
        const val CHANNEL_TEST_NOTI = "test_noti_channel"
    }
}
