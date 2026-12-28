package com.hokahn.warroom

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A game can take over only some of the jobs. The screens, the way back and the numbers must follow. */
class PartsTest {
    private fun game(vararg parts: Part, cover: Boolean = true) =
        GameState("id", "g", Scenario.GLOBAL, 7, listOf(Nation.ITALY, Nation.USA), parts.toSet(), cover)

    private fun GameState.round() = generateSequence(phases.first()) { after(it) }.toList()

    @Test fun screensFollowTheParts() {
        val (start, plan, move) = listOf(Phase.ROUND_START, Phase.PLANNING, Phase.MOVEMENT)
        val (morale, produce, summary) = listOf(Phase.MORALE, Phase.PRODUCTION, Phase.SUMMARY)
        assertEquals(Phase.values().toList(), game(*Part.values()).round())
        assertEquals(listOf(plan, move), game(Part.ORDERS).round())
        assertEquals(listOf(start, morale), game(Part.MORALE).round())
        assertEquals(listOf(start, produce, summary), game(Part.PRODUCTION).round())
        assertEquals(listOf(start, plan, move, morale), game(Part.ORDERS, Part.MORALE).round())
        assertEquals(listOf(start, plan, move, produce, summary), game(Part.ORDERS, Part.PRODUCTION).round())
        assertEquals(listOf(start, morale, produce, summary), game(Part.MORALE, Part.PRODUCTION).round())
    }

    @Test fun aTimedFirstScreenHasItsTimer() {
        assertEquals(Phase.PLANNING, game(Part.ORDERS).phase)
        assertEquals(420_000L, game(Part.ORDERS).remainingMillis)
        assertEquals(420_000L, game(Part.ORDERS).nextRound().remainingMillis)
        assertEquals(Phase.ROUND_START, game(*Part.values()).phase)
        assertEquals(0L, game(*Part.values()).remainingMillis)
    }

    @Test fun backNeverReturnsToPlanningOrTheRoundStart() {
        val all = game(*Part.values())
        assertNull(all.before(Phase.MOVEMENT))
        assertEquals(Phase.MOVEMENT, all.before(Phase.MORALE))
        assertEquals(Phase.MOVEMENT, game(Part.ORDERS, Part.PRODUCTION).before(Phase.PRODUCTION))
        assertNull(game(Part.PRODUCTION).before(Phase.PRODUCTION))
        assertNull(game(Part.MORALE).before(Phase.MORALE))
    }

    @Test fun withoutProductionAnOilBidTakesNothingAway() {
        val g = game(Part.ORDERS)
        g.state(Nation.ITALY).apply { stock = Res(3, 0, 0); bid = 2 }
        g.collectIncome()
        assertEquals(Res(), g.state(Nation.ITALY).collected)
        assertEquals(Res(3, 0, 0), g.nextRound().state(Nation.ITALY).stock)
    }

    @Test fun withoutMoraleACaptureAndLossesChangeNothing() {
        val g = game(Part.ORDERS, Part.PRODUCTION)
        g.state(Nation.ITALY).apply { stress = 1; medals = 2; zone = Zone.BLUE; losses[UnitType.CV] = 9 }
        g.give(Territories.of(g.scenario).first { it.home == Nation.ITALY }, Nation.USA, captured = true)
        val new = g.nextRound().state(Nation.ITALY)
        assertEquals(Zone.BLUE, new.zone)
        assertEquals(1, new.stress)
        assertEquals(2, new.medals)
    }

    @Test fun onlyTwoSidesAreCovered() {
        assertTrue(game(*Part.values()).coversScreen)
        assertFalse(game(*Part.values(), cover = false).coversScreen)
        assertFalse(GameState("id", "g", Scenario.GLOBAL, 0, listOf(Nation.ITALY, Nation.JAPAN)).coversScreen)
    }

    @Test fun aPhoneWithSomeNationsDoesNotKnowTheWholeTurnOrder() {
        fun of(vararg n: Nation) = GameState("id", "g", Scenario.GLOBAL, 0, n.toList())
        val full = of(*Scenario.GLOBAL.thresholds.keys.toTypedArray())
        assertTrue(full.allNations)
        assertNull(full.onlySide)
        assertFalse(of(Nation.ITALY, Nation.USA).allNations)
        assertNull(of(Nation.ITALY, Nation.USA).onlySide)
        assertEquals(false, of(Nation.ITALY, Nation.JAPAN).onlySide)
        assertEquals(true, of(Nation.USA).onlySide)
    }

    @Test fun choiceIsSavedAndOlderGamesUseEverything() {
        val json = game(Part.PRODUCTION, cover = false).nextRound().toJson().toString()
        val back = GameState.fromJson(JSONObject(json))
        assertEquals(setOf(Part.PRODUCTION), back.parts)
        assertFalse(back.cover)
        assertEquals(json, back.toJson().toString())
        val old = GameState.fromJson(JSONObject(json).apply { remove("parts"); remove("cover") })
        assertEquals(Part.values().toSet(), old.parts)
        assertTrue(old.cover)
    }
}
