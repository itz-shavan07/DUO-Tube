package com.edureminder.quicktube.core.common

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Vault PIN hashing and brute-force backoff helpers.
 * New PINs are stored as "pbkdf2:<iterations>:<saltHex>:<hashHex>".
 * Legacy "sha256:<salt>:<hash>" and plain-digit values remain readable for seamless one-time migration on unlock.
 */
object PinHash {
    private const val PBKDF2_PREFIX = "pbkdf2:"
    private const val LEGACY_SHA256_PREFIX = "sha256:"
    const val DEFAULT_ITERATIONS = 100_000
    private const val DERIVED_KEY_LEN = 32
    private const val MAX_PBKDF2_ITERATIONS = 1_000_000
    private const val MIN_PBKDF2_ITERATIONS = 10_000

    fun hash(pin: String, salt: String = newSalt(), iterations: Int = DEFAULT_ITERATIONS): String {
        val safeIterations = iterations.coerceIn(MIN_PBKDF2_ITERATIONS, MAX_PBKDF2_ITERATIONS)
        val saltBytes = hexToBytes(salt)
        val derived = pbkdf2HmacSha256(pin.toByteArray(Charsets.UTF_8), saltBytes, safeIterations, DERIVED_KEY_LEN)
        return "$PBKDF2_PREFIX$safeIterations:$salt:${bytesToHex(derived)}"
    }

    /** True when [pin] matches [stored]. Uses constant-time comparison for all formats. */
    fun matches(pin: String, stored: String?): Boolean {
        if (stored.isNullOrEmpty()) return false
        return when {
            isStrongHash(stored) -> {
                val parts = stored.removePrefix(PBKDF2_PREFIX).split(':', limit = 3)
                if (parts.size != 3) return false
                val iterations = parts[0].toIntOrNull() ?: return false
                if (iterations !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) return false
                val saltBytes = runCatching { hexToBytes(parts[1]) }.getOrNull() ?: return false
                val expected = parts[2].lowercase()
                val actual = bytesToHex(pbkdf2HmacSha256(pin.toByteArray(Charsets.UTF_8), saltBytes, iterations, DERIVED_KEY_LEN))
                MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))
            }
            stored.startsWith(LEGACY_SHA256_PREFIX) -> {
                val (salt, hash) = stored.removePrefix(LEGACY_SHA256_PREFIX).split(':', limit = 2).takeIf { it.size == 2 } ?: return false
                MessageDigest.isEqual(legacyDigest(salt, pin).toByteArray(Charsets.UTF_8), hash.lowercase().toByteArray(Charsets.UTF_8))
            }
            else -> MessageDigest.isEqual(pin.toByteArray(Charsets.UTF_8), stored.toByteArray(Charsets.UTF_8))
        }
    }

    /** True if [stored] uses the current PBKDF2-HMAC-SHA256 format. */
    fun isStrongHash(stored: String): Boolean = stored.startsWith(PBKDF2_PREFIX)

    /** True if [stored] is hashed in either current or legacy format. */
    fun isHashed(stored: String): Boolean = isStrongHash(stored) || stored.startsWith(LEGACY_SHA256_PREFIX)

    /**
     * Exponential cooldown duration (in ms) after [failedAttempts] consecutive wrong PIN entries.
     * Allows 4 tries freely; 5th locks for 30 s, 6th for 60 s, 7th for 120 s, up to 15 min max.
     */
    fun lockoutDurationMs(failedAttempts: Int): Long {
        if (failedAttempts < 5) return 0L
        val step = (failedAttempts - 5).coerceAtMost(5)
        return (30_000L shl step).coerceAtMost(15 * 60_000L)
    }

    private fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.let(::bytesToHex)

    private fun legacyDigest(salt: String, pin: String): String {
        var bytes = (salt + pin).toByteArray(Charsets.UTF_8)
        repeat(5000) { bytes = MessageDigest.getInstance("SHA-256").digest(bytes) }
        return bytesToHex(bytes)
    }

    /** Pure-JVM RFC 2898 PBKDF2-HMAC-SHA256 so Android API 24+ and Desktop JVM behave identically. */
    private fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, iterations: Int, dkLen: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(password, "HmacSHA256"))
        }
        val hLen = mac.macLength
        val blocks = (dkLen + hLen - 1) / hLen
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
        return out.copyOf(dkLen)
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
            val hi = hex[i * 2].digitToInt(16)
            val lo = hex[i * 2 + 1].digitToInt(16)
            ((hi shl 4) or lo).toByte()
        }
    }

    /** Generates a 16-character grouped recovery key (e.g. ABCD-EFGH-JKLM-NPQR) using SecureRandom. */
    fun generateRecoveryKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return (0 until 16).map { alphabet[rnd.nextInt(alphabet.length)] }
            .chunked(4) { it.joinToString("") }
            .joinToString("-")
    }

    /** Strips dashes/spaces and uppercases a recovery key for constant comparison. */
    fun normalizeRecoveryKey(raw: String): String =
        raw.replace("-", "").replace(" ", "").trim().uppercase()

    /** Trims and lowercases a security question answer before hashing or matching. */
    fun normalizeAnswer(raw: String): String = raw.trim().lowercase()

    private const val HEX = "0123456789abcdef"
}
