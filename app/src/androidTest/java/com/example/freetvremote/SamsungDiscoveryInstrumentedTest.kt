package com.example.freetvremote

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.freetvremote.model.TvApp
import com.example.freetvremote.network.SamsungRemoteControlEvent
import com.example.freetvremote.network.SamsungTvDiscovery
import com.example.freetvremote.network.TvAppStatus
import com.example.freetvremote.network.parseInstalledAppsResponse
import com.example.freetvremote.network.parseRemoteControlEvent
import com.example.freetvremote.network.createMobileBffRequest
import com.example.freetvremote.network.parseMobileBffAppsResponse
import com.example.freetvremote.network.parseKnownAppResponse
import com.example.freetvremote.network.parseTvAppStatus
import org.json.JSONObject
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
    fun appList_parsesOnlyAppsReturnedByTv() {
        val apps = parseInstalledAppsResponse(
            """{"event":"ed.installedApp.get","data":{"data":[
                {"appId":"netflix","name":"Netflix","app_type":2,"is_running":1},
                {"appId":"music","name":"Music","is_running":false},
                {"appId":"unknown-state","name":"Unknown state"},
                {"appId":"invalid","name":""}
            ]}}"""
        )

        assertEquals(
            listOf(
                TvApp("music", "Music"),
                TvApp("netflix", "Netflix"),
                TvApp("unknown-state", "Unknown state")
            ),
            apps
        )
    }

    @Test
    fun appStatus_parsesRunningAndForegroundSeparately() {
        assertEquals(
            TvAppStatus(isRunning = true, isVisible = false),
            parseTvAppStatus("apple-tv", """{"id":"apple-tv","running":true,"visible":false}""")
        )
        assertEquals(
            TvAppStatus(isRunning = false, isVisible = true),
            parseTvAppStatus("youtube", """{"id":"youtube","running":0,"visible":"1"}""")
        )
    }

    @Test
    fun appStatus_rejectsMalformedOrMismatchedDetails() {
        assertNull(parseTvAppStatus("apple-tv", "not-json"))
        assertNull(parseTvAppStatus("apple-tv", """{"id":"different-app","running":true}"""))
    }

    @Test
    fun appFallback_acceptsOnlyVerifiedInstalledAppDetails() {
        val candidate = TvApp("apple-tv", "Catalog name")
        val installed = parseKnownAppResponse(
            candidate,
            """{"id":"apple-tv","name":"Apple TV","running":true,"visible":false}"""
        )

        assertEquals(
            candidate.copy(name = "Apple TV", isRunning = true, isVisible = false),
            installed
        )
        assertNull(parseKnownAppResponse(candidate, """{"id":"other","name":"Apple TV"}"""))
        assertNull(parseKnownAppResponse(candidate, """{"id":"apple-tv","name":"Apple TV"}"""))
    }

    @Test
    fun appList_returnsNullWhenTvDoesNotReturnAnAppList() {
        assertNull(parseInstalledAppsResponse("not-json"))
        assertNull(parseInstalledAppsResponse("""{"data":{}}"""))
    }

    @Test
    fun remoteControl_parsesConnectionAndLegacyAppEvents() {
        assertEquals(
            SamsungRemoteControlEvent.Connected("tv-token"),
            parseRemoteControlEvent(
                """{"event":"ms.channel.connect","data":{"token":"tv-token"}}"""
            )
        )
        assertEquals(
            SamsungRemoteControlEvent.InstalledApps(listOf(TvApp("netflix", "Netflix"))),
            parseRemoteControlEvent(
                """{"event":"ed.installedApp.get","data":{"data":[{"appId":"netflix","name":"Netflix"}]}}"""
            )
        )
        assertEquals(
            SamsungRemoteControlEvent.Unauthorized,
            parseRemoteControlEvent("""{"event":"ms.channel.unauthorized"}""")
        )
        assertNull(parseRemoteControlEvent("""{"event":"unrelated.event"}"""))
    }

    @Test
    fun mobileBff_parsesLauncherTilesAndRetainsLaunchIds() {
        val apps = parseMobileBffAppsResponse(
            """{"event":"/sec/tv/appdata/mobilebff","data":"{\"version\":\"0.2\",\"id\":\"get.apptiles\",\"seqId\":\"1\",\"response\":[{\"appId\":\"d/webapp@3201907018807\",\"title\":\"Netflix\"},{\"appId\":\"s/livetv@TVPLUS\",\"title\":\"Samsung TV Plus\"}] }"}"""
        )

        assertEquals(
            listOf(
                TvApp("3201907018807", "Netflix", launchTileId = "d/webapp@3201907018807"),
                TvApp("s/livetv@TVPLUS", "Samsung TV Plus", launchTileId = "s/livetv@TVPLUS")
            ),
            apps
        )
        assertEquals("3201907018807", apps?.first()?.statusAppId)
        assertNull(apps?.last()?.statusAppId)
    }

    @Test
    fun mobileBff_ignoresMalformedOrUnrelatedResponses() {
        assertNull(parseMobileBffAppsResponse("not-json"))
        assertNull(
            parseMobileBffAppsResponse(
                """{"event":"/sec/tv/appdata/mobilebff","data":"{\"id\":\"get.extsources\",\"response\":[]}"}"""
            )
        )
    }

    @Test
    fun mobileBff_buildsTheExpectedRequestEnvelope() {
        val payload = createMobileBffRequest(
            request = "get.apptiles",
            sequenceId = "7"
        )
        val params = payload.getJSONObject("params")
        val data = JSONObject(params.getString("data"))

        assertEquals("ms.channel.emit", payload.getString("method"))
        assertEquals("/sec/tv/appdata/mobilebff", params.getString("event"))
        assertEquals("host", params.getString("to"))
        assertEquals("get.apptiles", data.getString("id"))
        assertEquals("7", data.getString("seqId"))
        assertEquals(0, data.getJSONObject("params").length())
    }
}
