package com.hokahn.warroom

import android.widget.LinearLayout

/** Bombing: what a die colour destroys while it is under construction, with its icon and text. */
internal val CONSTRUCTION = mapOf(
    DieColor.YELLOW to (R.drawable.ic_inf to R.string.cons_yellow),
    DieColor.BLUE to (R.drawable.ic_art to R.string.cons_blue),
    DieColor.GREEN to (R.drawable.ic_arm to R.string.cons_green),
    DieColor.RED to (R.drawable.ic_bmr to R.string.cons_red)
)

/** Convoy: the cargo a die colour stands for. */
private val CARGO = mapOf(
    DieColor.YELLOW to (R.drawable.ic_osr to R.string.res_osr),
    DieColor.BLUE to (R.drawable.ic_iron to R.string.res_iron),
    DieColor.RED to (R.drawable.ic_oil to R.string.res_oil)
)

/** The inputs of a raid. [edited] is told whether the screen has to be built again. */
fun ScreenActivity.raidPanel(parent: LinearLayout, s: RaidSetup, edited: (Boolean) -> Unit, pick: () -> Unit) = parent.run {
    fun kind(convoy: Boolean) {
        s.convoy = convoy
        s.targets.clear()
        edited(true)
    }
    line(4) {
        button(getString(R.string.bombing_raid), primary = !s.convoy) { kind(false) }
        button(getString(R.string.convoy_raid), primary = s.convoy) { kind(true) }
    }
    card {
        if (s.convoy) stepper(R.drawable.ic_cmd_sea, getString(R.string.raiders), getString(R.string.one_each_die), max = 30, get = { s.units }) { s.units = it; edited(false) }
        else stepper(R.drawable.ic_bmr, getString(R.string.bombers), getString(R.string.four_each), max = 30, get = { s.units }) { s.units = it; edited(false) }
        if (s.convoy) check(getString(R.string.coastal), { s.coastal }) { s.coastal = it; edited(true) }
    }
    if (!s.convoy || s.coastal) card {
        text(15, color = R.color.wr_muted) { getString(R.string.loss_limit) }
        resources(R.string.limit, { s.limit }, { s.limit = it; edited(false) })
        line { button(getString(R.string.pick_territory)) { pick() } }
    }
    card {
        heading(getString(if (s.convoy) R.string.ships_in_convoy else R.string.under_construction))
        for ((color, look) in if (s.convoy) CARGO else CONSTRUCTION) {
            val name = if (s.convoy) getString(R.string.ships_named, getString(look.second)) else getString(look.second)
            stepper(look.first, name, max = 30, get = { s.targets[color] ?: 0 }) { s.targets[color] = it; edited(false) }
        }
    }
}
