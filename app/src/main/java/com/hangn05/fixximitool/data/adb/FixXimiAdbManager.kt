package com.hangn05.fixximitool.data.adb

import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import org.conscrypt.Conscrypt
import java.security.PrivateKey
import java.security.Security
import java.security.cert.Certificate
import java.util.concurrent.TimeUnit

/**
 * Concrete AbsAdbConnectionManager backed by AdbKeyStore and Conscrypt TLS provider.
 */
class FixXimiAdbManager(
    private val keyStore: AdbKeyStore
) : AbsAdbConnectionManager() {

    init {
        ensureConscryptInstalled()
        setApi(Build.VERSION.SDK_INT)
        setTimeout(8, TimeUnit.SECONDS)
        setThrowOnUnauthorised(true)
    }

    override fun getPrivateKey(): PrivateKey = keyStore.getOrCreateKeyPair().first

    override fun getCertificate(): Certificate = keyStore.getOrCreateKeyPair().second

    override fun getDeviceName(): String = "FixXimiTool"

    companion object {
        @Volatile
        private var conscryptInstalled = false

        fun ensureConscryptInstalled() {
            if (conscryptInstalled) return
            synchronized(this) {
                if (!conscryptInstalled) {
                    runCatching {
                        if (Security.getProvider(Conscrypt.newProvider().name) == null) {
                            Security.insertProviderAt(Conscrypt.newProvider(), 1)
                        }
                    }
                    conscryptInstalled = true
                }
            }
        }
    }
}
