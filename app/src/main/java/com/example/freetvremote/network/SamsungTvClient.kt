package com.example.freetvremote.network

import android.util.Base64
import android.util.Log
import com.example.freetvremote.model.ConnectionState
import com.example.freetvremote.model.SamsungAppCatalog
import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.TvApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

class SamsungTvClient(
    private val onTokenReceived: (tvId: String, token: String) -> Unit,
    private val onTokenInvalidated: (tvId: String) -> Unit,
    private val onCertificateReceived: (tvId: String, fingerprint: String) -> Unit
) {
    private val wsClientBase = OkHttpClient.Builder()
        .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
        .pingInterval(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val restClient: OkHttpClient = SamsungSslHelper.createProbeClient()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _installedApps = MutableStateFlow<List<TvApp>>(emptyList())
    val installedApps: StateFlow<List<TvApp>> = _installedApps.asStateFlow()

    private val appFallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSocket: WebSocket? = null
    private var activeTv: SamsungTv? = null
    private var appFallbackJob: Job? = null
    @Volatile
    private var connectionGeneration = 0L

    fun connect(tv: SamsungTv) {
        val switchingTv = activeTv?.id != tv.id
        disconnect(resetState = false)
        if (switchingTv) {
            _installedApps.value = emptyList()
        }
        val generation = ++connectionGeneration
        activeTv = tv
        _connectionState.value = ConnectionState.Connecting(tv)

        val encodedAppName = encodeAppName("FreeTV Remote")
        val scheme = if (tv.useSsl) "wss" else "ws"
        val port = if (tv.useSsl) 8002 else 8001
        val tokenParam = if (tv.useSsl && !tv.token.isNullOrBlank()) {
            "&token=${URLEncoder.encode(tv.token, "UTF-8")}"
        } else {
            ""
        }
        val url = "$scheme://${tv.ip}:$port/api/v2/channels/samsung.remote.control?name=$encodedAppName$tokenParam"
        Log.d(TAG, "Connecting to TV ${tv.name} at $scheme://${tv.ip}:$port (hasToken=${!tv.token.isNullOrBlank()})")

        val request = try {
            Request.Builder().url(url).build()
        } catch (_: IllegalArgumentException) {
            _connectionState.value = ConnectionState.Error("Invalid TV IP address.", tv)
            return
        }
        val wsClient = SamsungSslHelper.createLocalTvClient(
            connectTimeoutSeconds = 6,
            readTimeoutSeconds = 0,
            baseClient = wsClientBase,
            expectedCertificateSha256 = tv.certificateSha256,
            onFirstCertificate = { fingerprint ->
                onCertificateReceived(tv.id, fingerprint)
            }
        )
        activeSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (generation != connectionGeneration) return
                Log.d(TAG, "WebSocket opened for ${tv.ip}")
                if (tv.useSsl && tv.token.isNullOrBlank()) {
                    _connectionState.value = ConnectionState.PairingRequired(tv)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (generation != connectionGeneration) return
                handleIncomingMessage(tv, text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (generation != connectionGeneration) return
                activeSocket = null
                val failureMessage = redactToken(t.message ?: "Connection failed")
                Log.w(TAG, "WS failure for ${tv.ip}: ${t.javaClass.simpleName}: $failureMessage")
                val certificateChanged = generateSequence(t) { it.cause }
                    .any { it.message?.contains("certificate fingerprint changed", ignoreCase = true) == true }
                val reason = when {
                    certificateChanged ->
                        "TV security certificate changed. Remove and add the TV again to trust it."
                    t.message?.contains("EPERM", ignoreCase = true) == true ->
                        "Local network access denied by Android. Grant Local Network permission."
                    t.message?.contains("EHOSTUNREACH", ignoreCase = true) == true ||
                        t.message?.contains("Failed to connect", ignoreCase = true) == true ||
                        t.message?.contains("timeout", ignoreCase = true) == true ->
                        "TV is unreachable or powered off (${tv.ip})."
                    else -> failureMessage
                }
                _connectionState.value = ConnectionState.Error(reason, tv)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (generation != connectionGeneration) return
                Log.d(TAG, "WS closed for ${tv.ip}: code=$code reason=$reason")
                activeSocket = null
                if (_connectionState.value is ConnectionState.Connected ||
                    _connectionState.value is ConnectionState.PairingRequired
                ) {
                    _connectionState.value = ConnectionState.Disconnected
                }
            }
        })
    }

    fun disconnect(resetState: Boolean = true) {
        connectionGeneration++
        appFallbackJob?.cancel()
        appFallbackJob = null
        activeSocket?.close(1000, "User disconnected")
        activeSocket = null
        activeTv = null
        if (resetState) {
            _installedApps.value = emptyList()
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    fun sendKey(key: SamsungKey, cmd: String = "Click"): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("Cmd", cmd)
                put("DataOfCmd", key.code)
                put("Option", "false")
                put("TypeOfRemote", "SendRemoteKey")
            })
        }
        return sendJson(payload)
    }

    fun sendText(text: String): Boolean {
        val base64Text = Base64.encodeToString(
            text.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("Cmd", base64Text)
                put("TypeOfRemote", "SendInputString")
                put("DataOfCmd", "base64")
            })
        }
        return sendJson(payload)
    }

    fun sendInputEnd(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("TypeOfRemote", "SendInputEnd")
            })
        }
        return sendJson(payload)
    }

    fun sendMouseMove(dx: Int, dy: Int): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("Cmd", "Move")
                put("Position", JSONObject().apply {
                    put("x", dx)
                    put("y", dy)
                    put("Time", System.currentTimeMillis().toString())
                })
                put("TypeOfRemote", "ProcessMouseDevice")
            })
        }
        return sendJson(payload)
    }

    fun sendMouseClick(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("Cmd", "LeftClick")
                put("TypeOfRemote", "ProcessMouseDevice")
            })
        }
        return sendJson(payload)
    }

    fun requestInstalledApps(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.channel.emit")
            put("params", JSONObject().apply {
                put("event", "ed.installedApp.get")
                put("to", "host")
            })
        }
        val sent = sendJson(payload)
        if (sent) {
            activeTv?.let { schedulePopularAppsFallback(it, connectionGeneration) }
        }
        return sent
    }

    fun launchApp(appId: String, appType: Int = 2): Boolean {
        val actionType = if (appType == 4) "NATIVE_LAUNCH" else "DEEP_LINK"
        val payload = JSONObject().apply {
            put("method", "ms.channel.emit")
            put("params", JSONObject().apply {
                put("event", "ed.apps.launch")
                put("to", "host")
                put("data", JSONObject().apply {
                    put("appId", appId)
                    put("action_type", actionType)
                })
            })
        }
        return sendJson(payload)
    }

    /**
     * Fallback HTTP REST app launch supported on many Samsung Tizen TVs.
     */
    suspend fun launchAppViaRest(ip: String, appId: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("http://$ip:8001/api/v2/applications/$appId")
                    .post("".toRequestBody("application/json".toMediaType()))
                    .build()
                restClient.newCall(request).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }

    private fun handleIncomingMessage(tv: SamsungTv, text: String) {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        val event = json.optString("event")

        when (event) {
            "ms.channel.connect" -> {
                val data = json.optJSONObject("data")
                val newToken = data?.optString("token").orEmpty()
                val updatedTv = if (newToken.isNotBlank()) {
                    onTokenReceived(tv.id, newToken)
                    tv.copy(token = newToken)
                } else {
                    tv
                }
                activeTv = updatedTv
                _connectionState.value = ConnectionState.Connected(updatedTv)
                requestInstalledApps()
            }

            "ms.channel.unauthorized" -> {
                onTokenInvalidated(tv.id)
                _connectionState.value = ConnectionState.Error(
                    "TV rejected pairing. Tap Reconnect and select Allow on your TV.",
                    tv.copy(token = null)
                )
            }

            "ms.channel.timeOut" -> {
                _connectionState.value = ConnectionState.Error(
                    "Pairing prompt timed out on TV. Tap Reconnect and select Allow.",
                    tv
                )
            }

            "ed.installedApp.get" -> {
                val dataObj = json.optJSONObject("data")
                val appArray = dataObj?.optJSONArray("data") ?: return
                val apps = buildList {
                    for (i in 0 until appArray.length()) {
                        val item = appArray.optJSONObject(i) ?: continue
                        val appId = item.optString("appId")
                        val name = item.optString("name")
                        if (appId.isNotBlank() && name.isNotBlank()) {
                            add(
                                TvApp(
                                    appId = appId,
                                    name = name,
                                    appType = item.optInt("app_type", 2),
                                    isRunning = item.optInt("is_running", 0) == 1
                                )
                            )
                        }
                    }
                }.distinctBy { it.appId }.sortedBy { it.name.lowercase() }
                _installedApps.value = apps
                if (apps.isNotEmpty()) {
                    appFallbackJob?.cancel()
                    appFallbackJob = null
                }
            }
        }
    }

    private fun schedulePopularAppsFallback(tv: SamsungTv, generation: Long) {
        appFallbackJob?.cancel()
        appFallbackJob = appFallbackScope.launch {
            delay(APP_LIST_RESPONSE_TIMEOUT_MS)
            if (generation != connectionGeneration || _installedApps.value.isNotEmpty()) return@launch

            val apps = SamsungAppCatalog.popularShortcuts.map { candidate ->
                async { fetchKnownApp(tv.ip, candidate) }
            }.awaitAll().filterNotNull().sortedBy { it.name.lowercase() }

            if (generation == connectionGeneration && _installedApps.value.isEmpty()) {
                _installedApps.value = apps
            }
        }
    }

    private fun fetchKnownApp(ip: String, candidate: TvApp): TvApp? {
        return try {
            val appId = URLEncoder.encode(candidate.appId, "UTF-8")
            val request = Request.Builder()
                .url("http://$ip:8001/api/v2/applications/$appId")
                .get()
                .build()
            restClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body.string()
                parseKnownAppResponse(candidate, body)
            }
        } catch (e: IOException) {
            Log.d(TAG, "Could not check whether ${candidate.name} is installed", e)
            null
        }
    }

    private fun sendJson(json: JSONObject): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(json.toString())
    }

    private fun encodeAppName(name: String): String {
        val b64 = Base64.encodeToString(name.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return URLEncoder.encode(b64, "UTF-8")
    }

    private fun redactToken(message: String): String {
        val tokenPattern = Regex("(?i)([?&]token=)[^&\\s]+")
        return tokenPattern.replace(message) { match ->
            "${match.groupValues[1]}[redacted]"
        }
    }

    companion object {
        private const val TAG = "SamsungTvClient"
        private const val APP_LIST_RESPONSE_TIMEOUT_MS = 3000L
    }
}

internal fun parseKnownAppResponse(candidate: TvApp, responseBody: String): TvApp? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    val name = json.optString("name").ifBlank { candidate.name }
    val appType = json.optInt("app_type", candidate.appType)
    val isRunning = json.optBoolean("running", json.optInt("is_running", 0) == 1)
    return candidate.copy(name = name, appType = appType, isRunning = isRunning)
}
