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
    fun validatesHttpsPushGatewayEndpoints() {
        assertTrue(MatrixValidation.isValidHttpsEndpoint("https://push.example.com/_matrix/push/v1/notify"))
        assertFalse(MatrixValidation.isValidHttpsEndpoint("http://push.example.com/_matrix/push/v1/notify"))
        assertFalse(MatrixValidation.isValidHttpsEndpoint("https://u:p@push.example.com"))
    }

    @Test
    fun normalizesLoginAndInfersHomeserver() {
        assertEquals("@alice:matrix.org", MatrixValidation.normalizeLoginUsername("  @alice:matrix.org  "))
        assertEquals("https://chat.example.org", MatrixValidation.inferHomeserverFromMatrixId("@alice:chat.example.org"))
        assertEquals(null, MatrixValidation.inferHomeserverFromMatrixId("alice"))
        assertEquals("https://account.matrix.org/register", MatrixValidation.registrationUrlForHomeserver("https://matrix.org"))
        assertEquals("https://app.element.io/#/register", MatrixValidation.registrationUrlForHomeserver("https://chat.example.org"))
        assertTrue(MatrixValidation.friendlyLoginError("M_FORBIDDEN: Invalid username or password", "https://matrix.org").contains("account.matrix.org"))
        assertTrue(MatrixValidation.friendlyLoginError("HTTP 429 too many requests").contains("wait", ignoreCase = true))
    }
}
