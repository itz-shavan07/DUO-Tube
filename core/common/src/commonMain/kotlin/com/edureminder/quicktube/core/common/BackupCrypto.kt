package com.edureminder.quicktube.core.common

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-based AES-256-GCM encryption for `.duobak` backup files.
 * Wire format: `DUOBAK1|<iterations>|<saltHex>|<ivHex>|<base64(ciphertext+tag)>`
 * The prefix header is authenticated as GCM AAD so tampering with KDF parameters or IV is rejected.
 */
object BackupCrypto {
    private const val MAGIC = "DUOBAK1"
    const val DEFAULT_ITERATIONS = 100_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val MIN_PASSPHRASE_LENGTH = 6

    fun isEncrypted(payload: String): Boolean = payload.trimStart().startsWith("$MAGIC|")

    fun encrypt(plainText: String, passphrase: String, iterations: Int = DEFAULT_ITERATIONS): String {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) { "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters" }
        val safeIterations = iterations.coerceIn(MIN_ITERATIONS, MAX_ITERATIONS)
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(rng::nextBytes)
        val iv = ByteArray(IV_BYTES).also(rng::nextBytes)
        val key = deriveKey(passphrase.toByteArray(Charsets.UTF_8), salt, safeIterations)
        val header = "$MAGIC|$safeIterations|${bytesToHex(salt)}|${bytesToHex(iv)}"
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            updateAAD(header.toByteArray(Charsets.UTF_8))
        }
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return "$header|${Base64.getEncoder().encodeToString(ciphertext)}"
    }

    fun decrypt(payload: String, passphrase: String): String {
        val trimmed = payload.trim()
        val parts = trimmed.split('|', limit = 5)
        require(parts.size == 5 && parts[0] == MAGIC) { "Invalid encrypted DUO backup format" }
        val iterations = parts[1].toIntOrNull() ?: throw IllegalArgumentException("Invalid KDF iterations")
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "KDF iterations out of allowed range" }
        val salt = hexToBytes(parts[2])
        val iv = hexToBytes(parts[3])
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES) { "Invalid salt or IV length" }
        val ciphertext = Base64.getDecoder().decode(parts[4])
        val header = parts.subList(0, 4).joinToString("|")
        val key = deriveKey(passphrase.toByteArray(Charsets.UTF_8), salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            updateAAD(header.toByteArray(Charsets.UTF_8))
        }
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }

    private fun deriveKey(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(password, "HmacSHA256"))
        }
        val hLen = mac.macLength
        val blocks = (KEY_BYTES + hLen - 1) / hLen
        val out = ByteArray(blocks * hLen)
        val blockIndex = ByteArray(4)
        for (i in 1..blocks) {
            blockIndex[0] = (i ushr 24).toByte()
            blockIndex[1] = (i ushr 16).toByte()
            blockIndex[2] = (i ushr 8).toByte()
            blockIndex[3] = i.toByte()
            mac.reset()
            mac.update(salt)
            mac.update(blockIndex)
            var u = mac.doFinal()
            val t = u.copyOf()
            repeat(iterations - 1) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
            }
            System.arraycopy(t, 0, out, (i - 1) * hLen, hLen)
        }
        return out.copyOf(KEY_BYTES)
    }

    private fun bytesToHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        bytes.forEach { b ->
            val v = b.toInt() and 0xFF
            append(HEX[v ushr 4])
            append(HEX[v and 0x0F])
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        return ByteArray(hex.length / 2) { i ->
            ((hex[i * 2].digitToInt(16) shl 4) or hex[i * 2 + 1].digitToInt(16)).toByte()
        }
    }

    private const val HEX = "0123456789abcdef"
}
