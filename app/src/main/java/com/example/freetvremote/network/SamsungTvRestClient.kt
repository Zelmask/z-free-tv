package com.example.freetvremote.network

import android.util.Log
import com.example.freetvremote.model.TvApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

internal class SamsungTvRestClient(
    private val httpClient: OkHttpClient = SamsungSslHelper.createProbeClient()
) {
    suspend fun launchApp(ip: String, appId: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(applicationUrl(ip, appId))
            .post("".toRequestBody("application/json".toMediaType()))
            .build()
        try {
            httpClient.newCall(request).execute().use { it.isSuccessful }
        } catch (e: IOException) {
            Log.d(TAG, "REST app launch failed for $appId", e)
            false
        }
    }

    fun findKnownApp(ip: String, candidate: TvApp): TvApp? {
        return try {
            val request = Request.Builder()
                .url(applicationUrl(ip, candidate.appId))
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                parseKnownAppResponse(candidate, response.body.string())
            }
        } catch (e: IOException) {
            Log.d(TAG, "Could not verify whether ${candidate.name} is installed", e)
            null
        }
    }

    fun fetchAppStatus(ip: String, appId: String): TvAppStatus? {
        return try {
            val request = Request.Builder()
                .url(applicationUrl(ip, appId))
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.d(TAG, "No TV status for app $appId: HTTP ${response.code}")
                    null
                } else {
                    parseTvAppStatus(appId, response.body.string())
                }
            }
        } catch (e: IOException) {
            Log.d(TAG, "Could not check TV status for app $appId", e)
            null
        }
    }

    private fun applicationUrl(ip: String, appId: String): String {
        val encodedAppId = URLEncoder.encode(appId, "UTF-8").replace("+", "%20")
        return "http://$ip:8001/api/v2/applications/$encodedAppId"
    }

    private companion object {
        const val TAG = "SamsungTvRestClient"
    }
}

internal fun parseKnownAppResponse(candidate: TvApp, responseBody: String): TvApp? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    if (json.optString("id") != candidate.appId) return null
    val name = json.optString("name")
    if (name.isBlank()) return null
    val running = parseBooleanValue(json.opt("running"))
    val visible = parseBooleanValue(json.opt("visible"))
    if (running == null && visible == null) return null
    return candidate.copy(
        name = name,
        isRunning = running,
        isVisible = visible
    )
}

internal data class TvAppStatus(
    val isRunning: Boolean?,
    val isVisible: Boolean?
)

internal fun applyTvAppStatus(app: TvApp, status: TvAppStatus?): TvApp =
    app.copy(isRunning = status?.isRunning, isVisible = status?.isVisible)

internal fun parseTvAppStatus(expectedAppId: String, responseBody: String): TvAppStatus? {
    val json = try {
        JSONObject(responseBody)
    } catch (_: JSONException) {
        return null
    }
    if (json.optString("id") != expectedAppId) return null
    val running = parseBooleanValue(json.opt("running"))
    val visible = parseBooleanValue(json.opt("visible"))
    if (running == null && visible == null) return null
    return TvAppStatus(isRunning = running, isVisible = visible)
}

private fun parseBooleanValue(value: Any?): Boolean? {
    return when (value) {
        is Boolean -> value
        is Number -> when (value.toDouble()) {
            1.0 -> true
            0.0 -> false
            else -> null
        }
        is String -> when (value.trim().lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
        else -> null
    }
}
