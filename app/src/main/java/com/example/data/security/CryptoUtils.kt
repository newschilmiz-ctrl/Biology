package com.example.data.security

import android.net.Uri
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.random.Random

object CryptoUtils {

    private const val PBKDF2_PREFIX = "pbkdf2_sha256"
    private const val DEFAULT_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun normalizeEmail(rawEmail: String): String = rawEmail.trim().lowercase()

    fun emailHash(rawEmail: String): String {
        val clean = normalizeEmail(rawEmail)
        return sha256Hex("yn_email_v1|$clean")
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.toHexString()
    }

    fun createPbkdf2PasswordHash(
        password: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = salt.toHexString()
        val derived = derivePbkdf2(password, salt, iterations)
        return "$PBKDF2_PREFIX$$iterations$$saltHex$${derived.toHexString()}"
    }

    fun verifyPbkdf2Password(password: String, storedHash: String): Boolean {
        val trimmed = storedHash.trim()
        if (trimmed.isEmpty()) return false
        val parts = trimmed.split("$")
        if (parts.size != 4 || parts[0] != PBKDF2_PREFIX) return false

        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations <= 0 || iterations > 1_000_000) return false

        val saltHex = parts[2]
        val expectedHex = parts[3].lowercase()
        val saltBytes = hexToBytes(saltHex) ?: return false

        val actualHex = derivePbkdf2(password, saltBytes, iterations).toHexString().lowercase()
        return constantTimeEquals(actualHex, expectedHex)
    }

    private fun derivePbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        val aBytes = a.toByteArray(Charsets.UTF_8)
        val bBytes = b.toByteArray(Charsets.UTF_8)
        var diff = aBytes.size xor bBytes.size
        val len = minOf(aBytes.size, bBytes.size)
        for (i in 0 until len) {
            diff = diff or (aBytes[i].toInt() xor bBytes[i].toInt())
        }
        return diff == 0
    }

    fun safeHttpUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        return if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
            value
        } else {
            null
        }
    }

    fun sanitizeFirebaseKey(raw: String): String {
        return raw.trim()
            .replace(Regex("[.#$\\[\\]/\\s]+"), "_")
            .trim('_')
            .ifEmpty { "key" }
    }

    fun <T> seededShuffle(items: List<T>, seedKey: String): List<T> {
        if (items.size <= 1) return items
        val seedBytes = MessageDigest.getInstance("SHA-256").digest(seedKey.toByteArray(Charsets.UTF_8))
        var seed = 0L
        for (i in 0 until 8) {
            seed = (seed shl 8) or (seedBytes[i].toLong() and 0xFFL)
        }
        val rng = Random(seed)
        val mutable = items.toMutableList()
        for (i in mutable.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = mutable[i]
            mutable[i] = mutable[j]
            mutable[j] = tmp
        }
        return mutable
    }

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return null
        return runCatching {
            ByteArray(clean.length / 2) { idx ->
                clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
