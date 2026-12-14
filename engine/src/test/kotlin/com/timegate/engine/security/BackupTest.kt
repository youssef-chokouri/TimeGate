package com.timegate.engine.security

import java.nio.charset.StandardCharsets
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupTest {
    private val passphrase = "correct horse"
    private val text = "Diary: café, 日本語, 🙂 \"quoted\"\nline two"

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean =
        (0..haystack.size - needle.size).any { start -> needle.indices.all { haystack[start + it] == needle[it] } }

    @Test
    fun `isValidPassphrase needs at least 8 characters`() {
        listOf("", "1234567", "ééééééé").forEach { assertFalse(isValidPassphrase(it), it) }
        listOf("12345678", "ééééééééé", "correct horse battery").forEach { assertTrue(isValidPassphrase(it), it) }
    }

    @Test
    fun `decrypt gives back the text for ASCII, non-ASCII and large text`() {
        listOf(text, "", "a", "x".repeat(200_000)).forEach {
            assertEquals(it, decrypt(encrypt(it, passphrase), passphrase))
        }
    }

    @Test
    fun `two encryptions of the same text differ`() {
        assertFalse(encrypt(text, passphrase).contentEquals(encrypt(text, passphrase)))
    }

    @Test
    fun `ciphertext does not contain the plaintext`() {
        val data = encrypt(text, passphrase)
        assertFalse(containsBytes(data, text.toByteArray(StandardCharsets.UTF_8)))
        assertFalse(containsBytes(data, "Diary".toByteArray(StandardCharsets.UTF_8)))
    }

    @Test
    fun `decrypt returns null for a wrong passphrase`() {
        val data = encrypt(text, passphrase)
        listOf("correct horsf", "correct horse ", "", "CORRECT HORSE").forEach {
            assertNull(decrypt(data, it), it)
        }
    }

    @Test
    fun `decrypt returns null when any single byte is changed`() {
        val data = encrypt("short", passphrase)
        data.indices.forEach { index ->
            val changed = data.copyOf().also { it[index] = (it[index].toInt() xor 0x01).toByte() }
            assertNull(decrypt(changed, passphrase), "byte $index")
        }
    }

    @Test
    fun `decrypt returns null for truncated, extended, empty, garbage or random input`() {
        val data = encrypt(text, passphrase)
        listOf(0, 1, data.size / 2, data.size - 1).forEach {
            assertNull(decrypt(data.copyOf(it), passphrase), "length $it")
        }
        assertNull(decrypt(data + byteArrayOf(0), passphrase))
        assertNull(decrypt(ByteArray(0), passphrase))
        assertNull(decrypt("garbage".toByteArray(StandardCharsets.UTF_8), passphrase))
        assertNull(decrypt(Random(42).nextBytes(data.size), passphrase))
    }
}
