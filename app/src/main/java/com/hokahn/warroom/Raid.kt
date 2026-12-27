package com.hokahn.warroom

import java.util.Random
import kotlin.math.min

// Strategic bombing raids and convoy raids (rulebook pages 17 and 18), without Android code, checked by RaidTest.
// The app always chooses for the attacker, see docs/DECISIONS.md for the order it uses.

private val RESOURCE_COLORS = listOf(DieColor.RED, DieColor.BLUE, DieColor.YELLOW)

/** Black takes the first of these that is under construction: the most expensive first. */
private val UNIT_COLORS = listOf(DieColor.RED, DieColor.GREEN, DieColor.BLUE, DieColor.YELLOW)

private fun Res.of(c: DieColor) = when (c) { DieColor.RED -> oil; DieColor.BLUE -> iron; DieColor.YELLOW -> osr; else -> 0 }
private fun resOf(c: DieColor, n: Int) = when (c) { DieColor.RED -> Res(oil = n); DieColor.BLUE -> Res(iron = n); DieColor.YELLOW -> Res(osr = n); else -> Res() }

/** [destroyed] counts units under construction by die colour, [bombs] the bomb tokens. */
class Damage(val lost: Res, val destroyed: Map<DieColor, Int>, val bombs: Int) {
    val none get() = lost == Res() && destroyed.isEmpty() && bombs == 0
}

/** What the player enters for one raid. */
class RaidSetup {
    var convoy = false
    /** Strategic bombers, or the air and naval units that raid the convoy. */
    var units = 1
    var coastal = true
    /** What the raided territory produces now. A raid takes no more than that. Convoys across the ocean have no limit. */
    var limit = Res()
    /** Bombing: units under construction by die colour. Convoy: ships by colour (yellow OSR, blue iron, red oil). */
    val targets = mutableMapOf<DieColor, Int>()

    val dice get() = if (convoy) min(units, Battle.MAX_DICE) else units * 4

    fun copy() = RaidSetup().also {
        it.convoy = convoy
        it.units = units
        it.coastal = coastal
        it.limit = limit
        it.targets.putAll(targets)
    }

    /** What the dice in [thrown] do. Bombing dice come in groups of four, one group per bomber. */
    fun damage(thrown: List<DieColor>) = if (convoy) convoyDamage(thrown) else bombDamage(thrown)

    private fun bombDamage(thrown: List<DieColor>): Damage {
        val waiting = targets.toMutableMap()
        val destroyed = mutableMapOf<DieColor, Int>()
        var lost = Res()
        var bombs = 0
        fun destroy(c: DieColor): Boolean {
            val left = waiting[c] ?: 0
            if (left <= 0) return false
            waiting[c] = left - 1
            destroyed[c] = (destroyed[c] ?: 0) + 1
            return true
        }
        fun take(c: DieColor): Boolean {
            if (lost.of(c) >= limit.of(c)) return false
            lost += resOf(c, 1)
            return true
        }
        // The four dice of a bomber are thrown together, so black is chosen after the colours.
        for (die in thrown.chunked(4).flatMap { it.sorted() }) when (die) {
            DieColor.WHITE -> bombs++
            DieColor.BLACK -> if (UNIT_COLORS.none { destroy(it) } && RESOURCE_COLORS.none { take(it) }) bombs++
            else -> if (!destroy(die)) take(die)
        }
        return Damage(lost, destroyed, bombs)
    }

    /** One hit of a colour sinks all ships of that colour. Every black die stands for one colour. */
    private fun convoyDamage(thrown: List<DieColor>): Damage {
        fun sinks(c: DieColor) = (targets[c] ?: 0).let { if (coastal) min(it, limit.of(c)) else it }
        // What a resource is worth follows the trade rates: 2 oil = 3 iron = 5 OSR.
        fun worth(c: DieColor) = sinks(c) * when (c) { DieColor.RED -> 15; DieColor.BLUE -> 10; else -> 6 }
        val hit = RESOURCE_COLORS.filter { it in thrown }.toMutableSet()
        repeat(thrown.count { it == DieColor.BLACK }) {
            RESOURCE_COLORS.filter { it !in hit }.maxByOrNull { worth(it) }?.let { hit += it }
        }
        return Damage(hit.fold(Res()) { sum, c -> sum + resOf(c, sinks(c)) }, emptyMap(), 0)
    }
}

/** A raid on the dice table: one bomber, or up to ten convoy dice, at a time. */
class Raid(val setup: RaidSetup) {
    val thrown = mutableListOf<DieColor>()

    /** Dice of the next throw, 0 when the raid is over. */
    val next get() = min(if (setup.convoy) Battle.BATCH else 4, setup.dice - thrown.size)

    fun roll(result: List<DieColor>) { thrown += result }
    fun damage() = setup.damage(thrown)
}

/** Averages over many simulated raids, [bombChance] from 0 to 1. */
class RaidOdds(val oil: Double, val iron: Double, val osr: Double, val destroyed: Map<DieColor, Double>, val bombChance: Double)

fun raidOdds(setup: RaidSetup, runs: Int = 5000, random: Random = Random()): RaidOdds {
    var lost = Res()
    var bombed = 0
    val destroyed = mutableMapOf<DieColor, Int>()
    repeat(runs) {
        val d = setup.damage(List(setup.dice) { DieColor.sides[random.nextInt(12)] })
        lost += d.lost
        if (d.bombs > 0) bombed++
        for ((c, n) in d.destroyed) destroyed[c] = (destroyed[c] ?: 0) + n
    }
    fun share(n: Int) = n.toDouble() / runs
    return RaidOdds(share(lost.oil), share(lost.iron), share(lost.osr), destroyed.mapValues { share(it.value) }, share(bombed))
}
