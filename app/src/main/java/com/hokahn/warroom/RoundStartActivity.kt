package com.hokahn.warroom

import android.content.Intent
import android.content.res.ColorStateList
import android.view.View

class RoundStartActivity : GameActivity(Phase.ROUND_START) {
    override fun onResume() {
        super.onResume()
        refresh() // territories may have changed hands
    }

    override fun fill() {
        val economy = game.uses(Part.PRODUCTION)
        val morale = game.uses(Part.MORALE)
        content.text(15, color = R.color.wr_muted) { getString(if (economy) R.string.economy_hint else R.string.start_hint) }.setPadding(0, 0, 0, dp(8))
        if (economy) content.check(getString(R.string.from_map), { game.fromMap }) { currentFocus?.clearFocus(); game.useMap(it) }
        content.nationCards(game.nations.keys.toList(), ::summary) { n ->
            val s = game.state(n)
            if (economy) {
                val oil = n != Nation.CHINA
                heading(getString(R.string.stock_heading))
                resources(R.string.stock, { s.stock }, { s.stock = it }, oil)
                heading(getString(R.string.income_heading))
                resources(R.string.income, { game.income(n) }, { game.setIncome(n, it) }, oil)
                // What the list says, so a number changed by hand is easy to see and to take back.
                val list = column {
                    text(15, color = R.color.wr_muted) {
                        getString(if (s.incomeFix == Res()) R.string.map_income else R.string.map_changed, game.mapIncome(n).rich)
                    }
                    line {
                        button(getString(R.string.territories)) {
                            startActivity(Intent(this@RoundStartActivity, TerritoryActivity::class.java).putExtra("nation", n.name))
                        }
                        val reset = button(getString(R.string.use_map)) { currentFocus?.clearFocus(); s.incomeFix = Res(); changed() }
                        onChange { reset.visibility = if (s.incomeFix == Res()) View.GONE else View.VISIBLE }
                    }
                }
                onChange { list.visibility = if (game.fromMap) View.VISIBLE else View.GONE }
                text(15, color = R.color.wr_red) { getString(R.string.red_zone) }
                    .also { tv -> onChange { tv.visibility = if (s.zone >= Zone.RED) View.VISIBLE else View.GONE } }
            }
            heading(getString(R.string.morale))
            line {
                val zone = button("") {}
                zone.setOnClickListener {
                    val options = Zone.values().map { getString(R.string.label_value, getString(it.label), getString(it.effect)) }
                    choose(getString(R.string.zone_of, getString(n.label)), options) { i ->
                        s.zone = Zone.values()[i]
                        s.disrupted = s.zone >= Zone.ORANGE
                        changed()
                    }
                }
                onChange {
                    zone.text = getString(R.string.zone_button, getString(s.zone.label))
                    zone.backgroundTintList = ColorStateList.valueOf(s.zone.color)
                }
            }
            if (morale) {
                stepper(R.drawable.ic_stress, getString(R.string.stress), getString(R.string.threshold, game.threshold(n)), get = { s.stress }) { s.stress = it }
                stepper(R.drawable.ic_medal, getString(R.string.medals_goods), get = { s.medals }) { s.medals = it }
            }
            if (morale || game.uses(Part.ORDERS)) check(getString(R.string.disrupted), { s.disrupted }) { s.disrupted = it }
        }
        footer.button(if (game.after(Phase.ROUND_START) == Phase.PLANNING) getString(R.string.start_planning) else nextLabel, primary = true) {
            currentFocus?.clearFocus()
            game.collectIncome()
            advance()
        }
    }

    private fun summary(n: Nation): String {
        val s = game.state(n)
        val income = if (s.zone >= Zone.RED) Res() else game.income(n)
        val status = listOfNotNull(
            getString(s.zone.label),
            getString(R.string.stress_of, s.stress, game.threshold(n)).takeIf { game.uses(Part.MORALE) },
            getString(R.string.order_count, game.maxOrders(n)).takeIf { game.uses(Part.ORDERS) }
        ).joinToString(" · ")
        return if (game.uses(Part.PRODUCTION)) "${(s.stock + income).rich}\n$status" else status
    }
}
