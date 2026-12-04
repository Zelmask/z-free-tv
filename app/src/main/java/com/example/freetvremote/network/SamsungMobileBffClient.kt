package com.example.freetvremote.network

import android.util.Base64
import android.util.Log
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.TvApp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

internal class SamsungMobileBffClient {
    private val requestId = AtomicLong()
    private val connectionAttempt = AtomicLong()
    private val pendingLaunches = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private var socket: WebSocket? = null

    @Volatile
    private var ready = false

    fun connect(
        tv: SamsungTv,
        generation: Long,
        wsClient: OkHttpClient,
        isCurrentGeneration: (Long) -> Boolean,
        onAppsReceived: (List<TvApp>) -> Unit
    ): Boolean {
        if (!isCurrentGeneration(generation) || socket != null) return false
        val attempt = connectionAttempt.incrementAndGet()

        val tokenParam = if (tv.useSsl && !tv.token.isNullOrBlank()) {
            "&token=${URLEncoder.encode(tv.token, "UTF-8")}"
        } else {
            ""
        }
        val scheme = if (tv.useSsl) "wss" else "ws"
        val port = if (tv.useSsl) 8002 else 8001
        val url = "$scheme://${tv.ip}:$port/api/v2/channels/$MOBILE_BFF_CHANNEL" +
            "?name=${encodeAppName("FreeTV Remote")}$tokenParam"
        val request = try {
            Request.Builder().url(url).build()
        } catch (_: IllegalArgumentException) {
            Log.w(TAG, "Invalid TV address for MobileBFF channel")
            return false
        }

        Log.d(TAG, "Opening MobileBFF app-tile channel for ${tv.ip}")
        val webSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!isActive(attempt, generation, isCurrentGeneration)) return
                Log.d(TAG, "MobileBFF WebSocket opened for ${tv.ip}")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!isActive(attempt, generation, isCurrentGeneration)) return
                val event = runCatching { JSONObject(text).optString("event") }.getOrNull()
                Log.d(TAG, "MobileBFF frame received from ${tv.ip}: ${event ?: "invalid"}")
                handleMessage(tv, text, onAppsReceived)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!isActive(attempt, generation, isCurrentGeneration)) return
                if (socket === webSocket) socket = null
                connectionAttempt.incrementAndGet()
                ready = false
                completePendingLaunches(false)
                Log.d(TAG, "MobileBFF channel unavailable for ${tv.ip}: ${t.javaClass.simpleName}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isActive(attempt, generation, isCurrentGeneration)) return
                if (socket === webSocket) socket = null
                connectionAttempt.incrementAndGet()
                ready = false
                completePendingLaunches(false)
                Log.d(TAG, "MobileBFF channel closed for ${tv.ip}: code=$code")
            }
        })
        socket = webSocket
        return true
    }

    fun requestApps(): Boolean = sendRequest("get.apptiles")

    suspend fun launchAppTile(tileId: String): Boolean {
        val activeSocket = socket ?: return false
        if (!ready) return false

        val sequenceId = requestId.incrementAndGet().toString()
        val result = CompletableDeferred<Boolean>()
        pendingLaunches[sequenceId] = result
        val payload = createMobileBffRequest(
            request = "launch.app",
            sequenceId = sequenceId,
            params = JSONObject().put("requestId", tileId)
        )
        if (!activeSocket.send(payload.toString())) {
            pendingLaunches.remove(sequenceId)
            return false
        }

        return try {
            withTimeoutOrNull(MOBILE_BFF_REQUEST_TIMEOUT_MS) { result.await() } ?: false
        } finally {
            pendingLaunches.remove(sequenceId)
        }
    }

    fun close() {
        connectionAttempt.incrementAndGet()
        ready = false
        val activeSocket = socket
        socket = null
        activeSocket?.close(1000, "Remote channel closed")
        completePendingLaunches(false)
    }

    private fun isActive(
        attempt: Long,
        generation: Long,
        isCurrentGeneration: (Long) -> Boolean
    ): Boolean = attempt == connectionAttempt.get() && isCurrentGeneration(generation)

    private fun handleMessage(
        tv: SamsungTv,
        text: String,
        onAppsReceived: (List<TvApp>) -> Unit
    ) {
        val message = parseMobileBffMessage(text) ?: return
        when (val event = message.optString("event")) {
            "ms.channel.connect" -> {
                ready = true
                val sent = requestApps()
                Log.d(TAG, "MobileBFF accepted for ${tv.ip}; get.apptiles sent=$sent")
            }

            "ms.channel.unauthorized", "ms.channel.timeOut", "ms.error" -> {
                ready = false
                Log.d(TAG, "TV did not authorize MobileBFF channel for ${tv.ip}: $event")
            }

            MOBILE_BFF_EVENT -> handlePayload(tv, text, onAppsReceived)
        }
    }

    private fun handlePayload(
        tv: SamsungTv,
        text: String,
        onAppsReceived: (List<TvApp>) -> Unit
    ) {
        val data = parseMobileBffPayload(text) ?: return
        if (data.optString("id") == "get.apptiles") {
            val apps = parseMobileBffAppsResponse(data)
            if (!apps.isNullOrEmpty()) {
                Log.i(TAG, "TV returned ${apps.size} home-screen app tiles")
                onAppsReceived(apps)
            } else if (apps != null) {
                Log.d(TAG, "TV returned no home-screen app tiles")
            }
        }

        val sequenceId = data.optString("seqId").takeIf { it.isNotBlank() } ?: return
        val accepted = data.optJSONObject("response")
            ?.optString("status")
            .equals("ok", ignoreCase = true)
        pendingLaunches.remove(sequenceId)?.let { pending ->
            Log.i(TAG, "MobileBFF tile launch acknowledged=$accepted")
            pending.complete(accepted)
        }
    }

    private fun sendRequest(request: String, params: JSONObject = JSONObject()): Boolean {
        val activeSocket = socket ?: return false
        if (!ready) return false
        val sequenceId = requestId.incrementAndGet().toString()
        val payload = createMobileBffRequest(request, sequenceId, params)
        return activeSocket.send(payload.toString())
    }

    private fun completePendingLaunches(result: Boolean) {
        pendingLaunches.values.forEach { deferred ->
            if (!deferred.isCompleted) deferred.complete(result)
        }
        pendingLaunches.clear()
    }

    private fun encodeAppName(name: String): String {
        val encoded = Base64.encodeToString(name.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return URLEncoder.encode(encoded, "UTF-8")
    }

    private companion object {
        const val TAG = "SamsungMobileBffClient"
        const val MOBILE_BFF_CHANNEL = "com.samsung.tv.mobilebff"
        const val MOBILE_BFF_EVENT = "/sec/tv/appdata/mobilebff"
        const val MOBILE_BFF_REQUEST_TIMEOUT_MS = 5000L
    }
}

internal fun createMobileBffRequest(
    request: String,
    sequenceId: String,
    params: JSONObject = JSONObject()
): JSONObject {
    val data = JSONObject()
        .put("version", "0.2")
        .put("id", request)
        .put("seqId", sequenceId)
        .put("params", params)
    return JSONObject()
        .put("method", "ms.channel.emit")
        .put(
            "params",
            JSONObject()
                .put("event", "/sec/tv/appdata/mobilebff")
                .put("to", "host")
                .put("data", data.toString())
        )
}

internal fun parseMobileBffMessage(responseBody: String): JSONObject? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    val event = json.optString("event")
    if (event != "ms.channel.connect" &&
        event != "ms.channel.unauthorized" &&
        event != "ms.channel.timeOut" &&
        event != "ms.error" &&
        event != "/sec/tv/appdata/mobilebff"
    ) {
        return null
    }
    return json
}

internal fun parseMobileBffPayload(responseBody: String): JSONObject? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    if (json.optString("event") != "/sec/tv/appdata/mobilebff") return null
    return when (val data = json.opt("data")) {
        is JSONObject -> data
        is String -> try {
            JSONObject(data)
        } catch (_: JSONException) {
            null
        }
        else -> null
    }
}

internal fun parseMobileBffAppsResponse(responseBody: String): List<TvApp>? {
    val data = parseMobileBffPayload(responseBody) ?: return null
    return parseMobileBffAppsResponse(data)
}

private fun parseMobileBffAppsResponse(data: JSONObject): List<TvApp>? {
    if (data.optString("id") != "get.apptiles") return null
    val tiles = data.optJSONArray("response") ?: return null
    return buildList {
        for (index in 0 until tiles.length()) {
            val item = tiles.optJSONObject(index) ?: continue
            val tileId = item.optString("appId").trim()
            if (tileId.isBlank()) continue
            val name = item.optString("title").trim().ifBlank { tileId }
            val appId = if (tileId.startsWith("d/webapp@")) {
                tileId.substringAfter('@')
            } else {
                tileId
            }
            add(TvApp(appId = appId, name = name, launchTileId = tileId))
        }
    }.distinctBy { it.launchTileId }
}
