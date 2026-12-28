package com.hokahn.warroom

import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import com.hokahn.warroom.DieColor.*
import com.hokahn.warroom.Stance.*

class BattleTest {
    private fun battle(axis: Map<Stance, Int>, allies: Map<Stance, Int>, first: Int = 0, port: List<Boolean> = listOf(false, false)) = Battle(listOf(axis, allies), first, port)
    private fun Battle.auto(vararg c: DieColor) { roll(c.toList()); while (options.isNotEmpty()) choose(suggestion()) }

    @Test fun dieHasTwelveSides() = assertEquals(listOf(4, 3, 2, 1, 1, 1), DieColor.values().map { c -> DieColor.sides.count { it == c } })

    @Test fun batchesAlternateAndStopAtThirty() {
        val b = battle(mapOf(ARM_OFFENSIVE to 3), mapOf(ARM_OFFENSIVE to 9), first = 1)
        val seen = mutableListOf<Pair<Int, Int>>()
        while (b.turn != null) { seen += b.turn!!.side to b.turn!!.dice; b.roll(emptyList()) }
        assertEquals(listOf(1 to 10, 0 to 10, 1 to 10, 0 to 2, 1 to 10), seen)
        assertEquals(Battle.Stage.OVER, b.stage)
    }

    @Test fun hitsFollowTheRules() {
        // Two yellow kill one defensive infantry, black damages the artillery, white finishes it, green has no target.
        val b = battle(mapOf(INF_DEFENSIVE to 1, ART_GROUND to 1), mapOf(INF_OFFENSIVE to 1, ART_GROUND to 1), first = 1)
        b.auto(WHITE, GREEN, YELLOW, BLACK, YELLOW)
        assertEquals(1, b.forces[0].lost(INF_DEFENSIVE)); assertEquals(1, b.forces[0].lost(ART_GROUND))
        // White alone does nothing, neither to a fresh unit nor to offensive infantry.
        val c = battle(mapOf(INF_OFFENSIVE to 2, ART_GROUND to 2), mapOf(INF_OFFENSIVE to 1, ART_GROUND to 1), first = 1)
        c.auto(WHITE, WHITE)
        assertTrue(c.hits.isEmpty())
    }

    @Test fun fewerTypesLoseBlackAndWhite() {
        val b = battle(mapOf(INF_OFFENSIVE to 1, FTR_GROUND to 1), mapOf(INF_OFFENSIVE to 1, ART_GROUND to 1))
        assertEquals(Battle.Stage.SURFACE, b.also { while (it.stage == Battle.Stage.AIR) it.roll(emptyList()) }.stage)
        assertEquals(0, b.penalised)
        b.auto(BLACK, WHITE)
        assertTrue(b.hits.isEmpty())
    }

    @Test fun airStageHitsOnlyAircraftAndLossesDoNotFightOn() {
        val b = battle(mapOf(FTR_AIR to 2, INF_OFFENSIVE to 1), mapOf(BMR_GROUND to 1, INF_OFFENSIVE to 1))
        assertEquals(6, b.turn!!.dice)
        b.auto(YELLOW, RED, RED)
        assertEquals(1, b.forces[1].lost(BMR_GROUND)); assertEquals(0, b.forces[1].lost(INF_OFFENSIVE))
        b.roll(emptyList()) // the bomber still rolls its air die, both sides count as simultaneous
        assertEquals(Battle.Stage.SURFACE, b.stage)
        b.roll(emptyList())
        assertEquals(2, b.turn!!.dice)
    }

    @Test fun portAddsTwoDiceForShipsOnly() {
        assertEquals(4, battle(mapOf(SUB to 1), mapOf(SUB to 1), port = listOf(true, false)).turn!!.dice)
        val planes = battle(mapOf(SEA_FTR_SURFACE to 1), mapOf(SUB to 1), port = listOf(true, false))
        while (planes.stage == Battle.Stage.AIR) planes.roll(emptyList())
        assertEquals(3, planes.turn!!.dice)
    }

    @Test fun submarineDives() {
        val b = battle(mapOf(CR_OFFENSIVE to 2), mapOf(SUB to 2))
        b.auto(YELLOW, WHITE)
        assertEquals(1, b.forces[1].escaped); assertEquals(1, b.forces[1].alive(SUB)); assertEquals(0, b.forces[1].lost(SUB))
    }

    @Test fun escortTakesTheLastHit() {
        val b = battle(mapOf(BB_OFFENSIVE to 2), mapOf(CV_OFFENSIVE to 1, CR_ESCORT to 1))
        b.roll(listOf(GREEN, GREEN, GREEN))
        assertFalse(b.defenderChooses)
        while (b.options.isNotEmpty()) b.choose(b.suggestion())
        assertEquals(1, b.forces[1].damaged(CV_OFFENSIVE)); assertEquals(1, b.forces[1].damaged(CR_ESCORT)); assertEquals(0, b.forces[1].lost(CV_OFFENSIVE))
    }

    /** Small battles worked out by hand. */
    @Test fun oddsMatchHandCalculation() {
        // 1 defensive infantry (1 die, 2 hits) against 1 offensive infantry (2 dice, 1 hit).
        val axisLost = 35 / 144.0 // two of yellow/black/white, but not two white
        val alliesLost = 5 / 12.0 // one yellow or black
        val o = odds({ battle(mapOf(INF_DEFENSIVE to 1), mapOf(INF_OFFENSIVE to 1)) }, 200_000, Random(1))
        assertEquals(axisLost, o.lost[0][UnitType.INF]!!, .005)
        assertEquals(alliesLost, o.lost[1][UnitType.INF]!!, .005)
        assertEquals((1 - axisLost) * alliesLost, o.onlyAxis, .005)
        assertEquals(axisLost * (1 - alliesLost), o.onlyAllies, .005)
        assertEquals((1 - axisLost) * (1 - alliesLost), o.both, .005)
        // Damaged but alive: exactly one hit. One of two dice yellow/black, the other blue/green/red: 2 * 5/12 * 6/12.
        assertEquals(60 / 144.0, o.repairs[0], .005)
    }

    @Test fun diceTableIsFairAndComesToRest() {
        assertTrue(Dodecahedron.sides.size == 12 && Dodecahedron.sides.all { it.size == 5 })
        val table = DiceTable(8.0, 6.0, Random(7))
        table.setCount(10)
        val seen = IntArray(12)
        var longest = 0.0
        var forced = 0
        val rolls = 400
        repeat(rolls) {
            table.roll()
            var t = 0.0
            while (table.rolling) { table.step(1 / 60.0); t += 1 / 60.0; assertTrue(t < 6) }
            longest = maxOf(longest, t)
            val d = table.dice
            for (i in d.indices) for (j in 0 until i) assertTrue("dice overlap", (d[i].pos - d[j].pos).length > 2.2)
            if (t > 4.9) forced++
            table.dice.forEach { seen[it.top]++; assertTrue(abs(it.pos.x) < 7.8 && abs(it.pos.z) < 5.8 && it.pos.y == 1.0) }
        }
        val expected = rolls * 10 / 12.0
        val chi = seen.sumOf { (it - expected) * (it - expected) / expected }
        println("dice: ${seen.toList()} chi2=$chi longest=$longest forced=$forced of $rolls")
        assertTrue("chi2 $chi", chi < 31.3) // 0.1 % limit with 11 degrees of freedom
        assertTrue(forced < rolls / 20)
    }

    private fun forces(sea: Boolean = false) = BattleSetup().apply {
        this.sea = sea
        first = 1
        port[1] = true
        units[0][if (sea) SUB else INF_OFFENSIVE] = 3
        units[0][BMR_STRATEGIC] = 2
        units[1][if (sea) CR_ESCORT else ART_GROUND] = 4
    }

    @Test fun sharedCodeComesBack() {
        val land = forces()
        assertEquals("WR1;land;1;01;INF_OFFENSIVE:3,BMR_STRATEGIC:2;ART_GROUND:4", land.code())
        val back = BattleSetup.parse("War Room battle\nTo open it: ...\n${land.code()}\nbye")!!
        assertEquals(land.code(), back.code())
        assertEquals(forces(sea = true).code(), BattleSetup.parse(forces(sea = true).code())!!.code())
        assertEquals("counts stay in range", 30, BattleSetup.parse("WR1;land;0;00;INF_OFFENSIVE:999;")!!.units[0][INF_OFFENSIVE])
    }

    @Test fun brokenCodesAreRefused() {
        val broken = listOf("", "hello", "WR1", "WR1;land;0;00", "WR1;air;0;00;;", "WR1;land;2;00;;", "WR1;land;0;0;;", "WR1;land;0;00;NOPE:1;",
            "WR1;land;0;00;SUB:1;", "WR1;land;0;00;INF_OFFENSIVE;", "WR1;land;0;00;INF_OFFENSIVE:x;")
        for (code in broken) assertNull(code, BattleSetup.parse(code))
    }

    @Test fun bestStancesAreNoWorseAndLeaveTheStrategicBombers() {
        val setup = BattleSetup().apply {
            units[0][INF_OFFENSIVE] = 4
            units[0][BMR_STRATEGIC] = 2
            units[1][INF_DEFENSIVE] = 6
        }
        val plan = bestStances(setup, 0, runs = 400)
        assertEquals("the entered forces stay untouched", 4, setup.units[0][INF_OFFENSIVE])
        assertEquals(2, plan.units[0][BMR_STRATEGIC])
        assertEquals(4, (plan.units[0][INF_OFFENSIVE] ?: 0) + (plan.units[0][INF_DEFENSIVE] ?: 0))
        assertEquals(setup.units[1], plan.units[1])
        fun value(s: BattleSetup) = odds({ s.battle() }, 20_000, Random(3)).trade(0)
        assertTrue(value(plan) >= value(setup) - .5)
        // the search stops when the screen is gone
        assertEquals(setup.code(), bestStances(setup, 0, cancelled = { true }).code())
    }

    private fun abs(d: Double) = kotlin.math.abs(d)

    @Test fun lossesCostWhatTheUnitsCost() {
        assertEquals(listOf(1.0, 2.0, 4.0), lostCost(mapOf(UnitType.INF to 1.5, UnitType.ARM to 1.0, UnitType.CONVOY to 2.0)))
    }
}
