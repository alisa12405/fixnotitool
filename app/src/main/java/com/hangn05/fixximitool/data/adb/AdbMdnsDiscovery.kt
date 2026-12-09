package com.hangn05.fixximitool.data.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.hangn05.fixximitool.domain.model.DiscoveredAdbService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Discovers Android Wireless Debugging mDNS services (_adb-tls-pairing._tcp and _adb-tls-connect._tcp).
 */
class AdbMdnsDiscovery(context: Context) {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _pairingService = MutableStateFlow<DiscoveredAdbService?>(null)
    val pairingService: StateFlow<DiscoveredAdbService?> = _pairingService.asStateFlow()

    private val _connectService = MutableStateFlow<DiscoveredAdbService?>(null)
    val connectService: StateFlow<DiscoveredAdbService?> = _connectService.asStateFlow()

    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null

    @Synchronized
    fun startPairingDiscovery() {
        stopPairingDiscovery()
        _pairingService.value = null
        val listener = createDiscoveryListener(
            isPairing = true,
            onResolved = { _pairingService.value = it },
            onLost = { _pairingService.value = null }
        )
        pairingListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_PAIRING, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    @Synchronized
    fun stopPairingDiscovery() {
        pairingListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        pairingListener = null
    }

    @Synchronized
    fun startConnectDiscovery() {
        stopConnectDiscovery()
        _connectService.value = null
        val listener = createDiscoveryListener(
            isPairing = false,
            onResolved = { _connectService.value = it },
            onLost = { _connectService.value = null }
        )
        connectListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    @Synchronized
    fun stopConnectDiscovery() {
        connectListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        connectListener = null
    }

    fun stopAll() {
        stopPairingDiscovery()
        stopConnectDiscovery()
    }

    @Suppress("DEPRECATION")
    private fun createDiscoveryListener(
        isPairing: Boolean,
        onResolved: (DiscoveredAdbService) -> Unit,
        onLost: () -> Unit
    ) = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) = Unit
        override fun onDiscoveryStopped(serviceType: String) = Unit
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            nsdManager.resolveService(
                serviceInfo,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val host = resolved.host?.hostAddress ?: "127.0.0.1"
                        val port = resolved.port
                        if (port > 0) {
                            onResolved(
                                DiscoveredAdbService(
                                    serviceName = resolved.serviceName,
                                    host = host,
                                    port = port,
                                    isPairingService = isPairing
                                )
                            )
                        }
                    }
                }
            )
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            onLost()
        }
    }

    companion object {
        const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."
        const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    }
}
