package it.epstein.glyphnotify

import org.junit.Test
import org.junit.Assert.*

/**
 * Test della selezione deterministica: longest keyword wins.
 */
class RuleMatcherTest {

    private val pkg = "io.heckel.ntfy"

    private val walGenerico = Rule(pkg, "WAL_", 1)      // apostrofo
    private val walIrene = Rule(pkg, "WAL_Irene", 3)    // I

    @Test
    fun longestKeywordWins() {
        val rules = listOf(walGenerico, walIrene)
        val r = RuleMatcher.select(rules, pkg, "WAL_Irene", "porta aperta")
        assertNotNull(r)
        assertEquals(3, r!!.zone)
    }

    @Test
    fun longestKeywordWinsRegardlessOfOrder() {
        val rules = listOf(walIrene, walGenerico)
        val r = RuleMatcher.select(rules, pkg, "WAL_Irene", "porta aperta")
        assertEquals(3, r!!.zone)
    }

    @Test
    fun genericRuleStillMatchesOtherTitles() {
        val rules = listOf(walGenerico, walIrene)
        val r = RuleMatcher.select(rules, pkg, "WAL_Bianca", "porta chiusa")
        assertNotNull(r)
        assertEquals(1, r!!.zone)
    }

    @Test
    fun sameKeywordDifferentScopeSpecificPackageWins() {
        val anyPkg = Rule("", "WAL_Irene", 2)
        val r = RuleMatcher.select(listOf(anyPkg, walIrene), pkg, "WAL_Irene", "x")
        assertEquals(3, r!!.zone)
    }

    @Test
    fun keywordLengthBeatsPackageSpecificity() {
        // entrambe combaciano: vince la keyword più lunga anche se lo scope è più generico
        val anyPkg = Rule("", "WAL_Irene", 2)
        val specific = Rule(pkg, "WAL_", 4)
        val r = RuleMatcher.select(listOf(specific, anyPkg), pkg, "WAL_Irene", "x")
        assertEquals(2, r!!.zone)
    }

    @Test
    fun noMatchReturnsNull() {
        val r = RuleMatcher.select(listOf(walGenerico, walIrene), pkg, "ELM_Scambio", "ok")
        assertNull(r)
    }

    @Test
    fun emptyKeywordRuleIsFallbackOnly() {
        val fallback = Rule(pkg, "", 0)
        val r = RuleMatcher.select(listOf(fallback, walIrene), pkg, "WAL_Irene", "x")
        assertEquals(3, r!!.zone)
        val r2 = RuleMatcher.select(listOf(fallback), pkg, "qualsiasi", "x")
        assertEquals(0, r2!!.zone)
    }

    @Test
    fun caseInsensitiveMatchStillApplies() {
        val r = RuleMatcher.select(listOf(walGenerico, walIrene), pkg, "wal_irene", "x")
        assertEquals(3, r!!.zone)
    }

    @Test
    fun tieBreaksOnDefinitionOrder() {
        val a = Rule(pkg, "WAL_", 1)
        val b = Rule(pkg, "WAL_", 4)
        val r = RuleMatcher.select(listOf(b, a), pkg, "WAL_Irene", "x")
        assertEquals(4, r!!.zone)
    }

    @Test
    fun removedWithNoActiveNotificationsGivesZeroFrame() {
        // l'ultima notifica viene rimossa: insieme vuoto => frame tutto a zero
        val frame = RuleMatcher.frameFor(emptyList())
        assertArrayEquals(intArrayOf(0, 0, 0, 0, 0), frame)
    }

    @Test
    fun frameIsUnionOfActiveZones() {
        val frame = RuleMatcher.frameFor(listOf(1, 3, 1))
        assertArrayEquals(intArrayOf(0, 4095, 0, 4095, 0), frame)
    }

    @Test
    fun frameIgnoresInvalidZoneValues() {
        val frame = RuleMatcher.frameFor(listOf(-1, 7))
        assertArrayEquals(intArrayOf(0, 0, 0, 0, 0), frame)
    }
}
