package com.example.freetvremote.network

import android.util.Base64
import android.util.Log
import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.TvApp
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder

internal sealed interface SamsungRemoteControlEvent {
    data class Connected(val token: String?) : SamsungRemoteControlEvent
    data object Unauthorized : SamsungRemoteControlEvent
    data object PairingTimedOut : SamsungRemoteControlEvent
    data class InstalledApps(val apps: List<TvApp>) : SamsungRemoteControlEvent
}

internal class SamsungRemoteControlClient {
    private var socket: WebSocket? = null

    fun connect(
        tv: SamsungTv,
        generation: Long,
        wsClient: OkHttpClient,
        isCurrentGeneration: (Long) -> Boolean,
        onEvent: (SamsungRemoteControlEvent) -> Unit,
        onFailure: (Throwable) -> Unit,
        onClosed: (Int, String) -> Unit,
        onInvalidAddress: () -> Unit
    ): Boolean {
        val tokenParam = if (tv.useSsl && !tv.token.isNullOrBlank()) {
            "&token=${URLEncoder.encode(tv.token, "UTF-8")}"
        } else {
            ""
        }
        val scheme = if (tv.useSsl) "wss" else "ws"
        val port = if (tv.useSsl) 8002 else 8001
        val url = "$scheme://${tv.ip}:$port/api/v2/channels/samsung.remote.control" +
            "?name=${encodeAppName("FreeTV Remote")}$tokenParam"
        val request = try {
            Request.Builder().url(url).build()
        } catch (_: IllegalArgumentException) {
            onInvalidAddress()
            return false
        }

        Log.d(TAG, "Connecting to TV ${tv.name} at $scheme://${tv.ip}:$port (hasToken=${!tv.token.isNullOrBlank()})")
        val webSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!isActive(generation, isCurrentGeneration)) return
                Log.d(TAG, "WebSocket opened for ${tv.ip}")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!isActive(generation, isCurrentGeneration)) return
                parseRemoteControlEvent(text)?.let(onEvent)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!isActive(generation, isCurrentGeneration)) return
                if (socket === webSocket) socket = null
                onFailure(t)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isActive(generation, isCurrentGeneration)) return
                if (socket === webSocket) socket = null
                onClosed(code, reason)
            }
        })
        socket = webSocket
        return true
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
        return send(payload)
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
        return send(payload)
    }

    fun sendInputEnd(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("TypeOfRemote", "SendInputEnd")
            })
        }
        return send(payload)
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
        return send(payload)
    }

    fun sendMouseClick(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.remote.control")
            put("params", JSONObject().apply {
                put("Cmd", "LeftClick")
                put("TypeOfRemote", "ProcessMouseDevice")
            })
        }
        return send(payload)
    }

    fun requestInstalledApps(): Boolean {
        val payload = JSONObject().apply {
            put("method", "ms.channel.emit")
            put("params", JSONObject().apply {
                put("event", "ed.installedApp.get")
                put("to", "host")
            })
        }
        return send(payload)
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
        return send(payload)
    }

    fun close() {
        val activeSocket = socket
        socket = null
        activeSocket?.close(1000, "User disconnected")
    }

    private fun send(payload: JSONObject): Boolean = socket?.send(payload.toString()) == true

    private fun encodeAppName(name: String): String {
        val base64Name = Base64.encodeToString(name.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return URLEncoder.encode(base64Name, "UTF-8")
    }

    private fun isActive(
        generation: Long,
        isCurrentGeneration: (Long) -> Boolean
    ): Boolean = isCurrentGeneration(generation)

    private companion object {
        const val TAG = "SamsungRemoteControl"
    }
}

internal fun parseRemoteControlEvent(responseBody: String): SamsungRemoteControlEvent? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    return when (json.optString("event")) {
        "ms.channel.connect" -> {
            val token = json.optJSONObject("data")?.optString("token")
                ?.takeIf { it.isNotBlank() }
            SamsungRemoteControlEvent.Connected(token)
        }

        "ms.channel.unauthorized" -> SamsungRemoteControlEvent.Unauthorized
        "ms.channel.timeOut" -> SamsungRemoteControlEvent.PairingTimedOut
        "ed.installedApp.get" -> parseInstalledAppsResponse(responseBody)
            ?.let(SamsungRemoteControlEvent::InstalledApps)

        else -> null
    }
}

internal fun parseInstalledAppsResponse(responseBody: String): List<TvApp>? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    val appArray = json.optJSONObject("data")?.optJSONArray("data") ?: return null
    return buildList {
        for (index in 0 until appArray.length()) {
            val item = appArray.optJSONObject(index) ?: continue
            val appId = item.optString("appId")
            val name = item.optString("name")
            if (appId.isNotBlank() && name.isNotBlank()) {
                add(
                    TvApp(
                        appId = appId,
                        name = name,
                        appType = item.optInt("app_type", 2)
                    )
                )
            }
        }
    }
        .distinctBy { it.appId }
        .sortedBy { it.name.lowercase() }
}
