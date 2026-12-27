package com.hokahn.warroom

import java.util.Random
import kotlin.math.min

// Combat without Android code, checked by BattleTest. Sources and reasons: docs/DECISIONS.md

/** The colours in the order in which hits are resolved. [faces] of the twelve sides show the colour. */
enum class DieColor(val label: String, val faces: Int, val argb: Int) {
    YELLOW("yellow", 4, 0xFFF2B91D.toInt()),
    BLUE("blue", 3, 0xFF2F62C4.toInt()),
    GREEN("green", 2, 0xFF3C9A50.toInt()),
    RED("red", 1, 0xFFC8322B.toInt()),
    BLACK("black", 1, 0xFF2A2A2A.toInt()),
    WHITE("white", 1, 0xFFF6F3EA.toInt());

    companion object {
        /** One entry per side of the die. */
        val sides = values().flatMap { c -> List(c.faces) { c } }
    }
}

/** A row of the battle board. [air] and [surface] are dice per unit, [hits] is what one unit takes until it is gone. */
enum class Stance(val unit: UnitType, val label: String, val sea: Boolean, val air: Int, val surface: Int, val hits: Int = 2) {
    INF_OFFENSIVE(UnitType.INF, "offensive", false, 0, 2, 1),
    INF_DEFENSIVE(UnitType.INF, "defensive", false, 0, 1),
    ART_GROUND(UnitType.ART, "ground", false, 0, 2),
    ART_AIR(UnitType.ART, "anti-air", false, 2, 1),
    ARM_OFFENSIVE(UnitType.ARM, "offensive", false, 0, 4),
    ARM_DEFENSIVE(UnitType.ARM, "defensive", false, 1, 2, 3),
    FTR_GROUND(UnitType.FTR, "ground", false, 0, 3),
    FTR_AIR(UnitType.FTR, "air", false, 3, 0),
    BMR_GROUND(UnitType.BMR, "air/ground", false, 1, 4),
    BMR_STRATEGIC(UnitType.BMR, "strategic", false, 1, 0),
    SUB(UnitType.SS, "", true, 0, 2),
    CR_OFFENSIVE(UnitType.CR, "offensive", true, 1, 3),
    CR_ESCORT(UnitType.CR, "escort", true, 2, 2),
    CV_OFFENSIVE(UnitType.CV, "offensive", true, 1, 2, 3),
    CV_AIR(UnitType.CV, "anti-air", true, 2, 1, 3),
    BB_OFFENSIVE(UnitType.BB, "offensive", true, 1, 4, 3),
    BB_AIR(UnitType.BB, "anti-air", true, 2, 3, 3),
    SEA_FTR_SURFACE(UnitType.FTR, "surface", true, 0, 3),
    SEA_FTR_AIR(UnitType.FTR, "air", true, 3, 0),
    SEA_BMR(UnitType.BMR, "", true, 1, 3);

    val flies = unit == UnitType.FTR || unit == UnitType.BMR
    val color = when (unit) {
        UnitType.INF, UnitType.SS -> DieColor.YELLOW
        UnitType.ART, UnitType.CR -> DieColor.BLUE
        UnitType.ARM, UnitType.FTR, UnitType.CV -> DieColor.GREEN
        else -> DieColor.RED
    }
    val title = if (label.isEmpty()) unit.label else "${unit.label}, $label"
}

/** The units of one side. */
class Force(units: Map<Stance, Int>) {
    /** Per stance: how many units have taken 0, 1, 2... hits. The last number counts the lost units. */
    private val boxes = Stance.values().map { s -> IntArray(s.hits + 1).also { it[0] = units[s] ?: 0 } }
    var escaped = 0
        private set

    fun alive(s: Stance) = boxes[s.ordinal].let { it.sum() - it.last() }
    fun lost(s: Stance) = boxes[s.ordinal].last()

    /** Units that must be repaired or are lost after the battle. */
    fun damaged(s: Stance) = if (s.hits > 1) boxes[s.ordinal][s.hits - 1] else 0

    /** Hits until the next unit of this row is gone. A damaged unit always takes the next hit of its row. */
    fun remaining(s: Stance) = s.hits - (s.hits - 1 downTo 0).first { boxes[s.ordinal][it] > 0 }

    fun hit(s: Stance) {
        val taken = s.hits - remaining(s)
        boxes[s.ordinal][taken]--
        boxes[s.ordinal][taken + 1]++
    }

    fun dive() {
        val box = boxes[Stance.SUB.ordinal]
        escaped += box[1]
        box[1] = 0
    }

    val any get() = escaped > 0 || Stance.values().any { alive(it) > 0 }
    fun types() = Stance.values().filter { !it.flies && alive(it) > 0 }.map { it.unit }.toSet().size
}

/** One battle, batch by batch. Side 0 is the Axis, side 1 the Allies. */
class Battle(units: List<Map<Stance, Int>>, private val first: Int, private val port: List<Boolean>) {
    enum class Stage { AIR, SURFACE, OVER }
    class Turn(val side: Int, val dice: Int)
    class Hit(val stance: Stance, val gone: Boolean)

    val forces = units.map { Force(it) }
    var stage = Stage.AIR
        private set
    private val turns = ArrayDeque<Turn>()
    val turn get() = turns.firstOrNull()

    /** The side whose black and white dice miss in the surface stage, or null. */
    var penalised: Int? = null
        private set

    /** Dice of the current batch that still need a target. */
    private val pending = ArrayDeque<DieColor>()
    val die get() = pending.firstOrNull()

    /** The ship that is about to be hit while the defender may send an escort cruiser instead. */
    private var escorted: Stance? = null
    val defenderChooses get() = escorted != null

    /** What the last batch did. */
    val hits = mutableListOf<Hit>()

    init { start(Stage.AIR) }

    private fun start(next: Stage) {
        stage = next
        if (next == Stage.OVER) return
        val air = next == Stage.AIR
        val fought = forces.any { f -> Stance.values().any { it.flies == air && f.alive(it) > 0 } }
        if (fought) {
            val dice = forces.mapIndexed { i, f ->
                val own = Stance.values().sumOf { f.alive(it) * if (air) it.air else it.surface }
                min(MAX_DICE, own + if (!air && port[i] && Stance.values().any { it.sea && !it.flies && f.alive(it) > 0 }) 2 else 0)
            }
            if (!air) penalised = (0..1).firstOrNull { forces[it].types() < forces[1 - it].types() }
            for (from in 0 until MAX_DICE step BATCH) for (side in listOf(first, 1 - first))
                if (dice[side] > from) turns += Turn(side, min(BATCH, dice[side] - from))
        }
        if (turns.isEmpty()) start(Stage.values()[next.ordinal + 1])
    }

    /** The result of throwing the dice of [turn]. */
    fun roll(result: List<DieColor>) {
        hits.clear()
        val misses = stage == Stage.SURFACE && turn!!.side == penalised
        pending += result.filter { !misses || it < DieColor.BLACK }.sorted()
        settle()
    }

    private fun targets(die: DieColor): List<Stance> {
        val enemy = forces[1 - turn!!.side]
        return Stance.values().filter {
            it.flies == (stage == Stage.AIR) && enemy.alive(it) > 0 && when (die) {
                DieColor.BLACK -> true
                DieColor.WHITE -> it.hits > 1 && it != Stance.SUB && enemy.remaining(it) == 1
                else -> die == it.color
            }
        }
    }

    /** The rows that may take the hit of [die]. Empty means the next batch has to be rolled. */
    val options: List<Stance> get() = escorted?.let { listOf(it, Stance.CR_ESCORT) } ?: die?.let { targets(it) }.orEmpty()

    fun choose(target: Stance) {
        val enemy = forces[1 - turn!!.side]
        if (escorted == null && enemy.alive(Stance.CR_ESCORT) > 0 && target.hits == 3 && target.sea) {
            escorted = target
            return
        }
        escorted = null
        hits += Hit(target, gone = enemy.remaining(target) == 1)
        enemy.hit(target)
        pending.removeFirst()
        settle()
    }

    /** Skips dice without a target and closes the batch after the last one. */
    private fun settle() {
        while (pending.isNotEmpty() && targets(pending.first()).isEmpty()) pending.removeFirst()
        if (pending.isNotEmpty()) return
        forces[1 - turns.removeFirst().side].dive()
        if (turns.isEmpty()) start(Stage.values()[stage.ordinal + 1])
    }

    /** Most stress points per missing hit. An escort cruiser saves a ship only from its last hit. */
    fun suggestion(): Stance {
        val enemy = forces[1 - turn!!.side]
        escorted?.let { return if (enemy.remaining(it) == 1) Stance.CR_ESCORT else it }
        return options.maxByOrNull { it.unit.points.toDouble() / enemy.remaining(it) }!!
    }

    fun repairs(side: Int) = Stance.values().filter { !(port[side] && it.sea && !it.flies) }.sumOf { forces[side].damaged(it) }

    companion object {
        const val BATCH = 10
        const val MAX_DICE = 30
    }
}

/** What the player enters. */
class BattleSetup {
    var sea = false
    var first = 0
    val port = mutableListOf(false, false)
    val units = List(2) { mutableMapOf<Stance, Int>() }

    fun battle() = Battle(units.map { side -> side.filter { it.key.sea == sea } }, first, port.map { it && sea })
    val ready get() = units.all { side -> side.any { it.key.sea == sea && it.value > 0 } }
}

/** Result of many simulated battles: chances from 0 to 1 and averages per side. */
class Odds(val onlyAxis: Double, val onlyAllies: Double, val both: Double, val nobody: Double, val lost: List<Map<UnitType, Double>>, val repairs: List<Double>)

fun odds(create: () -> Battle, runs: Int = 5000, random: Random = Random()): Odds {
    val left = IntArray(4)
    val lost = List(2) { IntArray(UnitType.values().size) }
    val repairs = IntArray(2)
    repeat(runs) {
        val b = create()
        while (b.stage != Battle.Stage.OVER) {
            b.roll(List(b.turn!!.dice) { DieColor.sides[random.nextInt(12)] })
            while (b.options.isNotEmpty()) b.choose(b.suggestion())
        }
        left[(if (b.forces[0].any) 1 else 0) + if (b.forces[1].any) 2 else 0]++
        for (side in 0..1) {
            for (s in Stance.values()) lost[side][s.unit.ordinal] += b.forces[side].lost(s)
            repairs[side] += b.repairs(side)
        }
    }
    fun share(n: Int) = n.toDouble() / runs
    return Odds(share(left[1]), share(left[2]), share(left[3]), share(left[0]),
        lost.map { l -> UnitType.values().associateWith { share(l[it.ordinal]) }.filterValues { it > 0 } }, repairs.map { share(it) })
}
