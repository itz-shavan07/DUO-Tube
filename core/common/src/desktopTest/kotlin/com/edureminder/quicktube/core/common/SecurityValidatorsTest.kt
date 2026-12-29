package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class SecurityValidatorsTest {
    @Test
    fun trustedUpdateUrlsAndRedirects() {
        assertTrue(SecurityValidators.isTrustedUpdateUrl("https://github.com/itz-shavan07/DUO-Tube/releases/download/v1.0.0/DUO-v1.0.0.apk"))
        assertFalse(SecurityValidators.isTrustedUpdateUrl("http://github.com/itz-shavan07/DUO-Tube/releases/download/v1.0.0/DUO-v1.0.0.apk"))
        assertFalse(SecurityValidators.isTrustedUpdateUrl("https://evil.example/itz-shavan07/DUO-Tube/releases/download/v1.0.0/DUO.apk"))
        assertFalse(SecurityValidators.isTrustedUpdateUrl("https://user@github.com/itz-shavan07/DUO-Tube/releases/download/v1.0.0/DUO.apk"))

        assertTrue(SecurityValidators.isAllowedUpdateRedirect("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(SecurityValidators.isAllowedUpdateRedirect("https://release-assets.githubusercontent.com/asset"))
        assertFalse(SecurityValidators.isAllowedUpdateRedirect("http://objects.githubusercontent.com/asset"))
        assertFalse(SecurityValidators.isAllowedUpdateRedirect("https://evil.example/asset.apk"))
    }

    @Test
    fun sha256ValidationMatchesConstantTime() {
        val digest = MessageDigest.getInstance("SHA-256").digest("duo-tube".toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertTrue(SecurityValidators.isValidSha256Hex(digest))
        assertTrue(SecurityValidators.matchesSha256(digest, digest.uppercase()))
        assertFalse(SecurityValidators.matchesSha256(digest, "0".repeat(64)))
        assertFalse(SecurityValidators.isValidSha256Hex("not-a-hash"))
    }

    @Test
    fun mediaUriAllowListRespectsCallerTrust() {
        assertTrue(SecurityValidators.isAllowedMediaUri("file:///storage/emulated/0/Download/DUO/video.mp4", trustedCaller = true))
        assertTrue(SecurityValidators.isAllowedMediaUri("content://media/external/video/media/1", trustedCaller = true))
        assertTrue(SecurityValidators.isAllowedMediaUri("qtaudio://stream?url=https%3A%2F%2Fyoutube.com%2Fwatch%3Fv%3Dabc", trustedCaller = true))
        assertFalse(SecurityValidators.isAllowedMediaUri("qtaudio://stream?url=https%3A%2F%2Fyoutube.com%2Fwatch%3Fv%3Dabc", trustedCaller = false))
        assertTrue(SecurityValidators.isAllowedMediaUri("https://cdn.example/video.mp4", trustedCaller = false))
        assertFalse(SecurityValidators.isAllowedMediaUri("file:///data/data/com.savan5685k.duo/files/vault/secret.mp4", trustedCaller = false))
        assertFalse(SecurityValidators.isAllowedMediaUri("content://com.savan5685k.duo.files/secret", trustedCaller = false))
        assertFalse(SecurityValidators.isAllowedMediaUri("javascript:alert(1)", trustedCaller = true))
    }

    @Test
    fun extractorUrlRejectsOptionsAndBadSchemes() {
        assertTrue(SecurityValidators.isSafeExtractorUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(SecurityValidators.isSafeExtractorUrl("--exec=whoami"))
        assertFalse(SecurityValidators.isSafeExtractorUrl("file:///etc/passwd"))
        assertNull(SecurityValidators.safeHttpUrl("https://user:pass@example.com/a"))
        assertEquals("https://example.com/video.mp4", SecurityValidators.safeHttpUrl(" https://example.com/video.mp4 "))
    }

    @Test
    fun appLockRespectsPinAndBackgroundTimeout() {
        assertFalse(SecurityValidators.shouldLockOnResume(enabled = false, hasPin = true, backgroundedAtMs = 0L, timeoutSec = 0, nowMs = 10_000L))
        assertFalse(SecurityValidators.shouldLockOnResume(enabled = true, hasPin = false, backgroundedAtMs = 0L, timeoutSec = 0, nowMs = 10_000L))
        assertTrue(SecurityValidators.shouldLockOnResume(enabled = true, hasPin = true, backgroundedAtMs = 0L, timeoutSec = 60, nowMs = 10_000L))
        assertTrue(SecurityValidators.shouldLockOnResume(enabled = true, hasPin = true, backgroundedAtMs = 1_000L, timeoutSec = 0, nowMs = 1_000L))
        assertFalse(SecurityValidators.shouldLockOnResume(enabled = true, hasPin = true, backgroundedAtMs = 1_000L, timeoutSec = 60, nowMs = 30_000L))
        assertTrue(SecurityValidators.shouldLockOnResume(enabled = true, hasPin = true, backgroundedAtMs = 1_000L, timeoutSec = 60, nowMs = 61_000L))
    }
}
