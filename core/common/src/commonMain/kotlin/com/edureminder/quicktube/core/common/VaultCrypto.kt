package com.edureminder.quicktube.core.common

import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Authenticated AES-256-GCM encryption/decryption engine for Vault files at rest.
 * File format: `[7 bytes "DUOVLT1"][1 byte version=1][12 bytes random IV][ciphertext + 16-byte GCM tag]`.
 * Header bytes are bound as GCM AAD to detect any tampering or truncation.
 */
object VaultCrypto {
    private val MAGIC = "DUOVLT1".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    private const val IV_BYTES = 12
    private const val HEADER_BYTES = 7 + 1 + IV_BYTES
    private const val GCM_TAG_BITS = 128

    fun isEncryptedHeader(prefix: ByteArray): Boolean =
        prefix.size >= MAGIC.size + 1 &&
            prefix.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) &&
            prefix[MAGIC.size] == VERSION

    fun isEncryptedBytes(data: ByteArray): Boolean =
        data.size >= HEADER_BYTES + 16 && isEncryptedHeader(data)

    fun encryptBytes(plain: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val header = buildHeader(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            updateAAD(header)
        }
        val encrypted = cipher.doFinal(plain)
        return ByteArray(header.size + encrypted.size).also { out ->
            System.arraycopy(header, 0, out, 0, header.size)
            System.arraycopy(encrypted, 0, out, header.size, encrypted.size)
        }
    }

    fun decryptBytes(payload: ByteArray, key: SecretKey): ByteArray {
        require(isEncryptedBytes(payload)) { "Not a valid DUO encrypted Vault payload" }
        val header = payload.copyOfRange(0, HEADER_BYTES)
        val iv = payload.copyOfRange(MAGIC.size + 1, HEADER_BYTES)
        val ciphertext = payload.copyOfRange(HEADER_BYTES, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            updateAAD(header)
        }
        return cipher.doFinal(ciphertext)
    }

    fun encryptFile(source: File, destination: File, key: SecretKey) {
        val encrypted = encryptBytes(source.readBytes(), key)
        destination.parentFile?.mkdirs()
        destination.writeBytes(encrypted)
    }

    fun decryptFile(source: File, destination: File, key: SecretKey) {
        val decrypted = decryptBytes(source.readBytes(), key)
        destination.parentFile?.mkdirs()
        destination.writeBytes(decrypted)
    }

    private fun buildHeader(iv: ByteArray): ByteArray = ByteArray(HEADER_BYTES).also { h ->
        System.arraycopy(MAGIC, 0, h, 0, MAGIC.size)
        h[MAGIC.size] = VERSION
        System.arraycopy(iv, 0, h, MAGIC.size + 1, IV_BYTES)
    }
}
