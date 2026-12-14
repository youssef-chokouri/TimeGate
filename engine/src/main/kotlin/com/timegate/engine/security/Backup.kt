package com.timegate.engine.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val MIN_LENGTH = 8
private const val SALT_BYTES = 16
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128

// Marks the format, so another file is refused before any slow key derivation.
private val MAGIC = "TGB1".toByteArray()

/** At least 8 characters. */
fun isValidPassphrase(passphrase: String): Boolean = passphrase.length >= MIN_LENGTH

/** AES-GCM with a key derived from [passphrase]. Random salt and nonce, so each result differs. */
fun encrypt(text: String, passphrase: String): ByteArray {
    val random = SecureRandom()
    val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
    val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
    return MAGIC + salt + nonce + cipher(Cipher.ENCRYPT_MODE, passphrase, salt, nonce).doFinal(text.toByteArray())
}

/** Null for a wrong passphrase, or data that is damaged, changed or not made by [encrypt]. */
fun decrypt(data: ByteArray, passphrase: String): String? {
    val header = MAGIC.size + SALT_BYTES + NONCE_BYTES
    if (data.size < header + TAG_BITS / Byte.SIZE_BITS || !data.copyOf(MAGIC.size).contentEquals(MAGIC)) return null
    val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
    val nonce = data.copyOfRange(MAGIC.size + SALT_BYTES, header)
    return try {
        cipher(Cipher.DECRYPT_MODE, passphrase, salt, nonce)
            .doFinal(data, header, data.size - header)
            .decodeToString()
    } catch (ignored: GeneralSecurityException) {
        null
    }
}

private fun cipher(mode: Int, passphrase: String, salt: ByteArray, nonce: ByteArray): Cipher =
    Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(derive(passphrase, salt), "AES"), GCMParameterSpec(TAG_BITS, nonce))
    }
