package com.timegate.data

import com.timegate.data.db.MonitoredAppEntity
import com.timegate.data.db.RuleWithGates
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.decision.isLoosening
import com.timegate.engine.decision.looseningEffectiveAt
import com.timegate.engine.model.AppRule
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A rule as the user sees it. [rule] is what is enforced now; [pendingFrom] is set when a looser version
 * is waiting (strict mode), [pending] being that version, or null when the rule will be removed.
 */
data class StoredRule(
    val label: String,
    val rule: AppRule,
    val pendingFrom: Instant? = null,
    val pending: AppRule? = null
)

class RuleRepository(private val database: TimeGateDatabase) {
    private val dao = database.ruleDao()

    fun rules(): Flow<List<StoredRule>> = dao.rules().map { rows -> rows.map { it.toStored() } }

    suspend fun rule(packageName: String): StoredRule? = dao.rule(packageName)?.toStored()

    /**
     * Saves a new or changed rule. In [strict] mode a change that loosens an existing rule waits until
     * 07:00 the next day: the return value is that moment, or null when the rule applies now.
     * Any immediate save drops a waiting change.
     */
    suspend fun save(label: String, rule: AppRule, strict: Boolean, now: Instant, zone: ZoneId): Instant? {
        val existing = dao.rule(rule.packageName)
        if (strict && existing != null && isLoosening(existing.toModel(), rule)) {
            return delay(existing, rule.encode(), now, zone)
        }
        dao.saveRule(
            MonitoredAppEntity(rule.packageName, label, isMonitored = true, addedAt = now.toEpochMilli()),
            rule.toEntity(existing?.rule?.id ?: 0, now.toEpochMilli()),
            rule.gateEntities()
        )
        return null
    }

    /** Removes the app's rule; in [strict] mode this waits like any loosening. */
    suspend fun remove(packageName: String, strict: Boolean, now: Instant, zone: ZoneId): Instant? {
        val existing = dao.rule(packageName)
        if (strict && existing != null) return delay(existing, REMOVE, now, zone)
        dao.deleteApp(packageName)
        return null
    }

    /** Makes waiting changes that are due at [now] the current rule. */
    suspend fun applyDue(now: Instant) {
        dao.allRules().forEach { row ->
            val at = row.rule.pendingEffectiveAt
            val pending = row.rule.pendingJson
            if (at == null || pending == null || at > now.toEpochMilli()) return@forEach
            if (pending == REMOVE) {
                dao.deleteApp(row.rule.packageName)
            } else {
                val rule = decodeRule(row.rule.packageName, pending)
                dao.replaceRule(rule.toEntity(row.rule.id, now.toEpochMilli()), rule.gateEntities())
            }
        }
    }

    private suspend fun delay(existing: RuleWithGates, pending: String, now: Instant, zone: ZoneId): Instant {
        val at = looseningEffectiveAt(now, zone)
        dao.upsertRule(
            existing.rule.copy(
                pendingJson = pending,
                pendingEffectiveAt = at.toEpochMilli(),
                updatedAt = now.toEpochMilli()
            )
        )
        return at
    }

    private suspend fun RuleWithGates.toStored() = StoredRule(
        label = dao.label(rule.packageName) ?: rule.packageName,
        rule = toModel(),
        pendingFrom = rule.pendingEffectiveAt?.let(Instant::ofEpochMilli),
        pending = rule.pendingJson?.takeIf { it != REMOVE }?.let { decodeRule(rule.packageName, it) }
    )
}
