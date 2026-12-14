package com.timegate.engine.setup

private const val ANDROID_12 = 31
private const val ANDROID_13 = 33

/** Something the user sets up outside the app. */
enum class SetupStep { USAGE_ACCESS, ACCESSIBILITY, NOTIFICATIONS, OVERLAY, EXACT_ALARM, BATTERY, AUTOSTART }

enum class Importance { REQUIRED, RECOMMENDED, OPTIONAL }

/** [done] is null when Android gives no way to check it. */
data class SetupItem(val step: SetupStep, val importance: Importance, val done: Boolean?)

/** What TimeGate can do with what is granted. */
enum class SetupLevel {
    /** No usage access: nothing works. */
    NONE,

    /** Statistics and warnings, no blocking. */
    STATS_ONLY,

    /** Blocking with about one second delay (no accessibility service). */
    FALLBACK,

    /** Instant blocking. */
    FULL
}

/** Phone makers that stop background apps and need their own instructions. */
enum class Oem { XIAOMI, SAMSUNG, HUAWEI, OPPO, VIVO, ONEPLUS, OTHER }

/** From `Build.MANUFACTURER`; Redmi and Poco are Xiaomi, Honor is Huawei, Realme is Oppo. */
fun oemOf(manufacturer: String): Oem = when (manufacturer.lowercase()) {
    "xiaomi", "redmi", "poco" -> Oem.XIAOMI
    "samsung" -> Oem.SAMSUNG
    "huawei", "honor" -> Oem.HUAWEI
    "oppo", "realme" -> Oem.OPPO
    "vivo" -> Oem.VIVO
    "oneplus" -> Oem.ONEPLUS
    else -> Oem.OTHER
}

/** The steps to show on this phone, most important first. [granted] holds the steps verified as done. */
fun setupChecklist(sdk: Int, oem: Oem, granted: Set<SetupStep>): List<SetupItem> =
    SetupStep.entries.mapNotNull { step ->
        val applies = when (step) {
            SetupStep.NOTIFICATIONS -> sdk >= ANDROID_13
            SetupStep.OVERLAY -> SetupStep.ACCESSIBILITY !in granted
            SetupStep.EXACT_ALARM -> sdk >= ANDROID_12
            SetupStep.AUTOSTART -> oem != Oem.OTHER
            else -> true
        }
        val importance = when (step) {
            SetupStep.USAGE_ACCESS -> Importance.REQUIRED
            SetupStep.EXACT_ALARM -> Importance.OPTIONAL
            else -> Importance.RECOMMENDED
        }
        val done = if (step == SetupStep.AUTOSTART) null else step in granted
        SetupItem(step, importance, done).takeIf { applies }
    }

fun setupLevel(granted: Set<SetupStep>): SetupLevel = when {
    SetupStep.USAGE_ACCESS !in granted -> SetupLevel.NONE
    SetupStep.ACCESSIBILITY in granted -> SetupLevel.FULL
    SetupStep.OVERLAY in granted -> SetupLevel.FALLBACK
    else -> SetupLevel.STATS_ONLY
}
