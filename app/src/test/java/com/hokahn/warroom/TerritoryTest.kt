package com.hokahn.warroom

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TerritoryTest {
    private fun total(scenario: Scenario, n: Nation) = GameState("id", "g", scenario, 0, listOf(n)).mapIncome(n)

    /** The sums printed on the resource charts of the rulebook, see docs/DECISIONS.md. */
    @Test fun startIncomeMatchesTheResourceCharts() {
        val global = mapOf(
            Nation.COMMONWEALTH to Res(5, 8, 14), Nation.CHINA to Res(0, 2, 6), Nation.GERMANY to Res(6, 12, 19),
            Nation.JAPAN to Res(7, 10, 16), Nation.SOVIET to Res(6, 6, 11), Nation.ITALY to Res(3, 4, 6), Nation.USA to Res(8, 13, 18)
        )
        global.forEach { (n, income) -> assertEquals(n.name, income, total(Scenario.GLOBAL, n)) }
        assertEquals(Res(5, 6, 9), total(Scenario.EUROPE, Nation.COMMONWEALTH))
        assertEquals(Res(5, 8, 11), total(Scenario.EUROPE, Nation.USA))
        assertEquals(Res(2, 4, 6), total(Scenario.PACIFIC, Nation.COMMONWEALTH))
        assertEquals(Res(6, 9, 13), total(Scenario.PACIFIC, Nation.USA))
        assertEquals(Res(4, 8, 13), total(Scenario.EASTERN, Nation.GERMANY))
    }

    @Test fun everyCodeExistsOnTheMapOnce() {
        assertEquals(Territories.all.size, Territories.all.map { it.code }.toSet().size)
        for (t in Territories.all) assertTrue(t.code, t.code.drop(1).toInt() in Area.of(t.code)!!.numbers)
        // neutral territories give no income and are left out
        assertEquals(Area.values().filter { !it.sea && it != Area.NEUTRAL }.sumOf { it.numbers.count() }, Territories.all.size)
    }

    private fun game() = GameState("id", "g", Scenario.GLOBAL, 0, listOf(Nation.GERMANY, Nation.SOVIET))
    private fun card(code: String) = Territories.all.first { it.code == code }

    @Test fun captureMovesIncomeStressAndMedals() {
        val g = game()
        val germany = g.income(Nation.GERMANY)
        g.give(card("R1"), Nation.GERMANY, captured = true)
        assertEquals(germany + card("R1").income, g.income(Nation.GERMANY))
        assertEquals("strategic value of Moscow", 5, g.state(Nation.SOVIET).otherStress)
        assertEquals("a capital is worth three medals", 3, g.state(Nation.GERMANY).medalsWon)
        // giving it back without a battle only corrects the owner
        g.give(card("R1"), Nation.SOVIET, captured = false)
        assertEquals(germany, g.income(Nation.GERMANY))
        assertTrue(g.owners.isEmpty())
        assertEquals(5, g.state(Nation.SOVIET).otherStress)
    }

    @Test fun embattledAndTypedChangesShapeTheIncome() {
        val g = game()
        val start = g.income(Nation.GERMANY)
        g.embattled["G1"] = Res(0, 0, 1)
        assertEquals(start - card("G1").income + Res(0, 0, 1), g.income(Nation.GERMANY))
        g.setIncome(Nation.GERMANY, Res(1, 1, 1))
        assertEquals(Res(1, 1, 1), g.income(Nation.GERMANY))
        g.embattled.clear()
        assertEquals("the typed change stays on top of the list", start - card("G1").income + card("G1").income + (Res(1, 1, 1) - (start - card("G1").income + Res(0, 0, 1))), g.income(Nation.GERMANY))
        g.useMap(false)
        val shown = g.income(Nation.GERMANY)
        g.embattled["G1"] = Res()
        assertEquals("typed by hand, the list no longer counts", shown, g.income(Nation.GERMANY))
    }

    @Test fun chinaHasNoOil() {
        val g = GameState("id", "g", Scenario.GLOBAL, 0, listOf(Nation.CHINA))
        g.give(card("R12"), Nation.CHINA, captured = false) // the Urals have oil
        assertEquals(0, g.income(Nation.CHINA).oil)
    }

    /** A game saved by version 1.1 has no territory data. Its typed income must stay exactly as it was. */
    @Test fun savesOfVersion11KeepTheirNumbers() {
        val old = JSONObject(
            """{"version":1,"id":"x","name":"old","scenario":"GLOBAL","timerMinutes":0,"round":2,"phase":"ROUND_START",
               "remainingMillis":0,"nations":[{"stock":[1,2,3],"income":[4,5,6],"zone":"WHITE","collected":[0,0,0],"nation":"GERMANY"}],
               "turnOrder":["GERMANY"],"past":[]}"""
        )
        val g = GameState.fromJson(old)
        assertFalse(g.fromMap)
        assertEquals(Res(4, 5, 6), g.income(Nation.GERMANY))
        g.collectIncome()
        assertEquals(Res(4, 5, 6), g.state(Nation.GERMANY).collected)
        g.useMap(true)
        assertEquals("switching the list on takes its numbers", g.mapIncome(Nation.GERMANY), g.income(Nation.GERMANY))
    }

    @Test fun territoriesSurviveSavingAndTheNextRound() {
        val g = game()
        g.give(card("R1"), Nation.GERMANY, captured = true)
        g.embattled["G6"] = Res(0, 0, 1)
        g.setIncome(Nation.SOVIET, Res(2, 2, 2))
        val next = g.nextRound()
        assertEquals(g.owners, next.owners)
        assertEquals(g.embattled, next.embattled)
        assertEquals(Res(2, 2, 2), next.income(Nation.SOVIET))
        val json = next.toJson().toString()
        val back = GameState.fromJson(JSONObject(json))
        assertEquals(json, back.toJson().toString())
        assertEquals(Nation.GERMANY, back.owner(card("R1")))
        assertEquals(Res(2, 2, 2), back.income(Nation.SOVIET))
    }

    @Test fun undoTakesBackACaptureAndKeepsLaterCorrections() {
        val g = GameState("id", "g", Scenario.GLOBAL, 0, listOf(Nation.SOVIET, Nation.GERMANY))
        val t = card("R1")
        g.setEmbattled(t, Res(1, 0, 0))
        g.give(t, Nation.GERMANY, captured = true)
        g.state(Nation.SOVIET).otherStress += 2 // typed on the morale screen afterwards
        g.undo()
        assertEquals(Nation.SOVIET, g.owner(t))
        assertEquals(Res(1, 0, 0), g.embattled["R1"])
        assertEquals(2, g.state(Nation.SOVIET).otherStress)
        assertEquals(0, g.state(Nation.GERMANY).medalsWon)
        g.undo()
        assertNull(g.embattled["R1"])
        assertTrue(g.changes.isEmpty())
        g.undo() // nothing left: no effect
        assertEquals(Nation.SOVIET, g.owner(t))
    }

    @Test fun undoIsSavedAndEndsWithTheRound() {
        val g = GameState("id", "g", Scenario.GLOBAL, 0, listOf(Nation.SOVIET))
        g.setEmbattled(card("R1"), Res())
        g.give(card("R12"), Nation.CHINA, captured = false)
        g.setEmbattled(card("R1"), Res()) // no change, so nothing to take back
        assertEquals(2, g.changes.size)
        val back = GameState.fromJson(JSONObject(g.toJson().toString()))
        assertEquals(g.changes, back.changes)
        assertTrue(back.nextRound().changes.isEmpty())
    }
}
