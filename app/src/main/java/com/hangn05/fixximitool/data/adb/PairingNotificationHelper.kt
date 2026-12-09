package com.hangn05.fixximitool.data.adb

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.hangn05.fixximitool.FixXimiApp
import com.hangn05.fixximitool.R

object PairingNotificationHelper {

    const val NOTIFICATION_ID_PAIRING = 2001
    const val KEY_PAIRING_CODE = "key_pairing_code"
    const val ACTION_SUBMIT_PAIRING_CODE = "com.hangn05.fixximitool.ACTION_SUBMIT_PAIRING_CODE"

    fun showPairingInputNotification(
        context: Context,
        discoveredPort: Int?
    ) {
        val remoteInput = RemoteInput.Builder(KEY_PAIRING_CODE)
            .setLabel("Nhập mã ghép đôi 6 số")
            .build()

        val replyIntent = Intent(context, PairingCodeReceiver::class.java).apply {
            action = ACTION_SUBMIT_PAIRING_CODE
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID_PAIRING,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val action = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            "Nhập mã ghép đôi",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()

        val contentText = if (discoveredPort != null) {
            "Đã phát hiện dịch vụ ghép đôi (port $discoveredPort). Nhấn 'Nhập mã ghép đôi' và điền 6 chữ số."
        } else {
            "Vào Cài đặt > Tùy chọn nhà phát triển > Gỡ lỗi không dây > Ghép đôi bằng mã, rồi nhập mã vào đây."
        }

        val notification = NotificationCompat.Builder(context, FixXimiApp.CHANNEL_PAIRING)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("Ghép đôi Wireless ADB tích hợp")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .addAction(action)
            .setOngoing(false)
            .setAutoCancel(false)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_PAIRING, notification)
    }

    fun showPairingInProgressNotification(context: Context) {
        val notification = NotificationCompat.Builder(context, FixXimiApp.CHANNEL_PAIRING)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("Đang ghép đôi Wireless ADB...")
            .setContentText("Đang xác thực mã PIN với thiết bị, vui lòng chờ giây lát.")
            .setProgress(0, 0, true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_PAIRING, notification)
    }

    fun showPairingResultNotification(
        context: Context,
        success: Boolean,
        message: String
    ) {
        val notification = NotificationCompat.Builder(context, FixXimiApp.CHANNEL_PAIRING)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(if (success) "Ghép đôi thành công" else "Ghép đôi thất bại")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_PAIRING, notification)
    }

    fun dismiss(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID_PAIRING)
    }
}
