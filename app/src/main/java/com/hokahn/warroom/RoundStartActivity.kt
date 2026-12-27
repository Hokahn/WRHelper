package com.hokahn.warroom

import android.view.View

class RoundStartActivity : GameActivity(Phase.ROUND_START) {
    override fun fill() {
        content.text(15, color = R.color.wr_muted) { "Tap a nation to enter resources and morale. Both are optional." }.setPadding(0, 0, 0, dp(8))
        content.nationCards(game.nations.keys.toList(), ::summary) { n ->
            val s = game.state(n)
            val oil = n != Nation.CHINA
            heading("Resources in stock")
            resources("Stock", { s.stock }, { s.stock = it }, oil)
            heading("Income per round, kept for later rounds")
            resources("Income", { s.income }, { s.income = it }, oil)
            text(15, color = R.color.wr_red) { "[warning] Red zone: no income this round" }.also { tv -> onChange { tv.visibility = if (s.zone >= Zone.RED) View.VISIBLE else View.GONE } }
            heading("Morale")
            line {
                val zone = button("") {}
                zone.setOnClickListener {
                    choose("Zone of ${n.label}", Zone.values().map { "${it.label}: ${it.effect.lowercase()}" }) { i ->
                        s.zone = Zone.values()[i]
                        s.disrupted = s.zone >= Zone.ORANGE
                        changed()
                    }
                }
                onChange {
                    zone.text = "Zone: ${s.zone.label}"
                    zone.backgroundTintList = android.content.res.ColorStateList.valueOf(s.zone.color)
                }
            }
            stepper(R.drawable.ic_stress, "Stress", "Threshold ${game.threshold(n)}", get = { s.stress }) { s.stress = it }
            stepper(R.drawable.ic_medal, "Medals and goods", get = { s.medals }) { s.medals = it }
            check("Supply disrupted, 3 fewer orders", { s.disrupted }) { s.disrupted = it }
        }
        footer.button("Start planning", primary = true) {
            currentFocus?.clearFocus()
            game.collectIncome()
            go(Phase.PLANNING)
        }
    }

    private fun summary(n: Nation): String {
        val s = game.state(n)
        val income = if (s.zone >= Zone.RED) Res() else s.income
        return "${(s.stock + income).rich}\n${s.zone.label}, stress ${s.stress} of ${game.threshold(n)}, ${game.maxOrders(n)} orders"
    }
}
