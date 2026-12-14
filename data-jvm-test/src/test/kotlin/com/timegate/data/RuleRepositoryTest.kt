package com.timegate.data

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import java.time.DayOfWeek
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first

class RuleRepositoryTest : DatabaseTest() {
    private val repo: RuleRepository get() = RuleRepository(db)
    private val usage: RoomUsageStore get() = RoomUsageStore(db) { PARIS }

    private fun sampleRule(
        limit: Duration? = mins(60),
        cap: Duration? = null,
        gates: List<Gate> = listOf(Gate(0, GateType.OPEN, 1140, 1200))
    ) = AppRule(PKG, limit, cap, mins(5), gates, true)

    /** The database sets gate ids, so they are cleared, and gates sorted, before comparing. */
    private fun AppRule.withoutIds() = copy(gates = gates.map { it.copy(id = 0) }.sortedBy { it.startMin })

    private suspend fun current(): StoredRule = assertNotNull(repo.rule(PKG))

    @Test
    fun `a saved rule comes back with its label, limits, warning, extra time and gate days`() = blocking {
        val saved = sampleRule(
            limit = null,
            cap = mins(45),
            gates = listOf(
                Gate(0, GateType.OPEN, 1140, 1200, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
                Gate(0, GateType.CLOSED, 1320, 420, DayOfWeek.entries.toSet())
            )
        ).copy(warnBefore = mins(2), extraTimeEnabled = false)

        assertNull(repo.save("Chess", saved, strict = false, now = local(DAY, 10), zone = PARIS))

        val stored = current()
        assertEquals("Chess", stored.label)
        assertEquals(saved.withoutIds(), stored.rule.withoutIds())
        assertNull(stored.pendingFrom)
        assertNull(stored.pending)
        assertEquals(listOf(saved.withoutIds()), usage.rules().map { it.withoutIds() })
    }

    @Test
    fun `saving again replaces the label, the rule and its gates`() = blocking {
        repo.save("Old", sampleRule(limit = mins(30)), false, local(DAY, 9), PARIS)
        val newer = sampleRule(limit = mins(45), gates = listOf(Gate(0, GateType.CLOSED, 1320, 1380)))
        repo.save("New", newer, false, local(DAY, 10), PARIS)

        val stored = current()
        assertEquals("New", stored.label)
        assertEquals(newer.withoutIds(), stored.rule.withoutIds())
        assertEquals(1, repo.rules().first().size)
    }

    @Test
    fun `strict mode applies a new rule at once`() = blocking {
        assertNull(repo.save("Chess", sampleRule(), strict = true, now = local(DAY, 10), zone = PARIS))
        assertEquals(sampleRule().withoutIds(), current().rule.withoutIds())
    }

    @Test
    fun `strict mode applies a tightened rule at once`() = blocking {
        repo.save("Chess", sampleRule(limit = mins(120)), false, local(DAY, 9), PARIS)
        assertNull(repo.save("Chess", sampleRule(limit = mins(30)), strict = true, now = local(DAY, 10), zone = PARIS))

        val stored = current()
        assertEquals(sampleRule(limit = mins(30)).withoutIds(), stored.rule.withoutIds())
        assertNull(stored.pending)
        assertNull(stored.pendingFrom)
    }

    @Test
    fun `Q37 a loosened rule in strict mode waits until 07 00 the next day`() = blocking {
        val old = sampleRule(limit = mins(60))
        val looser = sampleRule(limit = mins(120))
        repo.save("Chess", old, false, local(DAY, 9), PARIS)

        val effective = repo.save("Chess", looser, strict = true, now = local(DAY, 14), zone = PARIS)

        assertEquals(local(NEXT_DAY, 7), effective)
        val stored = current()
        assertEquals(old.withoutIds(), stored.rule.withoutIds())
        assertEquals(local(NEXT_DAY, 7), stored.pendingFrom)
        assertEquals(looser.withoutIds(), stored.pending?.withoutIds())
        assertEquals(listOf(old.withoutIds()), usage.rules().map { it.withoutIds() })
    }

    @Test
    fun `Q37 applyDue does nothing before 07 00 and makes the waiting rule current at 07 00`() = blocking {
        val old = sampleRule(limit = mins(60))
        val looser = sampleRule(limit = mins(120))
        repo.save("Chess", old, false, local(DAY, 9), PARIS)
        repo.save("Chess", looser, strict = true, now = local(DAY, 14), zone = PARIS)

        repo.applyDue(local(NEXT_DAY, 6, 59, 59).plusMillis(999))
        val beforeDue = current()
        assertEquals(old.withoutIds(), beforeDue.rule.withoutIds())
        assertEquals(looser.withoutIds(), beforeDue.pending?.withoutIds())

        repo.applyDue(local(NEXT_DAY, 7))
        val afterDue = current()
        assertEquals(looser.withoutIds(), afterDue.rule.withoutIds())
        assertNull(afterDue.pending)
        assertNull(afterDue.pendingFrom)
        assertEquals(listOf(looser.withoutIds()), usage.rules().map { it.withoutIds() })
    }

    @Test
    fun `Q37 an immediate save drops a waiting change`() = blocking {
        repo.save("Chess", sampleRule(limit = mins(60)), false, local(DAY, 9), PARIS)
        repo.save("Chess", sampleRule(limit = mins(120)), strict = true, now = local(DAY, 14), zone = PARIS)

        val newest = sampleRule(limit = mins(90))
        assertNull(repo.save("Chess", newest, strict = false, now = local(DAY, 15), zone = PARIS))

        val stored = current()
        assertEquals(newest.withoutIds(), stored.rule.withoutIds())
        assertNull(stored.pending)
        assertNull(stored.pendingFrom)
    }

    @Test
    fun `remove without strict mode deletes the rule at once`() = blocking {
        repo.save("Chess", sampleRule(), false, local(DAY, 9), PARIS)

        assertNull(repo.remove(PKG, strict = false, now = local(DAY, 10), zone = PARIS))

        assertNull(repo.rule(PKG))
        assertEquals(emptyList(), usage.rules())
    }

    @Test
    fun `remove in strict mode waits until 07 00 and applyDue deletes the rule then`() = blocking {
        val old = sampleRule()
        repo.save("Chess", old, false, local(DAY, 9), PARIS)

        assertEquals(local(NEXT_DAY, 7), repo.remove(PKG, strict = true, now = local(DAY, 10), zone = PARIS))
        val waiting = current()
        assertEquals(old.withoutIds(), waiting.rule.withoutIds())
        assertEquals(local(NEXT_DAY, 7), waiting.pendingFrom)
        assertNull(waiting.pending)

        repo.applyDue(local(NEXT_DAY, 6, 59, 59).plusMillis(999))
        assertNotNull(repo.rule(PKG))

        repo.applyDue(local(NEXT_DAY, 7))
        assertNull(repo.rule(PKG))
    }
}
