package com.timegate.engine.setup

import kotlin.test.Test
import kotlin.test.assertEquals

class SetupTest {
    @Test
    fun `oemOf maps manufacturer names case-insensitively and sub-brands to their parent`() {
        val cases = mapOf(
            "Xiaomi" to Oem.XIAOMI,
            "xiaomi" to Oem.XIAOMI,
            "Redmi" to Oem.XIAOMI,
            "POCO" to Oem.XIAOMI,
            "samsung" to Oem.SAMSUNG,
            "HUAWEI" to Oem.HUAWEI,
            "HONOR" to Oem.HUAWEI,
            "OPPO" to Oem.OPPO,
            "realme" to Oem.OPPO,
            "vivo" to Oem.VIVO,
            "OnePlus" to Oem.ONEPLUS,
            "Google" to Oem.OTHER,
            "" to Oem.OTHER
        )
        for ((manufacturer, expected) in cases) {
            assertEquals(expected, oemOf(manufacturer), "manufacturer '$manufacturer'")
        }
    }

    @Test
    fun `setupChecklist on Android 34 with no OEM and nothing granted lists the steps in order`() {
        val expected = listOf(
            SetupItem(SetupStep.USAGE_ACCESS, Importance.REQUIRED, false),
            SetupItem(SetupStep.ACCESSIBILITY, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.NOTIFICATIONS, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.OVERLAY, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.EXACT_ALARM, Importance.OPTIONAL, false),
            SetupItem(SetupStep.BATTERY, Importance.RECOMMENDED, false)
        )
        assertEquals(expected, setupChecklist(34, Oem.OTHER, emptySet()))
    }

    @Test
    fun `setupChecklist step presence depends on SDK level`() {
        val cases = listOf(
            30 to listOf(SetupStep.USAGE_ACCESS, SetupStep.ACCESSIBILITY, SetupStep.OVERLAY, SetupStep.BATTERY),
            31 to listOf(
                SetupStep.USAGE_ACCESS,
                SetupStep.ACCESSIBILITY,
                SetupStep.OVERLAY,
                SetupStep.EXACT_ALARM,
                SetupStep.BATTERY
            ),
            32 to listOf(
                SetupStep.USAGE_ACCESS,
                SetupStep.ACCESSIBILITY,
                SetupStep.OVERLAY,
                SetupStep.EXACT_ALARM,
                SetupStep.BATTERY
            ),
            33 to listOf(
                SetupStep.USAGE_ACCESS,
                SetupStep.ACCESSIBILITY,
                SetupStep.NOTIFICATIONS,
                SetupStep.OVERLAY,
                SetupStep.EXACT_ALARM,
                SetupStep.BATTERY
            ),
            34 to listOf(
                SetupStep.USAGE_ACCESS,
                SetupStep.ACCESSIBILITY,
                SetupStep.NOTIFICATIONS,
                SetupStep.OVERLAY,
                SetupStep.EXACT_ALARM,
                SetupStep.BATTERY
            )
        )
        for ((sdk, expected) in cases) {
            val actual = setupChecklist(sdk, Oem.OTHER, emptySet()).map { it.step }
            assertEquals(expected, actual, "sdk $sdk")
        }
    }

    @Test
    fun `AUTOSTART is listed only for OEMs other than OTHER`() {
        for (oem in Oem.values()) {
            val steps = setupChecklist(34, oem, emptySet()).map { it.step }
            assertEquals(oem != Oem.OTHER, SetupStep.AUTOSTART in steps, "oem $oem")
        }
    }

    @Test
    fun `OVERLAY is listed only when ACCESSIBILITY is not granted`() {
        val withoutAccessibility = setupChecklist(34, Oem.OTHER, setOf(SetupStep.USAGE_ACCESS)).map { it.step }
        assertEquals(true, SetupStep.OVERLAY in withoutAccessibility)

        val withAccessibility = setupChecklist(34, Oem.OTHER, setOf(SetupStep.USAGE_ACCESS, SetupStep.ACCESSIBILITY))
            .map { it.step }
        assertEquals(false, SetupStep.OVERLAY in withAccessibility)
    }

    @Test
    fun `done is true for granted steps, false otherwise, and null for AUTOSTART`() {
        val granted = setOf(SetupStep.USAGE_ACCESS, SetupStep.BATTERY, SetupStep.AUTOSTART)
        val items = setupChecklist(34, Oem.XIAOMI, granted)
        val expected = listOf(
            SetupItem(SetupStep.USAGE_ACCESS, Importance.REQUIRED, true),
            SetupItem(SetupStep.ACCESSIBILITY, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.NOTIFICATIONS, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.OVERLAY, Importance.RECOMMENDED, false),
            SetupItem(SetupStep.EXACT_ALARM, Importance.OPTIONAL, false),
            SetupItem(SetupStep.BATTERY, Importance.RECOMMENDED, true),
            SetupItem(SetupStep.AUTOSTART, Importance.RECOMMENDED, null)
        )
        assertEquals(expected, items)
    }

    @Test
    fun `setupLevel maps granted steps to NONE, STATS_ONLY, FALLBACK and FULL`() {
        val cases = listOf(
            emptySet<SetupStep>() to SetupLevel.NONE,
            setOf(SetupStep.ACCESSIBILITY) to SetupLevel.NONE,
            setOf(SetupStep.OVERLAY) to SetupLevel.NONE,
            setOf(SetupStep.USAGE_ACCESS) to SetupLevel.STATS_ONLY,
            setOf(SetupStep.USAGE_ACCESS, SetupStep.OVERLAY) to SetupLevel.FALLBACK,
            setOf(SetupStep.USAGE_ACCESS, SetupStep.ACCESSIBILITY) to SetupLevel.FULL,
            setOf(SetupStep.USAGE_ACCESS, SetupStep.ACCESSIBILITY, SetupStep.OVERLAY) to SetupLevel.FULL
        )
        for ((granted, expected) in cases) {
            assertEquals(expected, setupLevel(granted), "granted $granted")
        }
    }
}
