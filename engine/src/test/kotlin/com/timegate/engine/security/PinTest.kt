package com.timegate.engine.security

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PinTest {
    @Test
    fun `isValidPin accepts only 4 to 8 ASCII digits`() {
        val valid = listOf("1234", "12345", "12345678")
        val invalid = listOf(
            "",
            "123",
            "123456789",
            "12a4",
            " 1234",
            "1234 ",
            "-1234",
            "+1234",
            "١٢٣٤" // Arabic-Indic digits are not ASCII
        )
        valid.forEach { assertTrue(isValidPin(it), it) }
        invalid.forEach { assertFalse(isValidPin(it), it) }
    }

    @Test
    fun `hashPin of the same pin differs on each call and never contains the pin`() {
        val first = hashPin("1234")
        val second = hashPin("1234")
        assertNotEquals(first, second)
        assertFalse(first.contains("1234"))
        assertFalse(second.contains("1234"))
    }

    @Test
    fun `verifyPin accepts the right pin and rejects a wrong one`() {
        val stored = hashPin("1234")
        assertTrue(verifyPin("1234", stored))
        assertFalse(verifyPin("1235", stored))
        assertFalse(verifyPin("12345", stored))
    }

    @Test
    fun `verifyPin is false for a damaged stored value and does not throw`() {
        val damaged = listOf("", "garbage", "a:b", "::::", hashPin("1234").take(10))
        damaged.forEach { assertFalse(verifyPin("1234", it), it) }
    }
}
