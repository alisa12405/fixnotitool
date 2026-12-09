package com.hangn05.fixximitool.data.adb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.hangn05.fixximitool.FixXimiApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PairingCodeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PairingNotificationHelper.ACTION_SUBMIT_PAIRING_CODE) return
        val results = RemoteInput.getResultsFromIntent(intent) ?: return
        val code = results.getCharSequence(PairingNotificationHelper.KEY_PAIRING_CODE)
            ?.toString()
            ?.trim()
            ?: return

        if (code.length != 6 || !code.all { it.isDigit() }) {
            PairingNotificationHelper.showPairingResultNotification(
                context,
                success = false,
                message = "Mã ghép đôi phải gồm đúng 6 chữ số."
            )
            return
        }

        // Immediately show progress notification and hand off to appScope without blocking BroadcastReceiver (prevents ANR)
        PairingNotificationHelper.showPairingInProgressNotification(context)

        val app = context.applicationContext as FixXimiApp
        app.appScope.launch(Dispatchers.IO) {
            val discovered = app.container.adbMdnsDiscovery.pairingService.value
            if (discovered == null) {
                PairingNotificationHelper.showPairingResultNotification(
                    app,
                    success = false,
                    message = "Chưa tìm thấy cổng ghép đôi mDNS. Hãy mở lại hộp thoại mã 6 số hoặc nhập tay trong app."
                )
            } else {
                val ok = app.container.fixEngineCoordinator.pairAndConnect(
                    host = discovered.host,
                    pairingPort = discovered.port,
                    pairingCode = code
                )
                PairingNotificationHelper.showPairingResultNotification(
                    app,
                    success = ok,
                    message = if (ok) {
                        "Đã kết nối Local ADB & sẵn sàng Fix thông báo."
                    } else {
                        "Không ghép đôi được với ${discovered.host}:${discovered.port}. Hãy thử lại trong app."
                    }
                )
            }
        }
    }
}
