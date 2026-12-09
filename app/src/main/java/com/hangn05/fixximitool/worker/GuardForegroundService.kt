package com.hangn05.fixximitool.worker

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hangn05.fixximitool.FixXimiApp
import com.hangn05.fixximitool.MainActivity
import com.hangn05.fixximitool.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Always-on lightweight bridge service keeping MilletContentObserver and Wi-Fi recovery alive 24/7.
 * Survives swiping from Recents via stopWithTask="false" + onTaskRemoved self-resurrection.
 */
class GuardForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var milletObserver: MilletContentObserver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        startForegroundCompat()

        val app = applicationContext as FixXimiApp
        val coordinator = app.container.fixEngineCoordinator
        val prefs = app.container.prefsStore

        milletObserver = MilletContentObserver(
            context = this,
            scope = serviceScope,
            onMilletChanged = {
                coordinator.recoverDrift("CONTENT_OBSERVER")
            }
        ).also { it.register() }

        registerWifiRecoveryCallback {
            serviceScope.launch {
                if (prefs.isPendingWifiRecovery()) {
                    coordinator.recoverDrift("WIFI_RECOVERY")
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val trigger = intent?.getStringExtra(EXTRA_TRIGGER_SOURCE)
        if (!trigger.isNullOrBlank()) {
            val app = applicationContext as FixXimiApp
            serviceScope.launch {
                app.container.fixEngineCoordinator.recoverDrift(trigger)
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep running even when user swipes the app from Recents without locking it
        val restartIntent = Intent(applicationContext, BootReceiver::class.java).apply {
            action = BootReceiver.ACTION_RESTART_BRIDGE
        }
        val restartPi = PendingIntent.getBroadcast(
            applicationContext,
            9001,
            restartIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 1_500L,
                restartPi
            )
        }
        runCatching {
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "fixximi_task_removed_revive",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<WatchdogWorker>().build()
            )
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        _isRunning.value = false
        milletObserver?.unregister()
        unregisterWifiRecoveryCallback()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, FixXimiApp.CHANNEL_BRIDGE)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("FixXimi Tool đang giữ cầu nối thông báo")
            .setContentText("Đang bảo vệ Google Play Services & ứng dụng chạy nền 24/7")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun registerWifiRecoveryCallback(onWifiAvailable: () -> Unit) {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onWifiAvailable()
            }
        }
        networkCallback = callback
        runCatching { cm.registerNetworkCallback(request, callback) }
    }

    private fun unregisterWifiRecoveryCallback() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.hangn05.fixximitool.ACTION_START_BRIDGE"
        const val ACTION_STOP = "com.hangn05.fixximitool.ACTION_STOP_BRIDGE"
        const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context, triggerSource: String? = null) {
            val intent = Intent(context, GuardForegroundService::class.java).apply {
                action = ACTION_START
                if (triggerSource != null) {
                    putExtra(EXTRA_TRIGGER_SOURCE, triggerSource)
                }
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GuardForegroundService::class.java))
        }
    }
}
