package com.example.freetvremote.network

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
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class SamsungTvClient(
    private val onTokenReceived: (tvId: String, token: String) -> Unit,
    private val onTokenInvalidated: (tvId: String) -> Unit,
    private val onCertificateReceived: (tvId: String, fingerprint: String) -> Unit
) {
    private val wsClientBase = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val remoteControlClient = SamsungRemoteControlClient()
    private val mobileBffClient = SamsungMobileBffClient()
    private val restClient = SamsungTvRestClient()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _installedApps = MutableStateFlow<List<TvApp>>(emptyList())
    val installedApps: StateFlow<List<TvApp>> = _installedApps.asStateFlow()

    private val appStatusScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appStatusRequestId = AtomicLong()
    private var activeWebSocketClient: OkHttpClient? = null
    private var activeTv: SamsungTv? = null
    private var appStatusJob: Job? = null
    private var appStatusRefreshJob: Job? = null
    private var appListFallbackJob: Job? = null

    @Volatile
    private var mobileBffAppsReceived = false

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

        val wsClient = SamsungSslHelper.createLocalTvClient(
            connectTimeoutSeconds = 6,
            readTimeoutSeconds = 0,
            baseClient = wsClientBase,
            expectedCertificateSha256 = tv.certificateSha256,
            onFirstCertificate = { fingerprint ->
                onCertificateReceived(tv.id, fingerprint)
            }
        )
        activeWebSocketClient = wsClient
        remoteControlClient.connect(
            tv = tv,
            generation = generation,
            wsClient = wsClient,
            isCurrentGeneration = { it == connectionGeneration },
            onEvent = { event -> handleRemoteEvent(tv, generation, event) },
            onFailure = { error -> handleRemoteFailure(tv, generation, error) },
            onClosed = { code, reason -> handleRemoteClosed(tv, generation, code, reason) },
            onInvalidAddress = {
                _connectionState.value = ConnectionState.Error("Invalid TV IP address.", tv)
            }
        )
    }

    fun disconnect(resetState: Boolean = true) {
        connectionGeneration++
        appStatusRequestId.incrementAndGet()
        appStatusJob?.cancel()
        appStatusJob = null
        appStatusRefreshJob?.cancel()
        appStatusRefreshJob = null
        appListFallbackJob?.cancel()
        appListFallbackJob = null
        mobileBffClient.close()
        remoteControlClient.close()
        activeWebSocketClient = null
        activeTv = null
        mobileBffAppsReceived = false
        if (resetState) {
            _installedApps.value = emptyList()
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    fun sendKey(key: SamsungKey, cmd: String = "Click"): Boolean {
        val sent = remoteControlClient.sendKey(key, cmd)
        if (sent) {
            activeTv?.let { schedulePopularAppsFallback(it, connectionGeneration) }
            if (key in APP_STATUS_REFRESH_KEYS) scheduleAppStatusRefresh()
        }
        return sent
    }

    fun refreshInstalledAppStatuses() {
        val tv = activeTv ?: return
        val apps = _installedApps.value
        if (apps.isEmpty()) {
            requestInstalledApps()
        } else {
            refreshAppStatuses(tv, apps)
        }
    }

    fun scheduleAppStatusRefresh(targetAppId: String? = null) {
        val tv = activeTv ?: return
        val generation = connectionGeneration
        appStatusRefreshJob?.cancel()
        appStatusRefreshJob = appStatusScope.launch {
            val retryDelays = if (targetAppId == null) {
                NAVIGATION_STATUS_REFRESH_DELAYS_MS
            } else {
                APP_LAUNCH_STATUS_REFRESH_DELAYS_MS
            }
            for (delayMs in retryDelays) {
                delay(delayMs)
                if (generation != connectionGeneration || activeTv?.id != tv.id) return@launch

                val apps = _installedApps.value
                if (apps.isEmpty()) {
                    requestInstalledApps()
                } else {
                    refreshAppStatuses(tv, apps)
                    appStatusJob?.join()
                }

                if (targetAppId != null && _installedApps.value.any {
                        it.statusAppId == targetAppId && it.isVisible == true
                    }
                ) {
                    return@launch
                }
            }
        }
    }

    fun sendText(text: String): Boolean = remoteControlClient.sendText(text)

    fun sendInputEnd(): Boolean = remoteControlClient.sendInputEnd()

    fun sendMouseMove(dx: Int, dy: Int): Boolean = remoteControlClient.sendMouseMove(dx, dy)

    fun sendMouseClick(): Boolean = remoteControlClient.sendMouseClick()

    fun requestInstalledApps(): Boolean {
        appStatusRequestId.incrementAndGet()
        appStatusJob?.cancel()
        appStatusJob = null
        appListFallbackJob?.cancel()
        appListFallbackJob = null
        mobileBffAppsReceived = false
        _installedApps.value = emptyList()

        val sent = remoteControlClient.requestInstalledApps()
        if (sent) requestMobileBffApps()
        return sent
    }

    suspend fun launchApp(app: TvApp): Boolean {
        val tv = activeTv ?: return false
        val tileLaunched = app.launchTileId?.let { mobileBffClient.launchAppTile(it) } == true
        val restLaunched = !tileLaunched && restClient.launchApp(tv.ip, app.appId)
        val remoteLaunched = !tileLaunched && !restLaunched &&
            _connectionState.value is ConnectionState.Connected &&
            remoteControlClient.launchApp(app.appId, app.appType)
        val launched = tileLaunched || restLaunched || remoteLaunched
        if (launched) scheduleAppStatusRefresh(app.statusAppId)
        return launched
    }

    private fun handleRemoteEvent(
        tv: SamsungTv,
        generation: Long,
        event: SamsungRemoteControlEvent
    ) {
        if (generation != connectionGeneration) return
        when (event) {
            is SamsungRemoteControlEvent.Connected -> {
                val updatedTv = event.token?.let { token ->
                    onTokenReceived(tv.id, token)
                    tv.copy(token = token)
                } ?: tv
                activeTv = updatedTv
                _connectionState.value = ConnectionState.Connected(updatedTv)
                requestInstalledApps()
            }

            SamsungRemoteControlEvent.Unauthorized -> {
                onTokenInvalidated(tv.id)
                _connectionState.value = ConnectionState.Error(
                    "TV rejected pairing. Tap Reconnect and select Allow on your TV.",
                    tv.copy(token = null)
                )
            }

            SamsungRemoteControlEvent.PairingTimedOut -> {
                _connectionState.value = ConnectionState.Error(
                    "Pairing prompt timed out on TV. Tap Reconnect and select Allow.",
                    tv
                )
            }

            is SamsungRemoteControlEvent.InstalledApps -> {
                if (!mobileBffAppsReceived) {
                    appListFallbackJob?.cancel()
                    appListFallbackJob = null
                    _installedApps.value = event.apps
                    refreshAppStatuses(tv, event.apps)
                }
            }
        }
    }

    private fun requestMobileBffApps() {
        if (mobileBffClient.requestApps()) return
        val tv = activeTv ?: return
        val wsClient = activeWebSocketClient ?: return
        val generation = connectionGeneration
        mobileBffClient.connect(
            tv = tv,
            generation = generation,
            wsClient = wsClient,
            isCurrentGeneration = { it == connectionGeneration },
            onAppsReceived = { apps ->
                if (generation != connectionGeneration || activeTv?.id != tv.id) return@connect
                mobileBffAppsReceived = true
                appListFallbackJob?.cancel()
                appListFallbackJob = null
                _installedApps.value = apps
                refreshAppStatuses(tv, apps)
            }
        )
    }

    private fun handleRemoteFailure(tv: SamsungTv, generation: Long, error: Throwable) {
        if (generation != connectionGeneration) return
        activeWebSocketClient = null
        mobileBffClient.close()
        val failureMessage = redactToken(error.message ?: "Connection failed")
        Log.w(TAG, "WS failure for ${tv.ip}: ${error.javaClass.simpleName}: $failureMessage")
        val certificateChanged = generateSequence(error) { it.cause }
            .any { it.message?.contains("certificate fingerprint changed", ignoreCase = true) == true }
        val reason = when {
            certificateChanged ->
                "TV security certificate changed. Remove and add the TV again to trust it."
            error.message?.contains("EPERM", ignoreCase = true) == true ->
                "Local network access denied by Android. Grant Local Network permission."
            error.message?.contains("EHOSTUNREACH", ignoreCase = true) == true ||
                error.message?.contains("Failed to connect", ignoreCase = true) == true ||
                error.message?.contains("timeout", ignoreCase = true) == true ->
                "TV is unreachable or powered off (${tv.ip})."
            else -> failureMessage
        }
        _connectionState.value = ConnectionState.Error(reason, tv)
    }

    private fun handleRemoteClosed(tv: SamsungTv, generation: Long, code: Int, reason: String) {
        if (generation != connectionGeneration) return
        Log.d(TAG, "WS closed for ${tv.ip}: code=$code reason=$reason")
        activeWebSocketClient = null
        mobileBffClient.close()
        if (_connectionState.value is ConnectionState.Connected ||
            _connectionState.value is ConnectionState.PairingRequired
        ) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    private fun schedulePopularAppsFallback(tv: SamsungTv, generation: Long) {
        appListFallbackJob?.cancel()
        appListFallbackJob = appStatusScope.launch {
            delay(APP_LIST_RESPONSE_TIMEOUT_MS)
            if (generation != connectionGeneration || _installedApps.value.isNotEmpty()) return@launch

            val apps = SamsungAppCatalog.popularShortcuts.map { candidate ->
                async { restClient.findKnownApp(tv.ip, candidate) }
            }.awaitAll().filterNotNull().sortedBy { it.name.lowercase() }

            if (generation == connectionGeneration &&
                activeTv?.id == tv.id &&
                _installedApps.value.isEmpty()
            ) {
                _installedApps.value = apps
            }
        }
    }

    private fun refreshAppStatuses(tv: SamsungTv, apps: List<TvApp>) {
        appStatusJob?.cancel()
        val requestId = appStatusRequestId.incrementAndGet()
        appStatusJob = appStatusScope.launch {
            val statuses = apps.mapNotNull { app ->
                app.statusAppId?.let { appId ->
                    async { app.appId to restClient.fetchAppStatus(tv.ip, appId) }
                }
            }.awaitAll().toMap()

            if (requestId != appStatusRequestId.get() || activeTv?.id != tv.id) return@launch
            _installedApps.value = apps.map { app ->
                val status = statuses[app.appId]
                applyTvAppStatus(app, status)
            }
        }
    }

    private fun redactToken(message: String): String {
        val tokenPattern = Regex("(?i)([?&]token=)[^&\\s]+")
        return tokenPattern.replace(message) { match ->
            "${match.groupValues[1]}[redacted]"
        }
    }

    private companion object {
        const val TAG = "SamsungTvClient"
        const val APP_LIST_RESPONSE_TIMEOUT_MS = 3000L
        val NAVIGATION_STATUS_REFRESH_DELAYS_MS = longArrayOf(900L, 2500L, 6000L)
        val APP_LAUNCH_STATUS_REFRESH_DELAYS_MS =
            longArrayOf(900L, 1800L, 3500L, 7000L, 12000L)
        val APP_STATUS_REFRESH_KEYS = setOf(
            SamsungKey.HOME,
            SamsungKey.BACK,
            SamsungKey.SOURCE,
            SamsungKey.ENTER
        )
    }
}
