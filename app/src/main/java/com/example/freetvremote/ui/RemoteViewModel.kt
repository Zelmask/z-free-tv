package com.example.freetvremote.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.freetvremote.data.TvRepository
import com.example.freetvremote.R
import com.example.freetvremote.model.ConnectionState
import com.example.freetvremote.model.ControlMode
import com.example.freetvremote.model.DiscoveredTv
import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.ThemePreference
import com.example.freetvremote.model.TvApp
import com.example.freetvremote.network.SamsungTvClient
import com.example.freetvremote.network.SamsungTvDiscovery
import com.example.freetvremote.network.WakeOnLan
import com.example.freetvremote.network.isValidIpv4Address
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val SYSTEM_HAPTICS_SETTING = "haptic_feedback_enabled"

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TvRepository(application)
    private val discovery = SamsungTvDiscovery(application)

    private val client = SamsungTvClient(
        onTokenReceived = { tvId, token ->
            viewModelScope.launch {
                repository.updateToken(tvId, token)
            }
        },
        onTokenInvalidated = { tvId ->
            viewModelScope.launch {
                repository.updateToken(tvId, null)
            }
        },
        onCertificateReceived = { tvId, fingerprint ->
            viewModelScope.launch {
                repository.updateCertificateSha256(tvId, fingerprint)
            }
        }
    )

    val savedTvs: StateFlow<List<SamsungTv>> = repository.savedTvsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeTv: StateFlow<SamsungTv?> = combine(
        repository.savedTvsFlow,
        repository.activeTvIdFlow
    ) { list, activeId ->
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val connectionState: StateFlow<ConnectionState> = client.connectionState
    val installedApps: StateFlow<List<TvApp>> = client.installedApps

    val controlMode: StateFlow<ControlMode> = repository.controlModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ControlMode.DPAD)

    val hapticsEnabled: StateFlow<Boolean> = repository.hapticsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _deviceHapticsEnabled = MutableStateFlow(readDeviceHapticsEnabled(application))
    val deviceHapticsEnabled: StateFlow<Boolean> = _deviceHapticsEnabled.asStateFlow()

    val autoReconnect: StateFlow<Boolean> = repository.autoReconnectFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val themePreference: StateFlow<ThemePreference> = repository.themePreferenceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemePreference.SYSTEM)

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasScannedOnce = MutableStateFlow(false)
    val hasScannedOnce: StateFlow<Boolean> = _hasScannedOnce.asStateFlow()

    private val _isWaking = MutableStateFlow(false)
    val isWaking: StateFlow<Boolean> = _isWaking.asStateFlow()

    private val _isAddingManualTv = MutableStateFlow(false)
    val isAddingManualTv: StateFlow<Boolean> = _isAddingManualTv.asStateFlow()

    private val _hasLocalNetworkPermission = MutableStateFlow(checkLocalNetworkPermission())
    val hasLocalNetworkPermission: StateFlow<Boolean> = _hasLocalNetworkPermission.asStateFlow()

    private val _snackbarMessages = Channel<String>(Channel.BUFFERED)
    val snackbarMessages: Flow<String> = _snackbarMessages.receiveAsFlow()

    private var lastDisconnectedWarnMs = 0L
    private var wasBackgrounded = false

    init {
        // Observe successful connections to record timestamp
        viewModelScope.launch {
            connectionState.collect { state ->
                if (state is ConnectionState.Connected) {
                    repository.markConnected(state.tv.id)
                }
            }
        }

        // Auto-reconnect on startup if enabled, permitted, and a saved TV exists
        viewModelScope.launch {
            val shouldReconnect = repository.autoReconnectFlow.first()
            val saved = repository.savedTvsFlow.first()
            val activeId = repository.activeTvIdFlow.first()
            val initialTv = saved.firstOrNull { it.id == activeId } ?: saved.firstOrNull()
            if (shouldReconnect &&
                _hasLocalNetworkPermission.value &&
                initialTv != null &&
                connectionState.value is ConnectionState.Disconnected
            ) {
                client.connect(initialTv)
            }
        }
    }

    private fun checkLocalNetworkPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= 37) {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACCESS_LOCAL_NETWORK
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun readDeviceHapticsEnabled(application: Application): Boolean {
        return Settings.System.getInt(
            application.contentResolver,
            SYSTEM_HAPTICS_SETTING,
            1
        ) != 0
    }

    fun onAppBackgrounded() {
        wasBackgrounded = true
    }

    fun onAppResumed() {
        _deviceHapticsEnabled.value = readDeviceHapticsEnabled(getApplication())
        val wasGranted = _hasLocalNetworkPermission.value
        val nowGranted = checkLocalNetworkPermission()
        _hasLocalNetworkPermission.value = nowGranted
        val shouldCheckConnection = wasBackgrounded || (!wasGranted && nowGranted)
        wasBackgrounded = false
        if (!nowGranted || !shouldCheckConnection) return

        viewModelScope.launch {
            val saved = repository.savedTvsFlow.first()
            val activeId = repository.activeTvIdFlow.first()
            val tv = saved.firstOrNull { it.id == activeId } ?: saved.firstOrNull()
            if (tv == null) {
                if (saved.isEmpty() && !_hasScannedOnce.value) scanForTvs()
                return@launch
            }
            if (!repository.autoReconnectFlow.first()) return@launch

            val state = connectionState.value
            if (state !is ConnectionState.Connecting &&
                state !is ConnectionState.PairingRequired
            ) {
                client.connect(tv)
            }
        }
    }

    fun scanForTvs() {
        if (!checkLocalNetworkPermission()) {
            _hasLocalNetworkPermission.value = false
            emitMessage(getApplication<Application>().getString(R.string.grant_network_permission_scan))
            return
        }
        _hasLocalNetworkPermission.value = true
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val results = discovery.discoverTvs(includeSubnetScan = true)
                _discoveredTvs.value = results
                _hasScannedOnce.value = true
                if (results.isEmpty()) {
                    emitMessage(getApplication<Application>().getString(R.string.no_samsung_tvs_found))
                } else {
                    emitMessage(getApplication<Application>().getString(R.string.samsung_tvs_found, results.size, if (results.size == 1) "" else "s"))
                }
            } catch (e: Exception) {
                emitMessage(getApplication<Application>().getString(R.string.scan_failed, e.message ?: getApplication<Application>().getString(R.string.unknown_error)))
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun connectToDiscoveredTv(discovered: DiscoveredTv) {
        viewModelScope.launch {
            val existing = savedTvs.value.firstOrNull { it.id == discovered.id || it.ip == discovered.ip }
            val tv = SamsungTv(
                id = discovered.id,
                name = existing?.name ?: discovered.name,
                ip = discovered.ip,
                modelName = discovered.modelName,
                macAddress = discovered.macAddress.ifBlank { existing?.macAddress.orEmpty() },
                token = existing?.token,
                useSsl = discovered.useSsl,
                lastConnectedMs = existing?.lastConnectedMs ?: 0L
            )
            repository.saveOrUpdateTv(tv, setAsActive = true)
            client.connect(tv)
        }
    }

    fun addAndConnectManualTv(
        ipInput: String,
        nameInput: String,
        macInput: String,
        useSslFallback: Boolean
    ) {
        val ip = ipInput.trim()
        if (!isValidIpv4Address(ip)) {
            emitMessage(getApplication<Application>().getString(R.string.invalid_ipv4))
            return
        }
        val cleanMac = macInput.trim()
        if (cleanMac.isNotBlank() && !WakeOnLan.isValidMac(cleanMac)) {
            emitMessage(getApplication<Application>().getString(R.string.invalid_mac))
            return
        }

        viewModelScope.launch {
            _isAddingManualTv.value = true
            try {
                if (!checkLocalNetworkPermission()) {
                    _hasLocalNetworkPermission.value = false
                    emitMessage(getApplication<Application>().getString(R.string.network_permission_connect, ip))
                    return@launch
                }
                val probed = discovery.probeTv(ip)
                val existing = savedTvs.value.firstOrNull {
                    (probed != null && it.id == probed.id) || it.ip == ip
                }
                val tv = if (probed != null) {
                    SamsungTv(
                        id = probed.id,
                        name = nameInput.trim().ifBlank { existing?.name ?: probed.name },
                        ip = probed.ip,
                        modelName = probed.modelName,
                        macAddress = cleanMac.ifBlank { probed.macAddress.ifBlank { existing?.macAddress.orEmpty() } },
                        token = existing?.token,
                        useSsl = probed.useSsl,
                        lastConnectedMs = existing?.lastConnectedMs ?: 0L
                    )
                } else {
                    SamsungTv(
                        id = existing?.id ?: "manual-$ip",
                        name = nameInput.trim().ifBlank { existing?.name ?: getApplication<Application>().getString(R.string.samsung_tv_ip, ip) },
                        ip = ip,
                        modelName = existing?.modelName.orEmpty(),
                        macAddress = cleanMac.ifBlank { existing?.macAddress.orEmpty() },
                        token = existing?.token,
                        useSsl = useSslFallback,
                        lastConnectedMs = existing?.lastConnectedMs ?: 0L
                    )
                }

                repository.saveOrUpdateTv(tv, setAsActive = true)
                client.connect(tv)
                if (probed == null) {
                    emitMessage(getApplication<Application>().getString(R.string.saved_tv_connecting, tv.name))
                } else {
                    emitMessage(getApplication<Application>().getString(R.string.found_tv_connecting, probed.name))
                }
            } finally {
                _isAddingManualTv.value = false
            }
        }
    }

    fun selectAndConnectTv(tv: SamsungTv) {
        viewModelScope.launch {
            repository.setActiveTvId(tv.id)
            if (!checkLocalNetworkPermission()) {
                _hasLocalNetworkPermission.value = false
                emitMessage(getApplication<Application>().getString(R.string.grant_permission_connect, tv.name))
                return@launch
            }
            client.connect(tv)
        }
    }

    fun reconnectActiveTv() {
        val tv = activeTv.value
        if (tv == null) {
            emitMessage(getApplication<Application>().getString(R.string.no_tv_scan_or_add))
            return
        }
        if (!checkLocalNetworkPermission()) {
            _hasLocalNetworkPermission.value = false
            emitMessage(getApplication<Application>().getString(R.string.grant_permission_connect, tv.name))
            return
        }
        client.connect(tv)
    }

    fun disconnect() {
        client.disconnect(resetState = true)
    }

    fun wakeTv(tv: SamsungTv) {
        if (!checkLocalNetworkPermission()) {
            _hasLocalNetworkPermission.value = false
            emitMessage(getApplication<Application>().getString(R.string.grant_permission_wol))
            return
        }
        if (!WakeOnLan.isValidMac(tv.macAddress)) {
            emitMessage(getApplication<Application>().getString(R.string.no_mac_saved, tv.name))
            return
        }
        viewModelScope.launch {
            _isWaking.value = true
            try {
                val sent = WakeOnLan.send(tv.macAddress, tv.ip)
                if (sent) {
                    emitMessage(getApplication<Application>().getString(R.string.wol_sent, tv.name))
                    delay(2800)
                    if (activeTv.value?.id == tv.id && connectionState.value !is ConnectionState.Connected) {
                        client.connect(tv)
                    }
                } else {
                    emitMessage(getApplication<Application>().getString(R.string.wol_failed))
                }
            } finally {
                _isWaking.value = false
            }
        }
    }

    fun handlePowerButton() {
        val tv = activeTv.value
        if (tv == null) {
            emitMessage(getApplication<Application>().getString(R.string.no_tv_in_devices))
            return
        }
        if (connectionState.value is ConnectionState.Connected) {
            sendKey(SamsungKey.POWER)
        } else if (WakeOnLan.isValidMac(tv.macAddress)) {
            wakeTv(tv)
        } else {
            emitMessage(getApplication<Application>().getString(R.string.tv_offline_wake))
            client.connect(tv)
        }
    }

    fun renameTv(tvId: String, newName: String) {
        viewModelScope.launch {
            repository.renameTv(tvId, newName)
        }
    }

    fun updateMacAddress(tvId: String, macAddress: String) {
        val clean = macAddress.trim()
        if (clean.isNotBlank() && !WakeOnLan.isValidMac(clean)) {
            emitMessage(getApplication<Application>().getString(R.string.invalid_mac))
            return
        }
        viewModelScope.launch {
            repository.updateMacAddress(tvId, clean)
            emitMessage(getApplication<Application>().getString(R.string.mac_updated))
        }
    }

    fun removeTv(tvId: String) {
        viewModelScope.launch {
            val currentState = connectionState.value
            val connectedId = when (currentState) {
                is ConnectionState.Connected -> currentState.tv.id
                is ConnectionState.Connecting -> currentState.tv.id
                is ConnectionState.PairingRequired -> currentState.tv.id
                is ConnectionState.Error -> currentState.tv?.id
                ConnectionState.Disconnected -> null
            }
            if (connectedId == tvId) {
                client.disconnect(resetState = true)
            }
            repository.removeTv(tvId)
            emitMessage(getApplication<Application>().getString(R.string.tv_removed))
        }
    }

    fun sendKey(key: SamsungKey, cmd: String = "Click") {
        val sent = client.sendKey(key, cmd)
        if (!sent) {
            notifyNotConnected()
        }
    }

    fun sendTextToTv(text: String, finishInput: Boolean = true) {
        if (text.isEmpty()) return
        val sent = client.sendText(text)
        if (!sent) {
            notifyNotConnected()
            return
        }
        if (finishInput) {
            client.sendInputEnd()
        }
    }

    fun sendMouseMove(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        client.sendMouseMove(dx, dy)
    }

    fun sendMouseClick() {
        if (!client.sendMouseClick()) {
            notifyNotConnected()
        }
    }

    fun refreshApps() {
        if (connectionState.value !is ConnectionState.Connected) {
            notifyNotConnected()
            return
        }
        client.requestInstalledApps()
    }

    fun launchApp(app: TvApp) {
        val tv = activeTv.value
        if (tv == null) {
            emitMessage(getApplication<Application>().getString(R.string.no_active_tv))
            return
        }
        viewModelScope.launch {
            val restOk = client.launchAppViaRest(tv.ip, app.appId)
            val wsSent = !restOk &&
                connectionState.value is ConnectionState.Connected &&
                client.launchApp(app.appId, app.appType)
            if (restOk || wsSent) {
                emitMessage(getApplication<Application>().getString(R.string.launching_app, app.name))
            } else {
                emitMessage(getApplication<Application>().getString(R.string.launch_app_failed, app.name))
            }
        }
    }

    fun setControlMode(mode: ControlMode) {
        viewModelScope.launch { repository.setControlMode(mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoReconnect(enabled) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    private fun notifyNotConnected() {
        val now = System.currentTimeMillis()
        if (now - lastDisconnectedWarnMs > 2500L) {
            lastDisconnectedWarnMs = now
            val tv = activeTv.value
            if (tv == null) {
                emitMessage(getApplication<Application>().getString(R.string.no_tv_connected))
            } else {
                emitMessage(getApplication<Application>().getString(R.string.tv_not_connected))
            }
        }
    }

    private fun emitMessage(message: String) {
        _snackbarMessages.trySend(message)
    }

    override fun onCleared() {
        client.disconnect(resetState = false)
    }
}
