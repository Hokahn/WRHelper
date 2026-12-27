package com.hokahn.warroom

import android.widget.LinearLayout

class ProductionSummaryActivity : GameActivity(Phase.SUMMARY) {
    override fun fill() {
        for (n in game.nations.keys) content.nationReport(this, game, n, orders = false)
        footer.button("Back") { go(Phase.PRODUCTION) }
        footer.button("Start round ${game.round + 1}", primary = true) {
            game = game.nextRound()
            GameData.activate(this, game)
            go(Phase.ROUND_START)
        }
    }
}

/** The result of one nation in one round, for the summary and for the past rounds. */
fun LinearLayout.nationReport(screen: ScreenActivity, game: GameState, n: Nation, orders: Boolean) = with(screen) {
    val s = game.state(n)
    card {
        line {
            icon(n.icon, 40)
            text(17, bold = true) { n.label }
        }
        if (orders) {
            val given = s.orders.filter { !it.empty }
            text { "Bid ${s.bid} [oil]" }
            for (o in given) text { o.rich + if (o.status == OrderStatus.CANCELLED) " [cancel]" else "" }
        }
        val p = Rules.production(s)
        val m = game.morale(n)
        val bought = s.purchases.filterValues { it > 0 }.map { (u, count) -> "$count [${u.name.lowercase()}] ${u.label}" } +
            if (p.goods > 0) listOf("${p.goods} [goods] Civilian goods") else emptyList()
        text { if (bought.isEmpty()) "Nothing bought" else "Bought\n" + bought.joinToString("\n") }
        if (s.trade != Trade.NONE) text { "Trade ${s.trade.label}" }
        text { "Left  ${p.left.rich}" }
        text(color = R.color.wr_muted) { "${m.zone.label} zone, stress ${m.stress}, ${m.medals + p.goods} [medal]" }
    }
}
