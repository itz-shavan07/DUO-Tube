package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class BackupCryptoTest {
    @Test
    fun encryptsAndDecryptsRoundTrip() {
        val plain = """{"app":"DUO","playlists":[{"name":"Favorites"}]}"""
        val encrypted = BackupCrypto.encrypt(plain, "strong-passphrase", iterations = 10_000)
        assertTrue(BackupCrypto.isEncrypted(encrypted))
        assertFalse(encrypted.contains("Favorites"))
        assertEquals(plain, BackupCrypto.decrypt(encrypted, "strong-passphrase"))
    }

    @Test(expected = AEADBadTagException::class)
    fun rejectsWrongPassphrase() {
        val encrypted = BackupCrypto.encrypt("secret data", "correct-pass", iterations = 10_000)
        BackupCrypto.decrypt(encrypted, "wrong-pass!!")
    }

    @Test(expected = AEADBadTagException::class)
    fun rejectsTamperedHeaderOrCiphertext() {
        val encrypted = BackupCrypto.encrypt("secret data", "correct-pass", iterations = 10_000)
        val parts = encrypted.split('|').toMutableList()
        parts[1] = "10001" // tamper AAD-bound iteration count
        BackupCrypto.decrypt(parts.joinToString("|"), "correct-pass")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsShortPassphrase() {
        BackupCrypto.encrypt("data", "123", iterations = 10_000)
    }
}
