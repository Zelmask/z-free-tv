package com.example.freetvremote

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.freetvremote.model.TvApp
import com.example.freetvremote.network.SamsungTvDiscovery
import com.example.freetvremote.network.parseKnownAppResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SamsungDiscoveryInstrumentedTest {

    @Test
    fun discovery_parsesModernSamsungTvJson() {
        val sampleJson = """
            {
              "device": {
                "OS": "Tizen",
                "PowerState": "on",
                "TokenAuthSupport": "true",
                "id": "uuid:1234-5678",
                "ip": "192.168.1.42",
                "modelName": "QN65S90CAFXZA",
                "name": "[TV] Samsung QN90C",
                "type": "Samsung SmartTV",
                "wifiMac": "AA:BB:CC:11:22:33"
              },
              "id": "uuid:1234-5678",
              "isSupport": "{\"remote_available\":\"true\"}"
            }
        """.trimIndent()

        val tv = SamsungTvDiscovery.parseTvInfoJson(sampleJson, "192.168.1.42")
        assertNotNull(tv)
        assertEquals("uuid:1234-5678", tv!!.id)
        assertEquals("Samsung QN90C", tv.name)
        assertEquals("192.168.1.42", tv.ip)
        assertEquals("QN65S90CAFXZA", tv.modelName)
        assertEquals("AA:BB:CC:11:22:33", tv.macAddress)
        assertTrue(tv.useSsl)
        assertEquals("on", tv.powerState)
    }

    @Test
    fun discovery_parsesLegacyNonTokenTvJson() {
        val legacyJson = """
            {
              "device": {
                "TokenAuthSupport": "false",
                "modelName": "UN55KS8000",
                "name": "[TV] Living Room",
                "type": "Samsung SmartTV"
              }
            }
        """.trimIndent()

        val tv = SamsungTvDiscovery.parseTvInfoJson(legacyJson, "192.168.1.88")
        assertNotNull(tv)
        assertEquals("Living Room", tv!!.name)
        assertEquals("192.168.1.88", tv.ip)
        assertFalse(tv.useSsl)
    }

    @Test
    fun appFallback_parsesInstalledApplicationDetails() {
        val app = parseKnownAppResponse(
            TvApp("3201907018807", "Netflix"),
            """{"name":"Netflix","app_type":2,"running":true}"""
        )

        assertEquals(TvApp("3201907018807", "Netflix", appType = 2, isRunning = true), app)
    }

    @Test
    fun appFallback_ignoresMalformedApplicationDetails() {
        assertNull(parseKnownAppResponse(TvApp("unknown", "Unknown"), "not-json"))
    }
}
