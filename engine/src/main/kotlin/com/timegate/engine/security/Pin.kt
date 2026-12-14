package com.timegate.engine.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val ITERATIONS = 120_000
private const val SALT_BYTES = 16
private const val HASH_BITS = 256
private val LENGTH = 4..8

/** 4 to 8 digits. */
fun isValidPin(pin: String): Boolean = pin.length in LENGTH && pin.all { it in '0'..'9' }

/** A salted slow hash, safe to store. Each call uses a new random salt. */
fun hashPin(pin: String): String {
    val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
    val encoder = Base64.getEncoder()
    return encoder.encodeToString(salt) + ":" + encoder.encodeToString(derive(pin, salt))
}

/** False for a wrong PIN or a damaged [stored] value. */
fun verifyPin(pin: String, stored: String): Boolean {
    val parts = stored.split(':').map(::decode)
    val salt = parts.getOrNull(0)
    val expected = parts.getOrNull(1)
    return parts.size == 2 &&
        salt != null &&
        salt.isNotEmpty() &&
        expected != null &&
        isValidPin(pin) &&
        MessageDigest.isEqual(expected, derive(pin, salt))
}

private fun decode(text: String): ByteArray? = try {
    Base64.getDecoder().decode(text)
} catch (ignored: IllegalArgumentException) {
    null
}

internal fun derive(pin: String, salt: ByteArray): ByteArray = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, HASH_BITS))
    .encoded
