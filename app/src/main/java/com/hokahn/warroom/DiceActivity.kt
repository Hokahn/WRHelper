package com.hokahn.warroom

import android.os.Bundle
import android.widget.LinearLayout
import java.util.Random

/** The dice table: a whole battle batch by batch, a raid, or just some dice. */
class DiceActivity : ScreenActivity() {
    /** What lies on one table. Free dice, battle and raid each have their own, so looking at one does not disturb the others. */
    private class Tray {
        val table = DiceTable(7.0, 5.0, Random())
        var game: Any? = null // the battle or raid these dice belong to
        var thrown = emptyList<DieColor>()
        /** The side that threw them in a battle. The table already wears the colour of the side that throws next. */
        var by: Int? = null
        var waiting = false
    }

    companion object {
        /** The last battle and the last raid. Both survive turning the phone and throwing free dice. */
        var battle: Battle? = null
        var raid: Raid? = null
        private val freeTray = Tray()
        private val battleTray = Tray()
        private val raidTray = Tray()
        private var count = 3
    }

    private lateinit var view: DiceView

    /** "free", "raid", or nothing for the battle. */
    private val mode get() = intent.getStringExtra("mode")
    private val fight get() = if (mode == null) battle else null
    private val bombing get() = if (mode == "raid") raid else null
    private val tray get() = if (fight != null) battleTray else if (bombing != null) raidTray else freeTray

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val game: Any = fight ?: bombing ?: Unit
        if (tray.game !== game) {
            tray.game = game
            tray.thrown = emptyList()
            tray.waiting = false
            tray.table.setCount(needed())
        }
        prepare()
        val r = bombing
        tvTitle.text = getString(
            when {
                fight != null -> R.string.battle
                r == null -> R.string.dice
                r.setup.convoy -> R.string.convoy_title
                else -> R.string.bombing_title
            }
        )
        show()
    }

    private fun needed() = fight?.let { it.turn?.dice ?: 0 } ?: bombing?.next ?: count

    /** Puts as many dice on the table as the next throw needs. */
    private fun prepare() {
        val n = needed()
        if (tray.table.dice.size != n) tray.table.setCount(n)
    }

    override fun onPause() {
        super.onPause()
        if (::view.isInitialized) tray.waiting = view.waiting
    }

    /** Also sets out the right number of dice, so a throw by finger never uses those of the batch before. */
    private fun canThrow(): Boolean {
        val ok = fight?.let { it.turn != null && it.options.isEmpty() } ?: bombing?.let { it.next > 0 } ?: true
        if (ok) prepare()
        return ok
    }

    private fun read() {
        tray.thrown = tray.table.dice.map { it.color }
        tray.by = fight?.turn?.side
        fight?.roll(tray.thrown)
        bombing?.roll(tray.thrown)
        show()
    }

    private fun summary(colors: List<DieColor>) =
        DieColor.values().map { c -> c to colors.count { it == c } }.filter { it.second > 0 }.joinToString(", ") { "${dieMark(it.first)}\u00A0${it.second}\u00A0${colorWord(it.first)}" }

    /** The little die with this colour on top. */
    private fun dieMark(c: DieColor) = "[die_${c.name.lowercase()}]"

    /** "3 yellow" in the list, "3 Gelb" in German where nouns keep their capital. */
    private fun colorWord(c: DieColor) = getString(c.label).let { if (resources.getBoolean(R.bool.lowercase_die_words)) it.lowercase() else it }

    private fun rollLabel(dice: Int) = resources.getQuantityString(R.plurals.roll_n, dice, dice)

    private fun show(): Unit = build {
        val b = fight
        val r = bombing
        val turnSide = b?.turn?.side
        sideLook(turnSide?.let { it == 1 })
        val felt = getColor(when (turnSide) { 0 -> R.color.wr_axis_felt; 1 -> R.color.wr_allies_felt; else -> R.color.wr_felt })
        val status = content.column { }
        view = DiceView(this@DiceActivity, tray.table, felt, ::canThrow, thrown = {
            tray.thrown = emptyList()
            status.removeAllViews()
            status.text(18, bold = true) { getString(R.string.rolling) }
            refresh()
        }, settled = ::read)
        view.waiting = tray.waiting || tray.table.rolling
        tray.waiting = false // handed to the view, or a later rebuild would read the same throw again
        content.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(if (landscape) 180 else 300)).apply { topMargin = dp(8); bottomMargin = dp(8) })

        when {
            b != null -> battleBelow(b, status)
            r != null -> raidBelow(r, status)
            else -> freeBelow(status)
        }
    }

    private fun freeBelow(status: LinearLayout) {
        status.stepper(R.drawable.ic_dice, getString(R.string.dice), max = 10, get = { count }) {
            if (!view.waiting) { count = maxOf(1, it); prepare(); tray.thrown = emptyList(); view.invalidate() }
        }
        content.text(18, bold = true) { if (tray.thrown.isEmpty()) "" else summary(tray.thrown) }
        footer.button(getString(R.string.roll), primary = true) { view.throwDice() }
    }

    private fun raidBelow(r: Raid, status: LinearLayout) {
        val s = r.setup
        status.text(18, bold = true) {
            when {
                r.next == 0 -> getString(R.string.raid_over)
                s.convoy -> "${getString(R.string.dice)}: ${r.thrown.size} / ${s.dice}"
                else -> getString(R.string.bomber_of, r.thrown.size / 4 + 1, s.units)
            }
        }
        if (tray.thrown.isNotEmpty()) content.text { if (tray.thrown.isEmpty()) "" else getString(R.string.thrown, summary(tray.thrown)) }
        content.card {
            val damage = r.damage()
            if (damage.none) text { getString(R.string.no_damage) }
            if (damage.lost.total > 0) text(18, bold = true) { getString(R.string.lost_resources, damage.lost.parts) }
            if (damage.destroyed.isNotEmpty()) {
                heading(getString(R.string.destroyed))
                for ((color, n) in damage.destroyed) text { getString(R.string.label_value, getString(CONSTRUCTION.getValue(color).second), "$n") }
            }
            if (damage.bombs > 0) text { getString(R.string.bomb_tokens, damage.bombs) }
        }
        if (r.next > 0) footer.button(rollLabel(r.next), primary = true) { view.throwDice() }
    }

    private fun battleBelow(b: Battle, status: LinearLayout) {
        val turn = b.turn
        val die = b.die
        if (turn != null) status.text(18, bold = true) {
            val who = if (die == null) resources.getQuantityString(R.plurals.who_rolls, turn.dice, side(turn.side), turn.dice) else getString(R.string.who_assigns, side(turn.side))
            getString(R.string.label_value, getString(if (b.stage == Battle.Stage.AIR) R.string.air_battle else R.string.surface_battle), who)
        } else status.text(18, bold = true) { getString(R.string.battle_over) }
        if (turn != null) status.line(4) { sideFlags(turn.side == 1) }
        if (turn != null && b.stage == Battle.Stage.SURFACE && b.penalised == turn.side) status.text(14, color = R.color.wr_red) { getString(R.string.fewer_types) }

        val by = tray.by
        // empty while the next dice are in the air, or the name of the side before would stand there alone
        if (tray.thrown.isNotEmpty() && by != null) content.text { if (tray.thrown.isEmpty()) "" else getString(R.string.label_value, side(by), summary(tray.thrown)) }
        if (die != null) content.card {
            text(bold = true) {
                if (b.defenderChooses) getString(R.string.escort_question, side(1 - turn!!.side)) else getString(R.string.hit_question, "${dieMark(die)}\u00A0${getString(die.label)}")
            }
            val best = b.suggestion()
            for (s in b.options) line {
                button(stanceTitle(s), primary = s == best) { b.choose(s); show() }.text = rich("[${s.unit.name.lowercase()}]  ${stanceTitle(s)}", 16)
            }
            line { button(getString(R.string.assign_rest)) { while (b.options.isNotEmpty()) b.choose(b.suggestion()); show() } }
        }
        if (b.hits.isNotEmpty()) content.card {
            for ((s, list) in b.hits.groupBy { it.stance }) text {
                val lost = list.count { it.gone }
                "[${s.unit.name.lowercase()}] ${stanceTitle(s)}: " + resources.getQuantityString(R.plurals.hits, list.size, list.size) +
                    if (lost > 0) ", " + getString(R.string.lost_count, lost) else ""
            }
        }
        else if (tray.thrown.isNotEmpty() && die == null) content.text { getString(R.string.no_hits) }
        for (i in 0..1) content.card {
            text(bold = true) { side(i) }
            val f = b.forces[i]
            for (s in Stance.values()) if (f.alive(s) + f.lost(s) > 0) text {
                "[${s.unit.name.lowercase()}] ${stanceTitle(s)}: " + getString(R.string.left_count, f.alive(s)) +
                    (if (f.damaged(s) > 0) ", " + getString(R.string.damaged_count, f.damaged(s)) else "") +
                    (if (f.lost(s) > 0) ", " + getString(R.string.lost_count, f.lost(s)) else "")
            }
            if (f.escaped > 0) text { getString(R.string.subs_escaped, f.escaped) }
            val cost = Stance.values().fold(Res()) { sum, s -> sum + s.unit.cost * f.lost(s) }
            if (turn == null && cost.total > 0) text { getString(R.string.label_value, getString(R.string.costs), cost.parts) }
            if (turn == null && b.repairs(i) > 0) text(color = R.color.wr_muted) { getString(R.string.repairs, b.repairs(i)) }
        }
        if (turn == null) for (i in 0..1) {
            val bombers = b.forces[i].alive(Stance.BMR_STRATEGIC)
            if (bombers > 0) content.line {
                button(getString(R.string.label_value, side(i), getString(R.string.raid_with, bombers))) { BattleActivity.raidWith(bombers); finish() }
            }
        }
        if (turn != null && die == null) footer.button(rollLabel(turn.dice), primary = true) { view.throwDice() }
    }
}
