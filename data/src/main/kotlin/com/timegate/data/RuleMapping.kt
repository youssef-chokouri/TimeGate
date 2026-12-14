package com.timegate.data

import com.timegate.data.db.AppRuleEntity
import com.timegate.data.db.GateEntity
import com.timegate.data.db.RuleWithGates
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.daysFromMask
import com.timegate.engine.model.toMask
import java.time.Duration

/** Stored in `pending_json` when the waiting change is the removal of the rule. */
internal const val REMOVE = "remove"

private const val FIELDS = 5

internal fun RuleWithGates.toModel() = AppRule(
    packageName = rule.packageName,
    dailyLimit = rule.dailyLimitMs?.let(Duration::ofMillis),
    openGateCap = rule.openGateCapMs?.let(Duration::ofMillis),
    warnBefore = Duration.ofMillis(rule.warnBeforeMs),
    extraTimeEnabled = rule.extraTimeEnabled,
    gates = gates.map { Gate(it.id, GateType.valueOf(it.type), it.startMin, it.endMin, daysFromMask(it.daysMask)) }
)

internal fun AppRule.toEntity(id: Long, updatedAt: Long) = AppRuleEntity(
    id = id,
    packageName = packageName,
    dailyLimitMs = dailyLimit?.toMillis(),
    openGateCapMs = openGateCap?.toMillis(),
    warnBeforeMs = warnBefore.toMillis(),
    extraTimeEnabled = extraTimeEnabled,
    enabled = true,
    pendingJson = null,
    pendingEffectiveAt = null,
    updatedAt = updatedAt
)

internal fun AppRule.gateEntities() = gates.map {
    GateEntity(
        ruleId = 0,
        type = it.type.name,
        startMin = it.startMin,
        endMin = it.endMin,
        daysMask = it.days.toMask(),
        label = null
    )
}

/** `limit|cap|warn|extra|TYPE,start,end,days;...`, empty for no limit or cap. */
internal fun AppRule.encode(): String = listOf(
    dailyLimit?.toMillis() ?: "",
    openGateCap?.toMillis() ?: "",
    warnBefore.toMillis(),
    extraTimeEnabled,
    gates.joinToString(";") { "${it.type.name},${it.startMin},${it.endMin},${it.days.toMask()}" }
).joinToString("|")

@Suppress("DestructuringDeclarationWithTooManyEntries")
internal fun decodeRule(packageName: String, text: String): AppRule {
    val fields = text.split('|', limit = FIELDS)
    val (limit, cap, warn, extra, gates) = fields
    return AppRule(
        packageName = packageName,
        dailyLimit = limit.toLongOrNull()?.let(Duration::ofMillis),
        openGateCap = cap.toLongOrNull()?.let(Duration::ofMillis),
        warnBefore = Duration.ofMillis(warn.toLong()),
        extraTimeEnabled = extra.toBoolean(),
        gates = gates.split(';').filter { it.isNotEmpty() }.mapIndexed { index, gate ->
            val (type, start, end, days) = gate.split(',')
            Gate(index + 1L, GateType.valueOf(type), start.toInt(), end.toInt(), daysFromMask(days.toInt()))
        }
    )
}
