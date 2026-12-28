package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultHelpersTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun pinIsHashedAndChecked() {
        val stored = PinHash.hash("1234", iterations = 10_000)
        assertTrue(PinHash.isHashed(stored))
        assertTrue(PinHash.isStrongHash(stored))
        assertFalse(stored.contains("1234"))
        assertTrue(PinHash.matches("1234", stored))
        assertFalse(PinHash.matches("4321", stored))
        // Two saves of the same PIN differ (salt).
        assertTrue(PinHash.hash("1234", iterations = 10_000) != stored)
        // Old plain PINs still work until they're converted.
        assertTrue(PinHash.matches("1234", "1234"))
        assertFalse(PinHash.isStrongHash("1234"))
        assertFalse(PinHash.matches("1234", null))
        // Legacy sha256:<salt>:<hash> format stays readable for migration.
        val salt = "0123456789abcdef0123456789abcdef"
        var bytes = (salt + "9876").toByteArray(Charsets.UTF_8)
        repeat(5000) { bytes = java.security.MessageDigest.getInstance("SHA-256").digest(bytes) }
        val legacy = "sha256:$salt:" + bytes.joinToString("") { "%02x".format(it) }
        assertTrue(PinHash.isHashed(legacy))
        assertFalse(PinHash.isStrongHash(legacy))
        assertTrue(PinHash.matches("9876", legacy))
        assertFalse(PinHash.matches("0000", legacy))
    }

    @Test
    fun lockoutBackoffGrowsAndCaps() {
        assertEquals(0L, PinHash.lockoutDurationMs(0))
        assertEquals(0L, PinHash.lockoutDurationMs(4))
        assertEquals(30_000L, PinHash.lockoutDurationMs(5))
        assertEquals(60_000L, PinHash.lockoutDurationMs(6))
        assertEquals(120_000L, PinHash.lockoutDurationMs(7))
        assertEquals(15 * 60_000L, PinHash.lockoutDurationMs(20))
    }

    @Test
    fun everyTempFileOfADownloadIsFound() {
        val dir = tmp.newFolder("dl")
        val parts = tmp.newFolder("parts")
        val path = "${dir.path}/Song.mp4"
        val made = listOf("$path.part", "$path.part.idx", "$path.part.chunks", "$path.part.merging", "$path.audio.part", "$path.audio.part.chunks")
            .map { java.io.File(it).apply { writeText("x") } } +
            listOf(java.io.File(parts, "task-7.video"), java.io.File(parts, "task-7.audio")).onEach { it.writeText("x") }
        val other = java.io.File(parts, "task-70.video").apply { writeText("x") }
        PartFiles.delete(path, 7, parts)
        assertTrue(made.none { it.exists() })
        assertTrue(other.exists())
        assertEquals(1, parts.listFiles()!!.size)
    }

    @Test
    fun recoveryHelpersNormalizeAndVerify() {
        val key = PinHash.generateRecoveryKey()
        assertEquals(19, key.length)
        assertTrue(key.matches(Regex("[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}")))
        val hashedKey = PinHash.hash(PinHash.normalizeRecoveryKey(key), iterations = 10_000)
        assertTrue(PinHash.matches(PinHash.normalizeRecoveryKey(key.lowercase().replace("-", " ")), hashedKey))
        assertFalse(PinHash.matches(PinHash.normalizeRecoveryKey("AAAA-BBBB-CCCC-DDDD"), hashedKey))

        val hashedAnswer = PinHash.hash(PinHash.normalizeAnswer("  Blue Sky "), iterations = 10_000)
        assertTrue(PinHash.matches(PinHash.normalizeAnswer("blue sky"), hashedAnswer))
        assertFalse(PinHash.matches(PinHash.normalizeAnswer("red sky"), hashedAnswer))
    }
}
