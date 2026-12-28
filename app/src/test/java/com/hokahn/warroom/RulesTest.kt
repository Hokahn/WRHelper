package com.hokahn.warroom

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class RulesTest {
    private fun hints(vararg o: Pair<String, String>, nation: Nation = Nation.GERMANY) = Rules.orderHints(nation, o.map { Order(it.first, it.second) })

    @Test fun orderLimits() {
        assertEquals(9, Rules.maxOrders(Nation.GERMANY, Scenario.GLOBAL, false))
        assertEquals(6, Rules.maxOrders(Nation.CHINA, Scenario.GLOBAL, false))
        assertEquals(3, Rules.maxOrders(Nation.ITALY, Scenario.GLOBAL, true))
        assertEquals(6, Rules.maxOrders(Nation.GERMANY, Scenario.GLOBAL, true))
        assertEquals(6, Rules.maxOrders(Nation.USA, Scenario.EUROPE, false))
        assertEquals(9, Rules.maxOrders(Nation.SOVIET, Scenario.EUROPE, false))
        assertEquals(6, Rules.maxOrders(Nation.GERMANY, Scenario.AFRICA, false))
        assertEquals(9, Rules.maxOrders(Nation.JAPAN, Scenario.PACIFIC, false))
    }

    @Test fun casualtyChart() {
        val chart = mapOf(0 to 0, 18 to 0, 20 to 1, 34 to 1, 36 to 2, 50 to 2, 52 to 3, 68 to 3, 70 to 4, 88 to 4, 90 to 5, 108 to 5, 110 to 6, 400 to 6)
        chart.forEach { (points, stress) -> assertEquals("$points", stress, Rules.casualtyStress(points)) }
    }

    @Test fun moraleStepsInOrder() {
        // battleship 20 + bomber 6 = 26 points = 1 stress
        val a = Rules.morale(NationState().apply { losses[UnitType.BB] = 1; losses[UnitType.BMR] = 1 }, 6)
        assertEquals(26, a.points); assertEquals(1, a.stress); assertEquals(Zone.WHITE, a.zone)
        // medals cancel stress before the zone is checked
        assertEquals(Zone.WHITE, Rules.morale(NationState().apply { stress = 4; medals = 1; medalsUsed = 1 }, 4).zone)
        // two zones in one round, the rest stays
        val b = Rules.morale(NationState().apply { stress = 3; otherStress = 6 }, 4)
        assertEquals(Zone.YELLOW, b.zone); assertEquals(1, b.stress)
        // gray does not advance and keeps its stress
        val c = Rules.morale(NationState().apply { zone = Zone.GRAY; stress = 9; homeless = true }, 4)
        assertEquals(Zone.GRAY, c.zone); assertEquals(9, c.stress)
        assertEquals(Zone.BLUE, Rules.morale(NationState().apply { homeless = true }, 4).zone)
    }

    @Test fun medalsPayOneZoneBack() {
        val s = NationState().apply { zone = Zone.YELLOW; medals = 5; medalsWon = 4; stepBack = true }
        val r = Rules.morale(s, 4)
        assertEquals(Zone.BLUE, r.zone); assertEquals(5, r.medals)
        assertFalse(Rules.morale(s.apply { medals = 0; medalsWon = 3 }, 4).movedBack)
        assertFalse(Rules.morale(NationState().apply { medals = 9; stepBack = true }, 4).movedBack)
        // never more medals than owned, never more than there is stress
        val m = Rules.morale(NationState().apply { stress = 2; medals = 9; medalsUsed = 7 }, 4)
        assertEquals(0, m.stress); assertEquals(7, m.medals)
    }

    @Test fun orderHints() {
        assertEquals(listOf(null, null, null), hints("26" to "J5", "5" to "P-0", "11" to "A-5"))
        assertEquals(listOf(R.string.hint_command_twice, R.string.hint_command_twice), hints("26" to "J5", "26" to "J6"))
        assertEquals(listOf(R.string.hint_ships_sea), hints("5" to "G1"))
        assertEquals(List(3) { R.string.hint_no_region }, hints("26" to "J29", "27" to "J0", "28" to "A-20"))
        assertEquals(
            listOf(R.string.hint_region_missing, R.string.hint_region_missing, R.string.hint_command_missing, R.string.hint_unknown_command, null),
            hints("26" to "", "27" to "P-", "" to "J5", "10" to "J5", "" to "")
        )
        assertEquals(listOf(null), hints("26" to "P-4"))
        assertEquals(listOf(R.string.hint_china_sea), hints("26" to "P-4", nation = Nation.CHINA))
    }

    @Test fun onlyRealNumbersCanBeTyped() {
        fun ok(area: Area, digits: String) = Rules.startsNumber(digits, area.numbers)
        assertTrue(ok(Area.JAPAN, "2")); assertTrue(ok(Area.JAPAN, "28")); assertFalse(ok(Area.JAPAN, "29")); assertFalse(ok(Area.JAPAN, "0"))
        assertTrue(ok(Area.PACIFIC, "0")); assertFalse(ok(Area.PACIFIC, "00")); assertFalse(ok(Area.CHINA, "6")); assertFalse(ok(Area.USA, "11"))
        assertTrue(Rules.startsNumber("115", CommandType.numbers)); assertFalse(Rules.startsNumber("151", CommandType.numbers))
        // every region of the map: 131 land and 56 sea regions
        assertEquals(131, Area.values().filter { !it.sea }.sumOf { it.numbers.count() }); assertEquals(56, Area.values().filter { it.sea }.sumOf { it.numbers.count() })
        assertTrue(Rules.mayEnter(Nation.USA, "26", Area.PACIFIC)); assertFalse(Rules.mayEnter(Nation.USA, "3", Area.USA)); assertTrue(Rules.mayEnter(Nation.CHINA, "12", Area.PACIFIC))
        assertEquals(mapOf("26" to listOf(0, 2)), Rules.duplicates(listOf(Order("26", "J5"), Order("27", "J5"), Order("26", "J6"), Order(), Order())))
    }

    @Test fun turnOrderByBid() {
        val bids = mapOf(Nation.CHINA to 0, Nation.GERMANY to 3, Nation.JAPAN to 0, Nation.USA to 5)
        val drawn = (1..40).map { Rules.turnOrder(bids, Random(it)) }
        assertTrue(drawn.all { it.take(2) == listOf(Nation.USA, Nation.GERMANY) })
        assertEquals("ties are drawn", setOf(Nation.CHINA, Nation.JAPAN), drawn.map { it[2] }.toSet())
    }

    @Test fun production() {
        val s = NationState().apply { stock = Res(5, 5, 5); collected = Res(5, 5, 5); bid = 3; purchases[UnitType.FTR] = 2 }
        assertEquals(Res(3, 8, 8), Rules.production(s).left)
        s.trade = Trade.OSR_IRON
        assertEquals(Res(3, 11, 3), Rules.production(s).left)
        s.goodsPaid = Res(2, 2, 0)
        assertNotNull(Rules.production(s).problem)
        s.goodsPaid = Res(2, 2, 1)
        assertNull(Rules.production(s).problem); assertEquals(1, Rules.production(s).goods)
        s.purchases[UnitType.BB] = 1
        assertEquals(R.string.problem_short, Rules.production(s).problem)
        // 2 oil must exist before they can be traded away and back
        assertEquals(R.string.problem_trade, Rules.production(NationState().apply { stock = Res(1, 0, 9); trade = Trade.OIL_OSR }).problem)
        assertFalse(Rules.mayTrade(Nation.CHINA, Scenario.GLOBAL)); assertFalse(Rules.mayTrade(Nation.USA, Scenario.EUROPE)); assertTrue(Rules.mayTrade(Nation.USA, Scenario.GLOBAL))
        assertEquals(listOf(UnitType.INF, UnitType.ART), UnitType.buyable.filter { Rules.canBuild(Nation.CHINA, it) })
    }

    private fun fullGame() = GameState("id", "a/b \"x\"", Scenario.GLOBAL, 7, listOf(Nation.ITALY, Nation.USA)).apply {
        state(Nation.ITALY).apply {
            stock = Res(1, 2, 3); income = Res(4, 5, 6); collected = income; bid = 2; orders[8] = Order("26", "P-13", OrderStatus.DONE)
            zone = Zone.BLUE; stress = 3; medals = 2; losses[UnitType.CV] = 2; otherStress = 7; medalsWon = 1; medalsUsed = 1
            disrupted = false; adjust = Res(1, 0, -1); trade = Trade.IRON_OIL; purchases[UnitType.INF] = 1; goodsPaid = Res(2, 3, 0)
            stepBack = true; homeless = true
        }
        turnOrder = listOf(Nation.USA, Nation.ITALY)
        enter(Phase.PRODUCTION)
    }

    @Test fun saveRoundTrip() {
        val json = fullGame().nextRound().toJson().toString()
        assertEquals(json, GameState.fromJson(JSONObject(json)).toJson().toString())
        val back = GameState.fromJson(JSONObject(json)).past.single()
        assertEquals(420_000L, back.remainingMillis); assertEquals("a/b \"x\"", back.name)
        assertEquals(fullGame().toJson().toString(), back.toJson().toString())
        // every field of an empty nation has a default
        assertEquals(NationState().toJson().toString(), NationState.fromJson(JSONObject()).toJson().toString())
    }

    @Test fun nextRoundCarriesResults() {
        val old = fullGame()
        val new = old.nextRound()
        val italy = new.state(Nation.ITALY)
        assertEquals(2, new.round); assertEquals(Phase.ROUND_START, new.phase); assertEquals(1, new.past.size)
        assertEquals(Rules.production(old.state(Nation.ITALY)).left, italy.stock)
        assertEquals(Res(4, 5, 6), italy.income); assertEquals(Res(), italy.collected); assertEquals(0, italy.bid)
        assertTrue(italy.orders.all { it.empty }); assertTrue(italy.losses.isEmpty()); assertTrue(italy.purchases.isEmpty()); assertEquals(Trade.NONE, italy.trade)
        // stress 3 + 2 (40 points) + 7 - 1 medal = 11, threshold 4: two zones up, 3 left, one more without territory: red
        assertEquals(Zone.RED, italy.zone); assertEquals(3, italy.stress); assertTrue(italy.disrupted)
        assertEquals("2 + 1 won - 1 used + 1 bought", 3, italy.medals)
        new.collectIncome()
        assertEquals("red zone earns nothing", Res(), italy.collected)
        assertEquals(1, new.nextRound().past.first().round); assertEquals(3, new.nextRound().round)
    }

    @Test fun repairsComeOutOfTheResourcesBeforeTheTrade() {
        val s = NationState().apply { stock = Res(2, 3, 5); repairs = Res(0, 3, 0); trade = Trade.IRON_OIL }
        assertEquals(Res(2, 0, 5), s.calculated)
        assertEquals(R.string.problem_trade, Rules.production(s).problem) // the iron is gone, nothing to trade
        s.repairs = Res(0, 4, 0)
        assertEquals(R.string.problem_negative, Rules.production(s).problem)
        assertEquals(Res(0, 4, 0), NationState.fromJson(s.toJson()).repairs)
    }
}
