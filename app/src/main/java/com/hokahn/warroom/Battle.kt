package com.hokahn.warroom

import java.util.Random
import kotlin.math.min

// Combat without Android code, checked by BattleTest. Sources and reasons: docs/DECISIONS.md

/** The colours in the order in which hits are resolved. [faces] of the twelve sides show the colour. */
enum class DieColor(val label: Int, val icon: Int, val faces: Int, val argb: Int) {
    YELLOW(R.string.die_yellow, R.drawable.ic_die_yellow, 4, 0xFFF2B91D.toInt()),
    BLUE(R.string.die_blue, R.drawable.ic_die_blue, 3, 0xFF2F62C4.toInt()),
    GREEN(R.string.die_green, R.drawable.ic_die_green, 2, 0xFF3C9A50.toInt()),
    RED(R.string.die_red, R.drawable.ic_die_red, 1, 0xFFC8322B.toInt()),
    BLACK(R.string.die_black, R.drawable.ic_die_black, 1, 0xFF2A2A2A.toInt()),
    WHITE(R.string.die_white, R.drawable.ic_die_white, 1, 0xFFF6F3EA.toInt());

    companion object {
        /** One entry per side of the die. */
        val sides = values().flatMap { c -> List(c.faces) { c } }
    }
}

/** A row of the battle board. [air] and [surface] are dice per unit, [hits] is what one unit takes until it is gone. */
enum class Stance(val unit: UnitType, val label: Int, val sea: Boolean, val air: Int, val surface: Int, val hits: Int = 2) {
    INF_OFFENSIVE(UnitType.INF, R.string.stance_offensive, false, 0, 2, 1),
    INF_DEFENSIVE(UnitType.INF, R.string.stance_defensive, false, 0, 1),
    ART_GROUND(UnitType.ART, R.string.stance_ground, false, 0, 2),
    ART_AIR(UnitType.ART, R.string.stance_anti_air, false, 2, 1),
    ARM_OFFENSIVE(UnitType.ARM, R.string.stance_offensive, false, 0, 4),
    ARM_DEFENSIVE(UnitType.ARM, R.string.stance_defensive, false, 1, 2, 3),
    FTR_GROUND(UnitType.FTR, R.string.stance_ground, false, 0, 3),
    FTR_AIR(UnitType.FTR, R.string.stance_air, false, 3, 0),
    BMR_GROUND(UnitType.BMR, R.string.stance_air_ground, false, 1, 4),
    BMR_STRATEGIC(UnitType.BMR, R.string.stance_strategic, false, 1, 0),
    SUB(UnitType.SS, 0, true, 0, 2),
    CR_OFFENSIVE(UnitType.CR, R.string.stance_offensive, true, 1, 3),
    CR_ESCORT(UnitType.CR, R.string.stance_escort, true, 2, 2),
    CV_OFFENSIVE(UnitType.CV, R.string.stance_offensive, true, 1, 2, 3),
    CV_AIR(UnitType.CV, R.string.stance_anti_air, true, 2, 1, 3),
    BB_OFFENSIVE(UnitType.BB, R.string.stance_offensive, true, 1, 4, 3),
    BB_AIR(UnitType.BB, R.string.stance_anti_air, true, 2, 3, 3),
    SEA_FTR_SURFACE(UnitType.FTR, R.string.stance_surface, true, 0, 3),
    SEA_FTR_AIR(UnitType.FTR, R.string.stance_air, true, 3, 0),
    SEA_BMR(UnitType.BMR, 0, true, 1, 3);

    val flies = unit == UnitType.FTR || unit == UnitType.BMR
    val color = when (unit) {
        UnitType.INF, UnitType.SS -> DieColor.YELLOW
        UnitType.ART, UnitType.CR -> DieColor.BLUE
        UnitType.ARM, UnitType.FTR, UnitType.CV -> DieColor.GREEN
        else -> DieColor.RED
    }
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

    /** Dice have been thrown, so starting another battle would lose something. */
    var started = false
        private set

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
        started = true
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

    fun copy() = BattleSetup().also { c ->
        c.sea = sea
        c.first = first
        for (i in 0..1) {
            c.port[i] = port[i]
            c.units[i].putAll(units[i])
        }
    }

    /** The battle as one line of text, to send and to read back. Stance names, so new stances do not break old codes. */
    fun code() = (listOf("WR1", if (sea) "sea" else "land", "$first", port.joinToString("") { if (it) "1" else "0" }) +
        units.map { side -> side.filter { it.key.sea == sea && it.value > 0 }.entries.joinToString(",") { "${it.key.name}:${it.value}" } }).joinToString(";")

    companion object {
        private val CODE = Regex("""WR1;[A-Za-z0-9_:,;]*""")

        /** Finds a code in [text]. Null if there is none or if it is broken: no units are dropped in silence. */
        fun parse(text: String): BattleSetup? {
            val parts = CODE.find(text)?.value?.split(";") ?: return null
            if (parts.size != 6 || parts[1] !in listOf("land", "sea") || parts[2] !in listOf("0", "1") || !parts[3].matches(Regex("[01]{2}"))) return null
            val setup = BattleSetup()
            setup.sea = parts[1] == "sea"
            setup.first = parts[2].toInt()
            for (i in 0..1) {
                setup.port[i] = parts[3][i] == '1'
                for (entry in parts[4 + i].split(",").filter { it.isNotEmpty() }) {
                    val stance = Stance.values().find { it.sea == setup.sea && it.name == entry.substringBefore(":") } ?: return null
                    val n = entry.substringAfter(":", "").toIntOrNull() ?: return null
                    setup.units[i][stance] = n.coerceIn(0, Battle.MAX_DICE)
                }
            }
            return setup
        }
    }
}

/** Result of many simulated battles: chances from 0 to 1 and averages per side. */
class Odds(val onlyAxis: Double, val onlyAllies: Double, val both: Double, val nobody: Double, val lost: List<Map<UnitType, Double>>, val repairs: List<Double>)

fun stressPoints(lost: Map<UnitType, Double>) = lost.entries.sumOf { it.key.points * it.value }

/** Oil, iron and OSR it takes to build the lost units again. A convoy cannot be built. */
fun lostCost(lost: Map<UnitType, Double>): List<Double> =
    listOf(Res::oil, Res::iron, Res::osr).map { part -> lost.entries.sumOf { part(it.key.cost) * it.value } }

/** Stress points the other side loses minus the own ones, on average. */
fun Odds.trade(side: Int) = stressPoints(lost[1 - side]) - stressPoints(lost[side])

/** Stances of one unit type that can stand in for each other. Strategic bombers stay where they are: they raid. */
private val SPLITS = Stance.values().filter { it != Stance.BMR_STRATEGIC }.groupBy { it.sea to it.unit }.values.filter { it.size == 2 }

/**
 * The best way found to split the units of [side] over their stances, against the other side as entered.
 * Tries every split of one unit type after the other until nothing gets better. All plans see the same dice.
 */
fun bestStances(setup: BattleSetup, side: Int, runs: Int = 600, cancelled: () -> Boolean = { false }): BattleSetup {
    val plan = setup.copy()
    val units = plan.units[side]
    fun score() = odds({ plan.battle() }, runs, Random(1)).trade(side)
    var best = score()
    repeat(3) {
        var better = false
        for ((a, b) in SPLITS) {
            val n = (units[a] ?: 0) + (units[b] ?: 0)
            if (a.sea != plan.sea || n == 0) continue
            var chosen = units[a] ?: 0
            for (k in 0..n) {
                if (cancelled()) return plan
                units[a] = k
                units[b] = n - k
                val score = score()
                if (score > best + 1e-9) {
                    best = score
                    chosen = k
                    better = true
                }
            }
            units[a] = chosen
            units[b] = n - chosen
        }
        if (!better) return plan
    }
    return plan
}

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
