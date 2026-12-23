package com.ipvio.remote.pro.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

object LanScanner {
    val PORTS: List<Int> = (8765..8775).toList()

    data class ParsedRemoteLink(
        val host: String,
        val port: Int,
        val code: String
    )

    /** Normalizes Arabic-Indic & Eastern Arabic digits (٠-٩ / ۰-۹) to ASCII 0-9. */
    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                in '\u0660'..'\u0669' -> append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                '٫', '،' -> append('.')
                else -> append(ch)
            }
        }
    }

    /** Parses QR URLs (`http://192.168.1.8:8765/r?code=4821`), `ip:port`, or bare `ip`. */
    fun parseRemoteUrl(raw: String): ParsedRemoteLink? {
        val cleaned = normalizeDigits(raw).trim()
        if (cleaned.isEmpty()) return null
        val withScheme = if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) cleaned else "http://$cleaned"

        return runCatching {
            val uri = Uri.parse(withScheme)
            val host = uri.host?.trim().orEmpty()
            if (host.isEmpty()) return null
            val port = if (uri.port in 1..65535) uri.port else 8765
            val code = uri.getQueryParameter("code")
                ?.let { normalizeDigits(it) }
                ?.filter { it.isDigit() }
                ?.take(4)
                .orEmpty()
            ParsedRemoteLink(host = host, port = port, code = code)
        }.getOrNull()
    }

    /** Returns cached active Wi-Fi Network from WifiNetworkMonitor so LAN traffic never routes over 4G/5G. */
    fun findWifiNetwork(context: Context?): Network? = WifiNetworkMonitor.currentOrFallback(context)

    fun detectLocalSubnets(context: Context?): List<String> {
        val result = LinkedHashSet<String>()

        fun addIp(ip: String?) {
            if (ip.isNullOrBlank() || ip == "0.0.0.0" || ip.startsWith("127.") || ip.startsWith("169.254.")) return
            val parts = ip.split('.')
            if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
                result.add("${parts[0]}.${parts[1]}.${parts[2]}")
            }
        }

        if (context != null) {
            runCatching {
                val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val net = findWifiNetwork(context)
                val props = net?.let { cm?.getLinkProperties(it) }
                props?.linkAddresses?.forEach { la ->
                    val addr = la.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        addIp(addr.hostAddress)
                    }
                }
            }
            runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val ipInt = wm?.connectionInfo?.ipAddress ?: 0
                if (ipInt != 0) {
                    val ip = "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
                    addIp(ip)
                }
            }
        }

        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun")) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        addIp(addr.hostAddress)
                    }
                }
            }
        }

        val sorted = result.sortedBy { sub ->
            when {
                sub.startsWith("192.168.") -> 0
                sub.startsWith("10.") -> 1
                sub.startsWith("172.") -> 2
                else -> 3
            }
        }
        return if (sorted.isNotEmpty()) sorted.take(2) else listOf("192.168.1", "192.168.0")
    }

    private fun buildProbeClient(sf: SocketFactory?): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(2200, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
        if (sf != null) builder.socketFactory(sf)
        return builder.build()
    }

    private fun checkTcpPort(host: String, port: Int, timeoutMs: Int, sf: SocketFactory?): String? {
        return try {
            val sock = sf?.createSocket() ?: Socket()
            sock.use { s ->
                s.connect(InetSocketAddress(host, port), timeoutMs)
                null
            }
        } catch (e: Exception) {
            e.message?.take(44) ?: e.javaClass.simpleName
        }
    }

    suspend fun probeIpvioHost(
        host: String,
        port: Int,
        client: OkHttpClient,
        sf: SocketFactory?,
        timeoutMs: Int = 900,
        viaMdns: Boolean = false
    ): DiscoveredDevice? = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        if (checkTcpPort(host, port, timeoutMs, sf) != null) return@withContext null

        val rVerified = runCatching {
            val req = Request.Builder()
                .url("http://$host:$port/r")
                .header("Accept", "text/html")
                .build()
            client.newCall(req).execute().use { resp ->
                val csp = resp.header("Content-Security-Policy").orEmpty()
                val nosniff = resp.header("X-Content-Type-Options").orEmpty()
                if (resp.isSuccessful || resp.code in listOf(401, 403)) {
                    val body = resp.body?.string().orEmpty()
                    body.contains("IPVIO", ignoreCase = true) ||
                        body.contains("/api/", ignoreCase = true) ||
                        body.contains("code", ignoreCase = true) ||
                        csp.isNotBlank() ||
                        nosniff.contains("nosniff", ignoreCase = true)
                } else false
            }
        }.getOrDefault(false)

        if (rVerified) {
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            return@withContext DiscoveredDevice(host = host, port = port, latencyMs = latency, viaMdns = viaMdns)
        }

        val rootVerified = runCatching {
            val req = Request.Builder()
                .url("http://$host:$port/")
                .header("Accept", "text/html")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    body.contains("IPVIO", ignoreCase = true) || body.contains("M3U", ignoreCase = true)
                } else false
            }
        }.getOrDefault(false)

        if (rootVerified) {
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            DiscoveredDevice(host = host, port = port, latencyMs = latency, viaMdns = viaMdns)
        } else null
    }

    suspend fun scanLan(
        context: Context?,
        priorityHosts: List<String> = emptyList(),
        onStatus: (ScanStatus) -> Unit = {},
        onFound: (DiscoveredDevice) -> Unit = {}
    ): List<DiscoveredDevice> = coroutineScope {
        val wifiNet = findWifiNetwork(context)
        val sf = wifiNet?.socketFactory
        val client = buildProbeClient(sf)
        val subnets = detectLocalSubnets(context)
        val wifiBound = wifiNet != null

        val found = ArrayList<DiscoveredDevice>()
        var openPorts = 0
        var lastDiag = ""

        fun recordFound(dev: DiscoveredDevice) {
            synchronized(found) {
                if (found.none { it.id == dev.id }) {
                    found.add(dev)
                    onFound(dev)
                }
            }
        }

        // Layer 1: Passive mDNS / NSD discovery in parallel with serialized resolution queue
        val nsdManager: NsdManager? = if (context != null) {
            runCatching {
                context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            }.getOrNull()
        } else null
        var discoveryListener: NsdManager.DiscoveryListener? = null
        val nsdQueue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val nsdResolverJob = if (nsdManager != null) {
            launch(Dispatchers.IO) {
                for (service in nsdQueue) {
                    val resolved = withTimeoutOrNull(1500L) {
                        suspendCancellableCoroutine<NsdServiceInfo?> { cont ->
                            runCatching {
                                @Suppress("DEPRECATION")
                                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                                    override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
                                        if (cont.isActive) cont.resume(null)
                                    }
                                    override fun onServiceResolved(info: NsdServiceInfo?) {
                                        if (cont.isActive) cont.resume(info)
                                    }
                                })
                            }.onFailure {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                    val hostAddr = resolved?.host?.hostAddress ?: continue
                    val port = resolved.port
                    if (port in PORTS || resolved.serviceName.contains("ipvio", ignoreCase = true)) {
                        recordFound(
                            DiscoveredDevice(
                                host = hostAddr,
                                port = if (port > 0) port else 8765,
                                latencyMs = 5L,
                                viaMdns = true,
                                name = resolved.serviceName.ifBlank { "IPVIO Stream TV" }
                            )
                        )
                    }
                }
            }
        } else null
        if (nsdManager != null) {
            runCatching {
                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String?) {}
                    override fun onServiceFound(service: NsdServiceInfo?) {
                        if (service != null) nsdQueue.trySend(service)
                    }
                    override fun onServiceLost(service: NsdServiceInfo?) {}
                    override fun onDiscoveryStopped(serviceType: String?) {}
                    override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                    override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                }
                nsdManager.discoverServices("_http._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
                discoveryListener = listener
            }
        }

        try {
            // Layer 2: Priority / Saved hosts probed cleanly first without router SYN congestion
            val prio = priorityHosts.map { normalizeDigits(it).trim() }.filter { it.isNotBlank() }.distinct()
            for (h in prio) {
                for (p in listOf(8765, 8766, 8767)) {
                    val err = withContext(Dispatchers.IO) { checkTcpPort(h, p, 1200, sf) }
                    if (err == null) {
                        synchronized(found) { openPorts++ }
                        val dev = probeIpvioHost(h, p, client, sf, timeoutMs = 1200)
                        if (dev != null) recordFound(dev)
                    } else if (p == 8765) {
                        lastDiag = "$h:8765 ($err)"
                    }
                }
            }

            // Build full /24 target list
            val targets = LinkedHashSet<String>().apply {
                subnets.forEach { sub ->
                    for (i in 1..254) add("$sub.$i")
                }
            }.filterNot { it in prio }

            val total = (targets.size + prio.size).coerceAtLeast(1)
            var checked = prio.size
            onStatus(ScanStatus(checked.toFloat() / total, subnets, checked, total, openPorts, wifiBound, lastDiag))

            // Layer 3: Router-friendly concurrency (18) sweep on default port 8765
            val semaphore = Semaphore(18)
            targets.map { host ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val isOpen = checkTcpPort(host, 8765, 650, sf) == null
                        val dev = if (isOpen) {
                            synchronized(found) { openPorts++ }
                            probeIpvioHost(host, 8765, client, sf, timeoutMs = 900)
                        } else null
                        if (dev != null) recordFound(dev)
                        synchronized(found) {
                            checked++
                            onStatus(
                                ScanStatus(
                                    progress = (checked.toFloat() / total) * 0.88f,
                                    subnets = subnets,
                                    checkedHosts = checked,
                                    totalHosts = total,
                                    openPortsFound = openPorts,
                                    wifiBound = wifiBound,
                                    lastDiag = lastDiag
                                )
                            )
                        }
                    }
                }
            }.awaitAll()

            // Layer 4: Fallback port range 8766..8775 if TV bound to an alternate port
            if (found.isEmpty()) {
                val extraPorts = PORTS.drop(1)
                val sweepHosts = prio + targets
                val totalExtra = (sweepHosts.size * extraPorts.size).coerceAtLeast(1)
                var doneExtra = 0
                sweepHosts.flatMap { host ->
                    extraPorts.map { port ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val isOpen = checkTcpPort(host, port, 450, sf) == null
                                val dev = if (isOpen) {
                                    synchronized(found) { openPorts++ }
                                    probeIpvioHost(host, port, client, sf, timeoutMs = 800)
                                } else null
                                if (dev != null) recordFound(dev)
                                synchronized(found) {
                                    doneExtra++
                                    onStatus(
                                        ScanStatus(
                                            progress = 0.88f + (doneExtra.toFloat() / totalExtra) * 0.12f,
                                            subnets = subnets,
                                            checkedHosts = total,
                                            totalHosts = total,
                                            openPortsFound = openPorts,
                                            wifiBound = wifiBound,
                                            lastDiag = lastDiag
                                        )
                                    )
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            onStatus(ScanStatus(1f, subnets, total, total, openPorts, wifiBound, lastDiag))
            synchronized(found) { found.sortedBy { it.latencyMs } }
        } finally {
            nsdQueue.close()
            nsdResolverJob?.cancel()
            runCatching {
                if (nsdManager != null && discoveryListener != null) {
                    nsdManager.stopServiceDiscovery(discoveryListener)
                }
            }
        }
    }
}
