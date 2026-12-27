package com.hokahn.warroom

import android.content.Intent
import android.os.Bundle
import kotlin.concurrent.thread
import kotlin.math.roundToInt

internal val SIDES = listOf("Axis", "Allies")

/** Enter both forces, then ask for the chances or fight it out on the dice table. */
class BattleActivity : ScreenActivity() {
    companion object {
        /** Kept until the app ends. */
        var setup = BattleSetup()
    }

    private var side = 0
    private var result: Odds? = null
    private var runId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tvTitle.text = "Battle"
        side = savedInstanceState?.getInt("side") ?: 0
        show()
        if (savedInstanceState?.getBoolean("odds") == true) calculate()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("side", side)
        outState.putBoolean("odds", result != null)
    }

    /** Every input makes the old chances wrong. */
    private fun edited(rebuild: Boolean = false) {
        runId++
        val had = result != null
        result = null
        if (rebuild || had) content.post { show() }
    }

    private fun show(): Unit = build {
        val s = setup
        content.line {
            button("Land", primary = !s.sea) { s.sea = false; edited(true) }
            button("Sea", primary = s.sea) { s.sea = true; edited(true) }
        }
        content.line(4) {
            for (i in 0..1) {
                val tab = button(SIDES[i], primary = side == i) { side = i; show() }
                onChange { tab.text = SIDES[i] + " (" + s.units[i].filterKeys { it.sea == s.sea }.values.sum() + " units)" }
            }
        }
        val units = s.units[side]
        content.card {
            for (st in Stance.values().filter { it.sea == s.sea }) stepper(st.unit.icon, st.title, "${if (st.air > 0) "air ${st.air}  " else ""}surface ${st.surface}", max = 30,
                get = { units[st] ?: 0 }) { units[st] = it; edited() }
        }
        content.card {
            check("Allies are first in turn order", { s.first == 1 }) { s.first = if (it) 1 else 0; edited() }
            if (s.sea) for (i in 0..1) check("${SIDES[i]} have port advantage", { s.port[i] }) { s.port[i] = it; edited() }
        }
        result?.let { chances(it) }
        content.text(14, color = R.color.wr_muted) { "Not covered: bombing raids, convoy raids, garrisons, troop transports, carrier losses of their fighter." }
        footer.button("Clear") { setup = BattleSetup().also { it.sea = s.sea }; edited(true) }
        footer.button("Chances", primary = true) { calculate() }
        footer.button("Roll dice", primary = true) {
            if (!setup.ready) needUnits() else {
                DiceActivity.battle = setup.battle()
                startActivity(Intent(this, DiceActivity::class.java))
            }
        }
    }

    private fun needUnits() = ask("Units missing", "Enter units for both sides first.", "OK") {}

    private fun calculate() {
        if (!setup.ready) { needUnits(); return }
        val id = ++runId
        val copy = BattleSetup().also { c ->
            c.sea = setup.sea; c.first = setup.first
            for (i in 0..1) { c.port[i] = setup.port[i]; c.units[i].putAll(setup.units[i]) }
        }
        thread {
            val o = odds({ copy.battle() })
            runOnUiThread {
                if (id == runId && !isDestroyed) {
                    result = o
                    show()
                    content.post { (content.parent as android.widget.ScrollView).smoothScrollTo(0, content.getChildAt(content.childCount - 2).top) }
                }
            }
        }
    }

    private fun chances(o: Odds) {
        fun percent(p: Double) = if (p > 0 && p < .005) "under 1 %" else if (p < 1 && p > .995) "over 99 %" else "${(p * 100).roundToInt()} %"
        fun one(v: Double) = ((v * 10).roundToInt() / 10.0).toString()
        content.card {
            text(18, bold = true) { "After this round of combat" }
            text { "Only Axis units left: *${percent(o.onlyAxis)}*" }
            text { "Only Allied units left: *${percent(o.onlyAllies)}*" }
            text { "Both sides still there: *${percent(o.both)}*" }
            text { "Nothing left: *${percent(o.nobody)}*" }
            for (i in 0..1) {
                heading("${SIDES[i]}, average losses")
                if (o.lost[i].isEmpty()) text { "None" }
                for ((unit, n) in o.lost[i]) text { "[${unit.name.lowercase()}] ${unit.label}: ${one(n)}" }
                text(color = R.color.wr_muted) { "${one(o.lost[i].entries.sumOf { it.key.points * it.value })} stress points lost, ${one(o.repairs[i])} units to repair" }
            }
            text(14, color = R.color.wr_muted) { "5000 simulated battles. Hits go to the most stress points." }.setPadding(0, dp(8), 0, 0)
        }
    }
}
