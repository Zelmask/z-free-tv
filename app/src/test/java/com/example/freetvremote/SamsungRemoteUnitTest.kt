package com.example.freetvremote

import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.AppLanguage
import com.example.freetvremote.model.compareReleaseVersions
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.model.TvApp
import com.example.freetvremote.network.applyTvAppStatus
import com.example.freetvremote.network.SamsungTvDiscovery
import com.example.freetvremote.network.WakeOnLan
import com.example.freetvremote.network.isValidIpv4Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungRemoteUnitTest {

    @Test
    fun appLanguage_recognizesSupportedLocalesAndDefaultsUnsupportedLocalesToSystem() {
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromLanguageTags("fr-FR"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en-US"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("de-DE"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(""))
    }

    @Test
    fun releaseVersionComparison_handlesNumericComponentsAndInvalidTags() {
        assertEquals(1, compareReleaseVersions("1.0.2", "1.0.1"))
        assertEquals(0, compareReleaseVersions("v1.0", "1.0.0"))
        assertEquals(-1, compareReleaseVersions("1.0", "1.0.1"))
        assertNull(compareReleaseVersions("release-1.0", "1.0"))
    }

    @Test
    fun wakeOnLan_validatesMacFormats() {
        assertTrue(WakeOnLan.isValidMac("AA:BB:CC:DD:EE:FF"))
        assertTrue(WakeOnLan.isValidMac("aa-bb-cc-dd-ee-ff"))
        assertFalse(WakeOnLan.isValidMac(""))
        assertFalse(WakeOnLan.isValidMac("AA:BB:CC:DD:EE"))
        assertFalse(WakeOnLan.isValidMac("ZZ:BB:CC:DD:EE:FF"))
    }

    @Test
    fun samsungTv_displayModelFallback() {
        val withModel = SamsungTv(
            id = "tv1",
            name = "Living Room",
            ip = "192.168.1.42",
            modelName = "QN65S90CAFXZA"
        )
        val withoutModel = SamsungTv(
            id = "tv2",
            name = "Bedroom",
            ip = "192.168.1.43"
        )
        assertEquals("QN65S90CAFXZA", withModel.displayModel)
        assertEquals("Samsung Smart TV", withoutModel.displayModel)
    }

    @Test
    fun appStatus_failedRefreshClearsPreviouslyKnownState() {
        val previouslyVisible = TvApp(
            appId = "netflix",
            name = "Netflix",
            isRunning = true,
            isVisible = true
        )

        assertEquals(
            previouslyVisible.copy(isRunning = null, isVisible = null),
            applyTvAppStatus(previouslyVisible, null)
        )
    }

    @Test
    fun discovery_extractsIpFromSsdpLocation() {
        val ssdp = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            LOCATION: http://192.168.50.19:9197/dmr
            ST: urn:samsung.com:device:RemoteControlReceiver:1
        """.trimIndent()

        assertEquals("192.168.50.19", SamsungTvDiscovery.extractIpFromLocation(ssdp))
        assertNull(SamsungTvDiscovery.extractIpFromLocation("HTTP/1.1 200 OK\r\nST: ssdp:all"))
    }

    @Test
    fun discovery_unescapesHtmlEntitiesInTvName() {
        assertEquals("65\" Mini LED", SamsungTvDiscovery.unescapeHtmlEntities("65&quot; Mini LED"))
        assertEquals("Living & Dining", SamsungTvDiscovery.unescapeHtmlEntities("Living &amp; Dining"))
    }

    @Test
    fun samsungKeys_haveExpectedCodes() {
        assertEquals("KEY_POWER", SamsungKey.POWER.code)
        assertEquals("KEY_RETURN", SamsungKey.BACK.code)
        assertEquals("KEY_VOLUP", SamsungKey.VOL_UP.code)
        assertEquals("KEY_HOME", SamsungKey.HOME.code)
    }

    @Test
    fun manualTvAddress_requiresFourNumericOctetsInRange() {
        assertTrue(isValidIpv4Address("192.168.1.50"))
        assertFalse(isValidIpv4Address(""))
        assertFalse(isValidIpv4Address("192.168.1"))
        assertFalse(isValidIpv4Address("192.168.1.256"))
        assertFalse(isValidIpv4Address("example.local"))
    }
}
