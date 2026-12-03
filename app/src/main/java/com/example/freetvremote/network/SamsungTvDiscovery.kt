package com.example.freetvremote.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.wifi.WifiManager
import android.util.Log
import com.example.freetvremote.model.DiscoveredTv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.io.IOException
import java.util.concurrent.TimeUnit

class SamsungTvDiscovery(private val context: Context) {

    private val httpProbeClient: OkHttpClient = SamsungSslHelper.createProbeClient()
    private val httpsProbeClient: OkHttpClient = SamsungSslHelper.createLocalTvClient(
        connectTimeoutSeconds = 2,
        readTimeoutSeconds = 2,
        allowUnpinnedCertificate = true
    )

    suspend fun discoverTvs(includeSubnetScan: Boolean = true): List<DiscoveredTv> =
        withContext(Dispatchers.IO) {
            val candidateIps = LinkedHashSet<String>()

            // 1. SSDP multicast discovery
            candidateIps.addAll(discoverViaSsdp())

            // 2. Bounded local subnet scan fallback when routers filter SSDP multicast
            if (includeSubnetScan) {
                val subnetHosts = getLocalIpv4SubnetHosts()
                if (subnetHosts != null) {
                    val reachable = scanSubnetForSamsungPort(subnetHosts)
                    candidateIps.addAll(reachable)
                }
            }

            // 3. Probe each candidate IP via Samsung's /api/v2/ endpoint
            coroutineScope {
                candidateIps.map { ip ->
                    async { probeTv(ip) }
                }.awaitAll()
            }.filterNotNull()
                .distinctBy { it.id.ifBlank { it.ip } }
                .sortedBy { it.name.lowercase() }
        }

    suspend fun probeTv(ip: String): DiscoveredTv? = withContext(Dispatchers.IO) {
        val trimmedIp = ip.trim()
        if (trimmedIp.isBlank()) return@withContext null

        // Try HTTP port 8001 first (standard info endpoint on 2016-2025+ Samsung TVs)
        probeEndpoint(httpProbeClient, "http://$trimmedIp:8001/api/v2/", trimmedIp)
            ?: probeEndpoint(httpsProbeClient, "https://$trimmedIp:8002/api/v2/", trimmedIp)
    }

    private fun probeEndpoint(
        client: OkHttpClient,
        url: String,
        ip: String
    ): DiscoveredTv? {
        return try {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.d(TAG, "Probe $url returned HTTP ${response.code}")
                    return null
                }
                val body = response.body.string()
                parseTvInfoJson(body, ip).also {
                    if (it != null) {
                        Log.d(TAG, "Probed Samsung TV at $url -> ${it.name} (${it.modelName})")
                    }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Probe $url failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    private fun discoverViaSsdp(): Set<String> {
        val foundIps = LinkedHashSet<String>()
        val wifiManager =
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = try {
            wifiManager?.createMulticastLock("FreeTvRemoteSsdpLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not acquire SSDP multicast lock", e)
            null
        }

        val searchTargets = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:schemas-upnp-org:device:MediaRenderer:1",
            "ssdp:all"
        )

        try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 700
                socket.broadcast = true
                val multicastAddress = InetAddress.getByName("239.255.255.250")

                for (st in searchTargets) {
                    val query = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: 239.255.255.250:1900\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 2\r\n")
                        append("ST: $st\r\n")
                        append("\r\n")
                    }.toByteArray(Charsets.UTF_8)

                    val packet = DatagramPacket(query, query.size, multicastAddress, 1900)
                    try {
                        socket.send(packet)
                    } catch (e: IOException) {
                        Log.d(TAG, "Could not send SSDP search packet", e)
                    }
                }

                val buffer = ByteArray(4096)
                val deadline = System.currentTimeMillis() + TimeUnit.MILLISECONDS.toMillis(2200)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val responsePacket = DatagramPacket(buffer, buffer.size)
                        socket.receive(responsePacket)
                        val responseText = String(
                            responsePacket.data,
                            0,
                            responsePacket.length,
                            Charsets.UTF_8
                        )
                        val senderIp = responsePacket.address?.hostAddress
                        if (!senderIp.isNullOrBlank()) {
                            // Prioritize packets that mention Samsung or remote control,
                            // or whose LOCATION points to port 8001/7676/9197
                            val isLikelySamsung = responseText.contains("samsung", ignoreCase = true) ||
                                responseText.contains("8001") ||
                                responseText.contains("7676") ||
                                responseText.contains("9197") ||
                                responseText.contains("RemoteControlReceiver", ignoreCase = true) ||
                                responseText.contains("MediaRenderer", ignoreCase = true)
                            if (isLikelySamsung) {
                                foundIps.add(senderIp)
                            }
                        }

                        val locationIp = extractIpFromLocation(responseText)
                        if (locationIp != null) {
                            foundIps.add(locationIp)
                        }
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "SSDP discovery failed; subnet scan or manual IP remains available", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "SSDP discovery permission denied; subnet scan or manual IP remains available", e)
        } finally {
            try {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            } catch (e: RuntimeException) {
                Log.d(TAG, "Could not release SSDP multicast lock", e)
            }
        }
        return foundIps
    }

    private suspend fun scanSubnetForSamsungPort(hosts: List<String>): List<String> = coroutineScope {
        val semaphore = Semaphore(32)
        hosts.map { ip ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    if (isPortOpen(ip, 8001, 280) || isPortOpen(ip, 8002, 280)) ip else null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun getLocalIpv4SubnetHosts(): List<String>? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val localNetwork = cm.activeNetwork ?: return null
        val capabilities = cm.getNetworkCapabilities(localNetwork) ?: return null
        if (!capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) &&
            !capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
        ) return null
        val linkProperties: LinkProperties = cm.getLinkProperties(localNetwork) ?: return null
        val localLink = linkProperties.linkAddresses.firstOrNull { link ->
            val address = link.address as? Inet4Address
            address != null && !address.isLoopbackAddress && address.isSiteLocalAddress
        } ?: return null
        val prefixLength = localLink.prefixLength
        if (prefixLength !in 1..30) return null

        val localAddress = localLink.address.address.fold(0L) { result, byte ->
            (result shl 8) or (byte.toLong() and 0xFF)
        }
        val mask = (0xFFFF_FFFFL shl (32 - prefixLength)) and 0xFFFF_FFFFL
        val networkAddress = localAddress and mask
        val broadcastAddress = networkAddress or (mask xor 0xFFFF_FFFFL)
        val hostCount = broadcastAddress - networkAddress - 1
        if (hostCount !in 1..MAX_SUBNET_SCAN_HOSTS) return null

        return (1L..hostCount)
            .map { networkAddress + it }
            .filterNot { it == localAddress }
            .map { address ->
                listOf(24, 16, 8, 0).joinToString(".") { shift ->
                    ((address shr shift) and 0xFF).toString()
                }
            }
    }

    companion object {
        private const val TAG = "SamsungTvDiscovery"
        private const val MAX_SUBNET_SCAN_HOSTS = 512L

        internal fun parseTvInfoJson(jsonStr: String, fallbackIp: String): DiscoveredTv? {
            return try {
                val root = JSONObject(jsonStr)
                val device = root.optJSONObject("device")

                val type = device?.optString("type").orEmpty().ifBlank { root.optString("type") }
                val isSamsung = type.contains("Samsung", ignoreCase = true) ||
                    root.has("isSupport") ||
                    device?.optString("OS").equals("Tizen", ignoreCase = true)

                if (!isSamsung && device == null) return null

                val rawName = device?.optString("name").orEmpty()
                    .ifBlank { root.optString("name") }
                    .ifBlank { "Samsung TV ($fallbackIp)" }
                val cleanName = unescapeHtmlEntities(rawName)
                    .removePrefix("[TV] ")
                    .removePrefix("[TV]")
                    .trim()
                    .ifBlank { rawName }

                val id = device?.optString("id").orEmpty()
                    .ifBlank { device?.optString("udn").orEmpty() }
                    .ifBlank { root.optString("id") }
                    .ifBlank { "samsung-$fallbackIp" }

                val modelName = device?.optString("modelName").orEmpty()
                val mac = device?.optString("wifiMac").orEmpty()
                    .ifBlank { device?.optString("ethMac").orEmpty() }
                    .ifBlank { device?.optString("mac").orEmpty() }
                val powerState = device?.optString("PowerState").orEmpty()
                val tokenAuthStr = device?.optString("TokenAuthSupport", "true").orEmpty()
                val useSsl = !tokenAuthStr.equals("false", ignoreCase = true)
                val resolvedIp = device?.optString("ip").orEmpty().ifBlank { fallbackIp }

                DiscoveredTv(
                    id = id,
                    name = cleanName,
                    ip = resolvedIp,
                    modelName = modelName,
                    macAddress = mac,
                    useSsl = useSsl,
                    powerState = powerState
                )
            } catch (_: Exception) {
                null
            }
        }

        internal fun unescapeHtmlEntities(text: String): String {
            return text
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
        }

        internal fun extractIpFromLocation(ssdpResponse: String): String? {
            val locationLine = ssdpResponse.lineSequence()
                .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                ?: return null
            val url = locationLine.substringAfter(":").trim()
            val match = Regex("https?://([0-9]{1,3}(?:\\.[0-9]{1,3}){3})").find(url)
            return match?.groupValues?.getOrNull(1)
        }
    }
}
