package com.hokahn.warroom

import android.os.Bundle
import android.widget.LinearLayout
import java.util.Random

/** The dice table: a whole battle batch by batch, or just some dice. */
class DiceActivity : ScreenActivity() {
    companion object {
        /** The running battle, or null for free throwing. Both survive turning the phone. */
        var battle: Battle? = null
        private val table = DiceTable(7.0, 5.0, Random())
        private var forBattle: Any? = Unit
        private var count = 3
        private var thrown = emptyList<DieColor>()
        private var waiting = false
    }

    private lateinit var view: DiceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra("free", false)) battle = null
        val b = battle
        if (forBattle !== b) {
            forBattle = b
            thrown = emptyList()
            waiting = false
            prepare()
        }
        tvTitle.text = if (b == null) "Dice" else "Battle"
        show()
    }

    /** Puts as many dice on the table as the next throw needs. */
    private fun prepare() {
        val n = battle?.let { it.turn?.dice ?: 0 } ?: count
        if (table.dice.size != n) table.setCount(n)
    }

    override fun onPause() {
        super.onPause()
        if (::view.isInitialized) waiting = view.waiting
    }

    /** Also sets out the right number of dice, so a throw by finger never uses those of the batch before. */
    private fun canThrow(): Boolean {
        val ok = battle?.let { it.turn != null && it.options.isEmpty() } ?: true
        if (ok) prepare()
        return ok
    }

    private fun read() {
        thrown = table.dice.map { it.color }
        battle?.roll(thrown)
        show()
    }

    private fun summary(colors: List<DieColor>) = DieColor.values().map { c -> c to colors.count { it == c } }.filter { it.second > 0 }.joinToString(", ") { "${it.second} ${it.first.label}" }

    private fun show(): Unit = build {
        val b = battle
        val status = content.column { }
        view = DiceView(this@DiceActivity, table, ::canThrow, thrown = {
            thrown = emptyList()
            status.removeAllViews()
            status.text(18, bold = true) { "Rolling" }
        }, settled = ::read)
        view.waiting = waiting || table.rolling
        waiting = false // handed to the view, or a later rebuild would read the same throw again
        content.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(if (landscape) 180 else 300)).apply { topMargin = dp(8); bottomMargin = dp(8) })

        if (b == null) {
            status.stepper(R.drawable.ic_open, "Dice", max = 10, get = { count }) { if (!view.waiting) { count = maxOf(1, it); prepare(); thrown = emptyList(); view.invalidate() } }
            content.text(18, bold = true) { if (thrown.isEmpty()) "Drag on the table or press the button" else summary(thrown) }
            footer.button("Back") { finish() }
            footer.button("Roll", primary = true) { view.throwDice() }
            return@build
        }

        val turn = b.turn
        val die = b.die
        if (turn != null) status.text(18, bold = true) {
            val who = if (die == null) "${SIDES[turn.side]} roll ${turn.dice} dice" else "${SIDES[turn.side]} assign hits"
            "${if (b.stage == Battle.Stage.AIR) "Air battle" else "Surface battle"}: $who"
        } else status.text(18, bold = true) { "Battle over" }
        if (turn != null && b.stage == Battle.Stage.SURFACE && b.penalised == turn.side) status.text(14, color = R.color.wr_red) { "[warning] Fewer unit types: black and white miss" }

        if (thrown.isNotEmpty()) content.text { "Thrown: ${summary(thrown)}" }
        if (die != null) content.card {
            text(bold = true) { if (b.defenderChooses) "${SIDES[1 - turn!!.side]}: may an escort cruiser take the hit?" else "${die.label.replaceFirstChar { it.uppercase() }} hit. Which unit takes it?" }
            val best = b.suggestion()
            for (s in b.options) line {
                button(s.title, primary = s == best) { b.choose(s); show() }.text = rich("[${s.unit.name.lowercase()}]  ${s.title}", 16)
            }
            line { button("Assign the rest as suggested") { while (b.options.isNotEmpty()) b.choose(b.suggestion()); show() } }
        }
        if (b.hits.isNotEmpty()) content.card {
            for ((s, list) in b.hits.groupBy { it.stance }) text { "[${s.unit.name.lowercase()}] ${s.title}: ${list.size} hit" + (if (list.size > 1) "s" else "") + list.count { it.gone }.let { if (it > 0) ", $it lost" else "" } }
        }
        else if (thrown.isNotEmpty() && die == null) content.text { "No hits" }
        for (i in 0..1) content.card {
            text(bold = true) { SIDES[i] }
            val f = b.forces[i]
            for (s in Stance.values()) if (f.alive(s) + f.lost(s) > 0) text { "[${s.unit.name.lowercase()}] ${s.title}: ${f.alive(s)} left" + (if (f.damaged(s) > 0) ", ${f.damaged(s)} damaged" else "") + (if (f.lost(s) > 0) ", ${f.lost(s)} lost" else "") }
            if (f.escaped > 0) text { "[ss] Submarines escaped: ${f.escaped}" }
            if (turn == null && b.repairs(i) > 0) text(color = R.color.wr_muted) { "Repairs: 1 resource for each of ${b.repairs(i)} damaged units" }
        }
        footer.button("Back") { finish() }
        if (turn != null && die == null) footer.button("Roll ${turn.dice} dice", primary = true) { view.throwDice() }
    }
}
