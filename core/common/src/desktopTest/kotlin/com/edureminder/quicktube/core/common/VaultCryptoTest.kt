package com.edureminder.quicktube.core.common

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator

class VaultCryptoTest {
    private fun newKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun encryptsAndDecryptsBytesRoundTrip() {
        val key = newKey()
        val plain = "private video payload bytes".toByteArray(Charsets.UTF_8)
        val encrypted = VaultCrypto.encryptBytes(plain, key)
        assertTrue(VaultCrypto.isEncryptedBytes(encrypted))
        assertFalse(VaultCrypto.isEncryptedBytes(plain))
        assertArrayEquals(plain, VaultCrypto.decryptBytes(encrypted, key))
    }

    @Test(expected = AEADBadTagException::class)
    fun rejectsWrongKey() {
        val encrypted = VaultCrypto.encryptBytes("secret".toByteArray(), newKey())
        VaultCrypto.decryptBytes(encrypted, newKey())
    }

    @Test(expected = AEADBadTagException::class)
    fun rejectsModifiedCiphertext() {
        val key = newKey()
        val encrypted = VaultCrypto.encryptBytes("secret".toByteArray(), key)
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        VaultCrypto.decryptBytes(encrypted, key)
    }
}
