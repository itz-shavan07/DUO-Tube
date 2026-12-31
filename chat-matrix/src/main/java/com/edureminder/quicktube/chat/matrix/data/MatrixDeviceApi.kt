package com.edureminder.quicktube.chat.matrix.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Official Matrix Client-Server API (`/_matrix/client/v3/devices`) helper.
 * Used because `org.matrix.rustcomponents:sdk-android:26.11.17` does not expose a direct
 * device-list binding on `EncryptionInterface`.
 *
 * Security invariants:
 * - Strictly HTTPS homeserver URLs (validated by [MatrixValidation.validateHomeserver]).
 * - Access token is kept strictly in memory for the single request and never logged.
 */
class MatrixDeviceApi(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
) {
    suspend fun listDevices(
        homeserver: String,
        accessToken: String,
        currentDeviceId: String,
    ): List<MatrixDeviceInfo> = withContext(Dispatchers.IO) {
        val base = MatrixValidation.validateHomeserver(homeserver)
        require(accessToken.isNotBlank()) { "Session token is unavailable." }
        val request = Request.Builder()
            .url("$base/_matrix/client/v3/devices")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Could not load devices (HTTP ${response.code}).")
            }
            val body = response.body.string()
            parseDeviceListJson(body, currentDeviceId)
        }
    }

    suspend fun renameDevice(
        homeserver: String,
        accessToken: String,
        deviceId: String,
        newDisplayName: String,
    ) = withContext(Dispatchers.IO) {
        val base = MatrixValidation.validateHomeserver(homeserver)
        require(accessToken.isNotBlank()) { "Session token is unavailable." }
        require(MatrixValidation.isValidDeviceId(deviceId)) { "Invalid device ID." }
        val trimmedName = newDisplayName.trim().take(128)
        require(trimmedName.isNotEmpty()) { "Enter a device name." }
        val encoded = URLEncoder.encode(deviceId, Charsets.UTF_8.name())
        val payload = JSONObject().put("display_name", trimmedName).toString()
        val request = Request.Builder()
            .url("$base/_matrix/client/v3/devices/$encoded")
            .header("Authorization", "Bearer $accessToken")
            .put(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Could not rename device (HTTP ${response.code}).")
            }
        }
    }

    suspend fun deleteDevice(
        homeserver: String,
        accessToken: String,
        deviceId: String,
    ) = withContext(Dispatchers.IO) {
        val base = MatrixValidation.validateHomeserver(homeserver)
        require(accessToken.isNotBlank()) { "Session token is unavailable." }
        require(MatrixValidation.isValidDeviceId(deviceId)) { "Invalid device ID." }
        val encoded = URLEncoder.encode(deviceId, Charsets.UTF_8.name())
        val request = Request.Builder()
            .url("$base/_matrix/client/v3/devices/$encoded")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        http.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> Unit
                response.code == 401 -> throw IllegalStateException(
                    "Your homeserver requires interactive password confirmation to remove this device. Manage it in your homeserver account settings.",
                )
                else -> throw IllegalStateException("Could not remove device (HTTP ${response.code}).")
            }
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /** Parses a Matrix `/v3/devices` JSON response cleanly (pure helper for unit tests). */
        internal fun parseDeviceListJson(json: String, currentDeviceId: String): List<MatrixDeviceInfo> {
            val root = JSONObject(json)
            val arr = root.optJSONArray("devices") ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("device_id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("display_name").ifBlank { id }
                    val lastSeenIp = obj.optString("last_seen_ip").takeIf { it.isNotBlank() && it != "null" }
                    val lastSeenTs = obj.optLong("last_seen_ts", 0L).takeIf { it > 0L }
                    add(
                        MatrixDeviceInfo(
                            deviceId = id,
                            displayName = name,
                            lastSeenIp = lastSeenIp,
                            lastSeenTs = lastSeenTs,
                            isCurrent = id == currentDeviceId,
                        ),
                    )
                }
            }.sortedWith(compareByDescending<MatrixDeviceInfo> { it.isCurrent }.thenByDescending { it.lastSeenTs ?: 0L })
        }
    }
}
