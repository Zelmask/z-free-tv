package com.example.freetvremote.model

import androidx.annotation.StringRes
import com.example.freetvremote.R

data class SamsungTv(
    val id: String,
    val name: String,
    val ip: String,
    val modelName: String = "",
    val macAddress: String = "",
    val token: String? = null,
    val useSsl: Boolean = true,
    val lastConnectedMs: Long = 0L,
    val certificateSha256: String? = null
) {
    val displayModel: String
        get() = modelName.ifBlank { "Samsung Smart TV" }
}

data class DiscoveredTv(
    val id: String,
    val name: String,
    val ip: String,
    val modelName: String,
    val macAddress: String,
    val useSsl: Boolean,
    val powerState: String = ""
)

data class TvApp(
    val appId: String,
    val name: String,
    val appType: Int = 2,
    val isRunning: Boolean? = null,
    val isVisible: Boolean? = null,
    val launchTileId: String? = null
) {
    val statusAppId: String?
        get() = when {
            launchTileId == null -> appId
            launchTileId.startsWith("d/webapp@") -> appId
            else -> null
        }
}

object SamsungAppCatalog {
    val popularShortcuts = listOf(
        TvApp(appId = "111299001912", name = "YouTube"),
        TvApp(appId = "3201907018807", name = "Netflix"),
        TvApp(appId = "3201910019365", name = "Prime Video"),
        TvApp(appId = "3201901017640", name = "Disney+"),
        TvApp(appId = "3201807016597", name = "Apple TV"),
        TvApp(appId = "3201606009684", name = "Spotify"),
        TvApp(appId = "3201512006963", name = "Plex"),
        TvApp(appId = "3201710015037", name = "Samsung TV Plus")
    )
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val tv: SamsungTv) : ConnectionState
    data class PairingRequired(val tv: SamsungTv) : ConnectionState
    data class Connected(val tv: SamsungTv) : ConnectionState
    data class Error(val message: String, val tv: SamsungTv? = null) : ConnectionState
}

enum class ControlMode(@StringRes val labelRes: Int) {
    DPAD(R.string.mode_dpad),
    TOUCHPAD(R.string.mode_touchpad),
    NUMPAD(R.string.mode_keypad)
}

enum class ThemePreference(@StringRes val labelRes: Int) {
    DARK(R.string.theme_dark),
    LIGHT(R.string.theme_light),
    SYSTEM(R.string.theme_system)
}

enum class SamsungKey(val code: String) {
    POWER("KEY_POWER"),
    POWER_OFF("KEY_POWEROFF"),
    SOURCE("KEY_SOURCE"),
    HOME("KEY_HOME"),
    MENU("KEY_MENU"),
    SETTINGS("KEY_MENU"),
    INFO("KEY_INFO"),
    GUIDE("KEY_GUIDE"),
    TOOLS("KEY_TOOLS"),
    AMBIENT("KEY_AMBIENT"),
    BACK("KEY_RETURN"),
    EXIT("KEY_EXIT"),
    UP("KEY_UP"),
    DOWN("KEY_DOWN"),
    LEFT("KEY_LEFT"),
    RIGHT("KEY_RIGHT"),
    ENTER("KEY_ENTER"),
    VOL_UP("KEY_VOLUP"),
    VOL_DOWN("KEY_VOLDOWN"),
    MUTE("KEY_MUTE"),
    CH_UP("KEY_CHUP"),
    CH_DOWN("KEY_CHDOWN"),
    CH_LIST("KEY_CH_LIST"),
    PRE_CH("KEY_PRECH"),
    PLAY("KEY_PLAY"),
    PAUSE("KEY_PAUSE"),
    STOP("KEY_STOP"),
    REWIND("KEY_REWIND"),
    FAST_FORWARD("KEY_FF"),
    PLAY_BACK("KEY_PLAY_BACK"),
    REC("KEY_REC"),
    RED("KEY_RED"),
    GREEN("KEY_GREEN"),
    YELLOW("KEY_YELLOW"),
    BLUE("KEY_BLUE"),
    NUM_0("KEY_0"),
    NUM_1("KEY_1"),
    NUM_2("KEY_2"),
    NUM_3("KEY_3"),
    NUM_4("KEY_4"),
    NUM_5("KEY_5"),
    NUM_6("KEY_6"),
    NUM_7("KEY_7"),
    NUM_8("KEY_8"),
    NUM_9("KEY_9"),
    SEARCH("KEY_SEARCH"),
    SUBTITLE("KEY_SUB_TITLE")
}
