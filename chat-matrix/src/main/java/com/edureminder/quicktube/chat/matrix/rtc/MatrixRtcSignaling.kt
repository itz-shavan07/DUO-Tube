package com.edureminder.quicktube.chat.matrix.rtc

import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Verified LiveKit SFU endpoint & short-lived access token returned by a MatrixRTC JWT service. */
data class LiveKitCredentials(
    val url: String,
    val jwt: String,
)

/**
 * Pure MatrixRTC (MSC4143 / MSC4195 / MSC3401) signaling helper.
 *
 * Security invariants:
 * - Strictly requires HTTPS on `livekit_service_url` with no userinfo, query, fragment, or whitespace.
 * - Strictly requires WSS (`wss://`) on the returned LiveKit SFU URL.
 * - Never follows HTTP redirects when sending a Matrix OpenID token.
 * - Never logs OpenID tokens or LiveKit JWTs.
 */
class MatrixRtcSignaling(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
) {
    /** Fetches LiveKit WebRTC credentials from an `lk-jwt-service` endpoint using a Matrix OpenID token. */
    suspend fun requestLiveKitCredentials(
        serviceUrl: String,
        roomId: String,
        deviceId: String,
        openIdAccessToken: String,
        openIdTokenType: String,
        matrixServerName: String,
        expiresInSeconds: Long,
    ): LiveKitCredentials = withContext(Dispatchers.IO) {
        val base = validateHttpsServiceUrl(serviceUrl)
        require(roomId.isNotBlank()) { "Room ID is required for calling." }
        require(deviceId.isNotBlank()) { "Device ID is required for calling." }
        require(openIdAccessToken.isNotBlank()) { "Matrix OpenID token is unavailable." }

        val body = buildSfuRequestJson(
            roomId = roomId,
            deviceId = deviceId,
            accessToken = openIdAccessToken,
            tokenType = openIdTokenType.ifBlank { "Bearer" },
            matrixServerName = matrixServerName,
            expiresInSeconds = expiresInSeconds,
        )
        val request = Request.Builder()
            .url("$base/sfu/get")
            .header("Accept", "application/json")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        http.newCall(request).execute().use { response ->
            val responseBody = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    parseErrorMessage(responseBody, "Call server rejected the request (HTTP ${response.code})."),
                )
            }
            parseSfuResponseJson(responseBody)
        }
    }

    /** Discovers a LiveKit JWT service URL from `https://<serverName>/.well-known/matrix/client`. */
    suspend fun discoverWellKnownLiveKitServiceUrl(serverName: String): String? = withContext(Dispatchers.IO) {
        val cleanHost = serverName.trim().lowercase(Locale.ROOT)
        if (cleanHost.isEmpty() || CONTROL_CHAR_REGEX.containsMatchIn(cleanHost) || cleanHost.contains('/') || cleanHost.contains('@')) {
            return@withContext null
        }
        val request = Request.Builder()
            .url("https://$cleanHost/.well-known/matrix/client")
            .header("Accept", "application/json")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                parseWellKnownLiveKitUrl(response.body.string())
            }
        }.getOrNull()
    }

    companion object {
        const val EVENT_CALL_MEMBER = "org.matrix.msc3401.call.member"
        const val DEFAULT_CALL_EXPIRES_MS = 4L * 60L * 60L * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val CONTROL_CHAR_REGEX = Regex("""[\u0000-\u001F\u007F\s]""")

        /** Validates an `lk-jwt-service` URL strictly over HTTPS without query/fragment/userinfo. */
        fun validateHttpsServiceUrl(raw: String): String =
            MatrixValidation.validateHomeserver(raw)

        /** Validates a LiveKit SFU WebSocket URL strictly over `wss://` without userinfo or control chars. */
        fun validateWssUrl(raw: String): String {
            val trimmed = raw.trim()
            require(trimmed.isNotEmpty()) { "Call server returned an empty media URL." }
            require(!CONTROL_CHAR_REGEX.containsMatchIn(trimmed)) {
                "Call server returned an invalid media URL."
            }
            val uri = try {
                URI(trimmed)
            } catch (_: Exception) {
                throw IllegalArgumentException("Call server returned an invalid media URL.")
            }
            require(uri.scheme?.equals("wss", ignoreCase = true) == true) {
                "Call server must use encrypted WSS (wss://) media transport."
            }
            require(!uri.host.isNullOrBlank()) { "Call server returned an invalid media host." }
            require(uri.rawUserInfo == null) { "Call server media URL must not embed credentials." }
            return trimmed
        }

        /** Parses `org.matrix.msc4143.rtc_foci` from a `.well-known/matrix/client` JSON document. */
        fun parseWellKnownLiveKitUrl(json: String): String? = runCatching {
            val root = JSONObject(json)
            val foci = root.optJSONArray("org.matrix.msc4143.rtc_foci") ?: return null
            for (i in 0 until foci.length()) {
                val entry = foci.optJSONObject(i) ?: continue
                if (entry.optString("type").equals("livekit", ignoreCase = true)) {
                    val candidate = entry.optString("livekit_service_url").trim()
                    if (candidate.isNotEmpty()) {
                        return validateHttpsServiceUrl(candidate)
                    }
                }
            }
            null
        }.getOrNull()

        /** Builds the `/sfu/get` JSON payload expected by `lk-jwt-service` (MSC4195 compatible). */
        fun buildSfuRequestJson(
            roomId: String,
            deviceId: String,
            accessToken: String,
            tokenType: String,
            matrixServerName: String,
            expiresInSeconds: Long,
        ): String = JSONObject()
            .put("room", roomId)
            .put("device_id", deviceId)
            .put(
                "openid_token",
                JSONObject()
                    .put("access_token", accessToken)
                    .put("token_type", tokenType.ifBlank { "Bearer" })
                    .put("matrix_server_name", matrixServerName)
                    .put("expires_in", expiresInSeconds.coerceAtLeast(1L)),
            )
            .toString()

        /** Parses and validates `{ "url": "wss://...", "jwt": "..." }` from `/sfu/get`. */
        fun parseSfuResponseJson(json: String): LiveKitCredentials {
            val root = JSONObject(json)
            val url = validateWssUrl(root.optString("url"))
            val jwt = root.optString("jwt").trim()
            require(jwt.isNotEmpty()) { "Call server did not return an access token." }
            return LiveKitCredentials(url = url, jwt = jwt)
        }

        /** Extracts a safe, non-sensitive error message from a Matrix/JWT JSON error body. */
        fun parseErrorMessage(json: String, fallback: String): String = runCatching {
            val msg = JSONObject(json).optString("error").trim()
            if (msg.isNotEmpty()) MatrixValidation.sanitizeErrorMessage(msg, fallback) else fallback
        }.getOrDefault(fallback)

        /** Builds an MSC3401 `org.matrix.msc3401.call.member` join state event payload. */
        fun buildCallMemberStateJson(
            deviceId: String,
            serviceUrl: String,
            createdTsMs: Long = System.currentTimeMillis(),
            expiresMs: Long = DEFAULT_CALL_EXPIRES_MS,
        ): String {
            val focus = JSONObject()
                .put("type", "livekit")
                .put("livekit_service_url", validateHttpsServiceUrl(serviceUrl))
            return JSONObject()
                .put("application", "m.call")
                .put("call_id", "")
                .put("scope", "m.room")
                .put("device_id", deviceId)
                .put("created_ts", createdTsMs)
                .put("expires", expiresMs)
                .put("focus_active", JSONObject().put("type", "livekit").put("focus_selection", "oldest_membership"))
                .put("foci_preferred", JSONArray().put(focus))
                .toString()
        }

        /** Builds an empty MSC3401 leave state event payload. */
        fun buildCallLeaveStateJson(): String = "{}"

        /** Formats call duration seconds as `mm:ss` (or `h:mm:ss` for long calls). */
        fun formatCallDuration(durationSeconds: Long): String {
            val safe = durationSeconds.coerceAtLeast(0L)
            val hours = safe / 3600L
            val minutes = (safe % 3600L) / 60L
            val seconds = safe % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }
}
