package com.hokahn.warroom

import android.widget.LinearLayout

class ProductionActivity : GameActivity(Phase.PRODUCTION, secret = true) {
    override fun fill() {
        content.nationTabs(game.nations.keys, { nation }, ::pick)
        content.text(18, bold = true) { nation.label }.setPadding(0, dp(8), 0, 0)
        if (game.morale(nation).zone >= Zone.BLUE) content.text(15, color = R.color.wr_red) { "[warning] ${game.morale(nation).zone.label} zone: pay 3 resources first" }
        productionPanel(content, state, nation, Rules.mayTrade(nation, game.scenario))
        footer.orientation = LinearLayout.VERTICAL
        productionResult(footer, state)
        footer.line(4) {
            button("Back") { go(Phase.MORALE) }
            button("Finish production", primary = true) { finishProduction("Production is not finished") }
        }
    }

    private fun finishProduction(title: String) {
        currentFocus?.clearFocus()
        val problems = game.nations.mapNotNull { (n, s) -> Rules.production(s).problem?.let { n to it } }
        if (problems.isEmpty()) return go(Phase.SUMMARY)
        choose(title, problems.map { (n, p) -> "[nation_${n.name.lowercase()}] ${n.label}: $p" }) { pick(problems[it].first) }
    }

    override fun timeUp() = finishProduction("Time is up")
}
