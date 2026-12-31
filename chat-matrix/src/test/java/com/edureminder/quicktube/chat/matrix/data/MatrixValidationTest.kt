package com.edureminder.quicktube.chat.matrix.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixValidationTest {
    @Test
    fun acceptsValidHttpsHomeserversAndNormalizes() {
        assertEquals("https://matrix.org", MatrixValidation.validateHomeserver("https://MATRIX.ORG/"))
        assertEquals("https://chat.example.com:8448/matrix", MatrixValidation.validateHomeserver("  https://chat.example.com:8448/matrix/  "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttpHomeserver() {
        MatrixValidation.validateHomeserver("http://matrix.org")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserinfoInHomeserver() {
        MatrixValidation.validateHomeserver("https://user:pass@matrix.org")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsQueryOrFragmentInHomeserver() {
        MatrixValidation.validateHomeserver("https://matrix.org?debug=1")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWhitespaceInHomeserver() {
        MatrixValidation.validateHomeserver("https://matrix.org/bad path")
    }

    @Test
    fun validatesRoomIdsAndAliases() {
        assertEquals("!abc123:matrix.org", MatrixValidation.validateRoomIdOrAlias("!abc123:matrix.org"))
        assertEquals("#duo:matrix.org", MatrixValidation.validateRoomIdOrAlias("  #duo:matrix.org "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidRoomId() {
        MatrixValidation.validateRoomIdOrAlias("not-a-room")
    }

    @Test
    fun validatesDeviceIds() {
        assertTrue(MatrixValidation.isValidDeviceId("ABCDEF1234"))
        assertFalse(MatrixValidation.isValidDeviceId("../evil"))
        assertFalse(MatrixValidation.isValidDeviceId(""))
    }

    @Test
    fun classifiesMimeTypesProperly() {
        assertEquals(MatrixMediaKind.IMAGE, MatrixValidation.classifyMediaKind("image/jpeg"))
        assertEquals(MatrixMediaKind.IMAGE, MatrixValidation.classifyMediaKind("image/png; charset=binary"))
        assertEquals(MatrixMediaKind.VIDEO, MatrixValidation.classifyMediaKind("video/mp4"))
        assertEquals(MatrixMediaKind.AUDIO, MatrixValidation.classifyMediaKind("audio/ogg; codecs=opus"))
        assertEquals(MatrixMediaKind.FILE, MatrixValidation.classifyMediaKind("application/pdf"))
        assertEquals(MatrixMediaKind.FILE, MatrixValidation.classifyMediaKind(null))
    }

    @Test
    fun sanitizesFilenamesWithoutPathTraversal() {
        assertEquals("photo_1.png", MatrixValidation.sanitizeFilename("../../secret/photo 1.png"))
        assertEquals("attachment", MatrixValidation.sanitizeFilename("///"))
    }

    @Test
    fun validatesAttachmentSizeBounds() {
        MatrixValidation.validateAttachmentSize(1024L)
        assertEquals("1.0 KB", MatrixValidation.formatFileSize(1024L))
        assertEquals("2.0 MB", MatrixValidation.formatFileSize(2L * 1024L * 1024L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyAttachment() {
        MatrixValidation.validateAttachmentSize(0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedAttachment() {
        MatrixValidation.validateAttachmentSize(MatrixValidation.MAX_ATTACHMENT_BYTES + 1L)
    }

    @Test
    fun redactsSensitiveValuesInErrors() {
        val redacted = MatrixValidation.sanitizeErrorMessage(
            "Auth failed access_token=syt_secret123 password=myPass token syt_abcDEF.123",
            "Fallback",
        )
        assertFalse(redacted.contains("syt_secret123"))
        assertFalse(redacted.contains("myPass"))
        assertFalse(redacted.contains("syt_abcDEF.123"))
    }

    @Test
    fun redactsJsonQuotedSecretsBearerTokensAndJwts() {
        val jwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturePart123"
        val jsonError = """{"access_token":"top_secret_tok","refresh_token":"ref_secret_9","openid_token":"oid_secret","password":"my spaced pass","recovery_key":"EsTc 1234"}"""
        val redactedJson = MatrixValidation.sanitizeErrorMessage(jsonError, "Fallback")
        assertFalse(redactedJson.contains("top_secret_tok"))
        assertFalse(redactedJson.contains("ref_secret_9"))
        assertFalse(redactedJson.contains("oid_secret"))
        assertFalse(redactedJson.contains("my spaced pass"))
        assertFalse(redactedJson.contains("EsTc 1234"))

        val bearerError = "Header Authorization: Bearer super_opaque_bearer_token failed with $jwt"
        val redactedBearer = MatrixValidation.sanitizeErrorMessage(bearerError, "Fallback")
        assertFalse(redactedBearer.contains("super_opaque_bearer_token"))
        assertFalse(redactedBearer.contains("signaturePart123"))
    }

    @Test
    fun validatesHttpsPushGatewayEndpoints() {
        assertTrue(MatrixValidation.isValidHttpsEndpoint("https://push.example.com/_matrix/push/v1/notify"))
        assertFalse(MatrixValidation.isValidHttpsEndpoint("http://push.example.com/_matrix/push/v1/notify"))
        assertFalse(MatrixValidation.isValidHttpsEndpoint("https://u:p@push.example.com"))
    }

    @Test
    fun checksExactMatrixOrgHostsOnly() {
        assertTrue(MatrixValidation.isMatrixOrgServer("https://matrix.org"))
        assertTrue(MatrixValidation.isMatrixOrgServer("https://MATRIX-CLIENT.MATRIX.ORG/"))
        assertFalse(MatrixValidation.isMatrixOrgServer("https://matrix.org.evil.example"))
        assertFalse(MatrixValidation.isMatrixOrgServer("https://fake-matrix.org"))
        assertFalse(MatrixValidation.isMatrixOrgServer("http://matrix.org"))
        assertFalse(MatrixValidation.isMatrixOrgServer("https://"))
    }

    @Test
    fun normalizesLoginAndInfersHomeserver() {
        assertEquals("@alice:matrix.org", MatrixValidation.normalizeLoginUsername("  @alice:matrix.org  "))
        assertEquals("https://chat.example.org", MatrixValidation.inferHomeserverFromMatrixId("@alice:chat.example.org"))
        assertEquals(null, MatrixValidation.inferHomeserverFromMatrixId("alice"))
        assertEquals("https://account.matrix.org/register", MatrixValidation.registrationUrlForHomeserver("https://matrix.org"))
        assertEquals("https://app.element.io/#/register", MatrixValidation.registrationUrlForHomeserver("https://matrix.org.evil.example"))
        assertEquals("https://app.element.io/#/register", MatrixValidation.registrationUrlForHomeserver("https://chat.example.org"))
        assertTrue(MatrixValidation.friendlyLoginError("M_FORBIDDEN: Invalid username or password", "https://matrix.org").contains("account.matrix.org"))
        assertFalse(MatrixValidation.friendlyLoginError("M_FORBIDDEN: Invalid username or password", "https://matrix.org.evil.example").contains("account.matrix.org"))
        assertTrue(MatrixValidation.friendlyLoginError("HTTP 429 too many requests").contains("wait", ignoreCase = true))
    }

    @Test
    fun mapsTlsAndVerifierErrorsWithoutLeakingPanics() {
        val verifierMsg = MatrixValidation.friendlyLoginError("Expect rustls-platform-verifier to be initialized")
        assertFalse(verifierMsg.contains("rustls", ignoreCase = true))
        assertTrue(verifierMsg.contains("Secure connection", ignoreCase = true))

        val certMsg = MatrixValidation.friendlyLoginError("SSL certificate verify failed: CRL unavailable")
        assertTrue(certMsg.contains("TLS", ignoreCase = true))
        assertFalse(certMsg.contains("CRL"))

        // Arbitrary numbers containing 403/429 must not falsely map to forbidden/rate-limit.
        val nonStatus403 = MatrixValidation.friendlyLoginError("request_id=140399 internal error")
        assertFalse(nonStatus403.contains("Incorrect username", ignoreCase = true))
        assertFalse(nonStatus403.contains("140399"))

        val nonStatus429 = MatrixValidation.friendlyLoginError("port=84291 failed")
        assertFalse(nonStatus429.contains("Too many attempts", ignoreCase = true))
        assertFalse(nonStatus429.contains("84291"))

        // Raw Rust panics must never leak through the fallback branch.
        val panicMsg = MatrixValidation.friendlyLoginError(
            "thread 'tokio-runtime-worker' panicked at crates/matrix-sdk/src/lib.rs:42:9: unwrap() on None",
        )
        assertFalse(panicMsg.contains("tokio", ignoreCase = true))
        assertFalse(panicMsg.contains("panicked", ignoreCase = true))
        assertFalse(panicMsg.contains("lib.rs"))
    }
}
