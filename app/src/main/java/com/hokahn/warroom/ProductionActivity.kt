package com.hokahn.warroom

import android.widget.LinearLayout

class ProductionActivity : GameActivity(Phase.PRODUCTION, secret = true) {
    override fun fill() {
        content.nationTabs(game.nations.keys, { nation }, ::pick)
        content.text(18, bold = true) { getString(nation.label) }.setPadding(0, dp(8), 0, 0)
        if (game.morale(nation).zone >= Zone.BLUE) content.text(15, color = R.color.wr_red) { getString(R.string.zone_pay, getString(game.morale(nation).zone.label)) }
        productionPanel(content, state, nation, Rules.mayTrade(nation, game.scenario))
        footer.orientation = LinearLayout.VERTICAL
        productionResult(footer, state)
        footer.line(4) {
            button(getString(R.string.back)) { go(Phase.MORALE) }
            button(getString(R.string.finish_production), primary = true) { finishProduction(getString(R.string.not_finished)) }
        }
    }

    private fun finishProduction(title: String) {
        currentFocus?.clearFocus()
        val problems = game.nations.mapNotNull { (n, s) -> Rules.production(s).problem?.let { n to it } }
        if (problems.isEmpty()) return go(Phase.SUMMARY)
        val lines = problems.map { (n, p) -> "[nation_${n.name.lowercase()}] ${getString(n.label)}: ${getString(p, Rules.GOODS_PRICE)}" }
        choose(title, lines) { pick(problems[it].first) }
    }

    override fun timeUp() = finishProduction(getString(R.string.time_up))
}
