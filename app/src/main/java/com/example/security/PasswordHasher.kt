package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Password hashing for the on-device account store.
 *
 * New hashes are PBKDF2-HMAC-SHA256 with a random per-password salt, stored as
 * `pbkdf2$<iterations>$<salt b64>$<hash b64>`. The iteration count is stored with the hash, so raising
 * [ITERATIONS] later transparently upgrades accounts on their next sign-in.
 *
 * Hashes written by earlier versions (unsalted-per-user SHA-256, 64 hex chars) still verify, and are reported as
 * [Verification.MATCH_UPGRADE] so the caller can re-hash them with the current scheme.
 */
object PasswordHasher {
    const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFIX = "pbkdf2"
    private val random = SecureRandom()

    enum class Verification { NO_MATCH, MATCH, MATCH_UPGRADE }

    fun hash(password: String, iterations: Int = ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val b64 = Base64.getEncoder().withoutPadding()
        return listOf(PREFIX, iterations, b64.encodeToString(salt), b64.encodeToString(derive(password, salt, iterations))).joinToString("$")
    }

    fun verify(password: String, stored: String): Verification {
        if (stored.startsWith("$PREFIX$")) {
            val parts = stored.split('$')
            if (parts.size != 4) return Verification.NO_MATCH
            val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return Verification.NO_MATCH
            val decoder = Base64.getDecoder()
            val salt = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return Verification.NO_MATCH
            val expected = runCatching { decoder.decode(parts[3]) }.getOrNull() ?: return Verification.NO_MATCH
            if (!MessageDigest.isEqual(derive(password, salt, iterations), expected)) return Verification.NO_MATCH
            return if (iterations < ITERATIONS) Verification.MATCH_UPGRADE else Verification.MATCH
        }
        return if (MessageDigest.isEqual(legacy(password).toByteArray(), stored.toByteArray())) Verification.MATCH_UPGRADE
        else Verification.NO_MATCH
    }

    /** A random secret nobody knows, for accounts that authenticate elsewhere (Google) and never use a local password. */
    fun unusablePassword(): String = hash(ByteArray(32).also(random::nextBytes).joinToString("") { "%02x".format(it) })

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)).encoded

    private fun legacy(password: String): String =
        MessageDigest.getInstance("SHA-256").digest("shambahub_ea_v1:$password".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
