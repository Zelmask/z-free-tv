package com.example.freetvremote.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.freetvremote.model.ControlMode
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val Context.tvDataStore: DataStore<Preferences> by preferencesDataStore(name = "free_tv_remote_prefs")

class TvRepository(private val context: Context) {

    private object Keys {
        val SAVED_TVS = stringPreferencesKey("saved_tvs_json")
        val SAVED_TVS_RECOVERY = stringPreferencesKey("saved_tvs_json_recovery")
        val ACTIVE_TV_ID = stringPreferencesKey("active_tv_id")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val THEME_PREF = stringPreferencesKey("theme_pref")
    }

    val savedTvsFlow: Flow<List<SamsungTv>> = context.tvDataStore.data.map { prefs ->
        readSavedTvList(prefs)
    }

    val activeTvIdFlow: Flow<String?> = context.tvDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_TV_ID]
    }

    val hapticsEnabledFlow: Flow<Boolean> = context.tvDataStore.data.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    val autoReconnectFlow: Flow<Boolean> = context.tvDataStore.data.map { prefs ->
        prefs[Keys.AUTO_RECONNECT] ?: true
    }

    val controlModeFlow: Flow<ControlMode> = context.tvDataStore.data.map { prefs ->
        val raw = prefs[Keys.CONTROL_MODE]
        ControlMode.entries.firstOrNull { it.name == raw } ?: ControlMode.DPAD
    }

    val themePreferenceFlow: Flow<ThemePreference> = context.tvDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_PREF]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    suspend fun saveOrUpdateTv(tv: SamsungTv, setAsActive: Boolean = true) {
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).toMutableList()
            val index = current.indexOfFirst { it.id == tv.id || it.ip == tv.ip }
            val merged = if (index >= 0) {
                val existing = current[index]
                tv.copy(
                    token = tv.token ?: existing.token,
                    certificateSha256 = tv.certificateSha256 ?: existing.certificateSha256,
                    macAddress = tv.macAddress.ifBlank { existing.macAddress },
                    modelName = tv.modelName.ifBlank { existing.modelName }
                ).also { current[index] = it }
            } else {
                tv.also { current.add(0, it) }
            }
            writeSavedTvList(prefs, current)
            if (setAsActive) {
                prefs[Keys.ACTIVE_TV_ID] = merged.id
            }
        }
    }

    suspend fun updateToken(tvId: String, token: String?) {
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).map { tv ->
                if (tv.id == tvId) tv.copy(token = token) else tv
            }
            writeSavedTvList(prefs, current)
        }
    }

    suspend fun updateCertificateSha256(tvId: String, fingerprint: String) {
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).map { tv ->
                if (tv.id == tvId) tv.copy(certificateSha256 = fingerprint) else tv
            }
            writeSavedTvList(prefs, current)
        }
    }

    suspend fun markConnected(tvId: String, nowMs: Long = System.currentTimeMillis()) {
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).map { tv ->
                if (tv.id == tvId) tv.copy(lastConnectedMs = nowMs) else tv
            }
            writeSavedTvList(prefs, current)
        }
    }

    suspend fun updateMacAddress(tvId: String, macAddress: String) {
        val clean = macAddress.trim()
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).map { tv ->
                if (tv.id == tvId) tv.copy(macAddress = clean) else tv
            }
            writeSavedTvList(prefs, current)
        }
    }

    suspend fun renameTv(tvId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        context.tvDataStore.edit { prefs ->
            val current = readSavedTvList(prefs).map { tv ->
                if (tv.id == tvId) tv.copy(name = clean) else tv
            }
            writeSavedTvList(prefs, current)
        }
    }

    suspend fun removeTv(tvId: String) {
        context.tvDataStore.edit { prefs ->
            val updated = readSavedTvList(prefs).filterNot { it.id == tvId }
            writeSavedTvList(prefs, updated)
            if (prefs[Keys.ACTIVE_TV_ID] == tvId) {
                if (updated.isNotEmpty()) {
                    prefs[Keys.ACTIVE_TV_ID] = updated.first().id
                } else {
                    prefs.remove(Keys.ACTIVE_TV_ID)
                }
            }
        }
    }

    suspend fun setActiveTvId(tvId: String) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_TV_ID] = tvId
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.AUTO_RECONNECT] = enabled
        }
    }

    suspend fun setControlMode(mode: ControlMode) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.CONTROL_MODE] = mode.name
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.THEME_PREF] = theme.name
        }
    }

    private fun encodeTvList(list: List<SamsungTv>): String {
        val arr = JSONArray()
        list.forEach { tv ->
            arr.put(JSONObject().apply {
                put("id", tv.id)
                put("name", tv.name)
                put("ip", tv.ip)
                put("modelName", tv.modelName)
                put("macAddress", tv.macAddress)
                put("token", tv.token ?: "")
                put("certificateSha256", tv.certificateSha256 ?: "")
                put("useSsl", tv.useSsl)
                put("lastConnectedMs", tv.lastConnectedMs)
            })
        }
        return arr.toString()
    }

    private fun writeSavedTvList(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        list: List<SamsungTv>
    ) {
        val encoded = encodeTvList(list)
        prefs[Keys.SAVED_TVS_RECOVERY] = encoded
        prefs[Keys.SAVED_TVS] = encoded
    }

    private fun readSavedTvList(prefs: Preferences): List<SamsungTv> {
        val primary = prefs[Keys.SAVED_TVS]
        if (primary.isNullOrBlank()) {
            return prefs[Keys.SAVED_TVS_RECOVERY]
                ?.let(::decodeTvList)
                ?: emptyList()
        }
        decodeTvList(primary)?.let { return it }

        Log.e(TAG, "Saved TV list is malformed; attempting recovery copy")
        val recovery = prefs[Keys.SAVED_TVS_RECOVERY]?.let(::decodeTvList)
        if (recovery != null) {
            Log.w(TAG, "Restored saved TV list from recovery copy")
            return recovery
        }
        Log.e(TAG, "No valid saved TV recovery copy is available")
        return emptyList()
    }

    private fun decodeTvList(raw: String): List<SamsungTv>? {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val ip = obj.optString("ip")
                    if (id.isNotBlank() && ip.isNotBlank()) {
                        add(
                            SamsungTv(
                                id = id,
                                name = obj.optString("name").ifBlank { "Samsung TV" },
                                ip = ip,
                                modelName = obj.optString("modelName"),
                                macAddress = obj.optString("macAddress"),
                                token = obj.optString("token").takeIf { it.isNotBlank() },
                                certificateSha256 = obj.optString("certificateSha256").takeIf { it.isNotBlank() },
                                useSsl = obj.optBoolean("useSsl", true),
                                lastConnectedMs = obj.optLong("lastConnectedMs", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: JSONException) {
            null
        }
    }

    companion object {
        private const val TAG = "TvRepository"
    }
}
