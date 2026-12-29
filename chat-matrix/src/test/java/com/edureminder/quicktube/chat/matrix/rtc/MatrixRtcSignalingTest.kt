package com.edureminder.quicktube.chat.matrix.rtc

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixRtcSignalingTest {
    @Test
    fun validatesHttpsServiceUrlsAndWssMediaUrls() {
        assertEquals(
            "https://livekit-jwt.call.matrix.org",
            MatrixRtcSignaling.validateHttpsServiceUrl("https://LIVEKIT-JWT.call.matrix.org/"),
        )
        assertEquals(
            "wss://livekit.call.matrix.org",
            MatrixRtcSignaling.validateWssUrl("wss://livekit.call.matrix.org"),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttpServiceUrl() {
        MatrixRtcSignaling.validateHttpsServiceUrl("http://livekit-jwt.call.matrix.org")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsQueryInServiceUrl() {
        MatrixRtcSignaling.validateHttpsServiceUrl("https://livekit-jwt.call.matrix.org?evil=1")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnencryptedWsMediaUrl() {
        MatrixRtcSignaling.validateWssUrl("ws://livekit.call.matrix.org")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserinfoInWssUrl() {
        MatrixRtcSignaling.validateWssUrl("wss://user:pass@livekit.call.matrix.org")
    }

    @Test
    fun parsesWellKnownLiveKitFocusUrl() {
        val json = """
            {
              "m.homeserver": { "base_url": "https://matrix-client.matrix.org" },
              "org.matrix.msc4143.rtc_foci": [
                { "type": "livekit", "livekit_service_url": "https://livekit-jwt.call.matrix.org" }
              ]
            }
        """.trimIndent()
        assertEquals("https://livekit-jwt.call.matrix.org", MatrixRtcSignaling.parseWellKnownLiveKitUrl(json))
        assertNull(MatrixRtcSignaling.parseWellKnownLiveKitUrl("""{"org.matrix.msc4143.rtc_foci":[{"type":"livekit","livekit_service_url":"http://insecure.test"}]}"""))
    }

    @Test
    fun buildsAndParsesSfuRequestAndResponse() {
        val payload = JSONObject(
            MatrixRtcSignaling.buildSfuRequestJson(
                roomId = "!abc:matrix.org",
                deviceId = "DEV123",
                accessToken = "oid_token",
                tokenType = "Bearer",
                matrixServerName = "matrix.org",
                expiresInSeconds = 3600L,
            ),
        )
        assertEquals("!abc:matrix.org", payload.getString("room"))
        assertEquals("DEV123", payload.getString("device_id"))
        assertEquals("matrix.org", payload.getJSONObject("openid_token").getString("matrix_server_name"))

        val creds = MatrixRtcSignaling.parseSfuResponseJson(
            """{"url":"wss://livekit.call.matrix.org","jwt":"header.payload.sig"}""",
        )
        assertEquals("wss://livekit.call.matrix.org", creds.url)
        assertEquals("header.payload.sig", creds.jwt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyJwtInSfuResponse() {
        MatrixRtcSignaling.parseSfuResponseJson("""{"url":"wss://livekit.call.matrix.org","jwt":" "}""")
    }

    @Test
    fun buildsValidMsc3401JoinAndLeavePayloads() {
        val join = JSONObject(
            MatrixRtcSignaling.buildCallMemberStateJson(
                deviceId = "DEV123",
                serviceUrl = "https://livekit-jwt.call.matrix.org",
                createdTsMs = 1700000000000L,
                expiresMs = 14400000L,
            ),
        )
        assertEquals("m.call", join.getString("application"))
        assertEquals("m.room", join.getString("scope"))
        assertEquals("DEV123", join.getString("device_id"))
        assertEquals("livekit", join.getJSONObject("focus_active").getString("type"))
        assertNotNull(join.getJSONArray("foci_preferred").getJSONObject(0).getString("livekit_service_url"))
        assertEquals("{}", MatrixRtcSignaling.buildCallLeaveStateJson())
    }

    @Test
    fun formatsCallDurationProperly() {
        assertEquals("00:00", MatrixRtcSignaling.formatCallDuration(0))
        assertEquals("01:05", MatrixRtcSignaling.formatCallDuration(65))
        assertEquals("1:02:03", MatrixRtcSignaling.formatCallDuration(3723))
        assertTrue(MatrixRtcSignaling.formatCallDuration(-5) == "00:00")
    }
}
