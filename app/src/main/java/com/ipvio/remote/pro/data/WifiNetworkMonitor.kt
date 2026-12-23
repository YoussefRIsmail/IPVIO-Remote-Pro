// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Caches the active Wi-Fi [Network] using [ConnectivityManager.registerNetworkCallback]
 * so HTTP requests never call deprecated `allNetworks` synchronously on every button tap.
 */
object WifiNetworkMonitor {

    @Volatile
    var activeWifiNetwork: Network? = null
        private set

    private val _isWifiConnected = MutableStateFlow(false)
    val isWifiConnected: StateFlow<Boolean> = _isWifiConnected.asStateFlow()

    private val registered = AtomicBoolean(false)

    fun start(context: Context) {
        if (!registered.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return

        // Seed initial state once from activeNetwork if it is Wi-Fi
        runCatching {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            if (active != null && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                activeWifiNetwork = active
                _isWifiConnected.value = true
            }
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        runCatching {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    activeWifiNetwork = network
                    _isWifiConnected.value = true
                }

                override fun onLost(network: Network) {
                    if (activeWifiNetwork == network) {
                        activeWifiNetwork = null
                        _isWifiConnected.value = false
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        activeWifiNetwork = network
                        _isWifiConnected.value = true
                    }
                }
            })
        }
    }

    fun currentOrFallback(context: Context?): Network? {
        if (context != null) start(context)
        return activeWifiNetwork
    }
}
