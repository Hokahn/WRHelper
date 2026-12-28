package com.hokahn.warroom

import android.widget.LinearLayout

class ProductionSummaryActivity : GameActivity(Phase.SUMMARY) {
    override fun fill() {
        for (n in game.nations.keys) content.nationReport(this, game, n, orders = false)
        footer.button(nextLabel, primary = true) { advance() }
    }
}

/** The result of one nation in one round, for the summary and for the past rounds. */
fun LinearLayout.nationReport(screen: ScreenActivity, game: GameState, n: Nation, orders: Boolean) = with(screen) {
    val s = game.state(n)
    card(sideColor(n.allied)) {
        line {
            icon(n.icon, 40)
            text(17, bold = true) { getString(n.label) }.setPadding(0, 0, dp(6), 0)
            flag(n, 16)
        }
        if (orders && game.uses(Part.ORDERS)) {
            val given = s.orders.filter { !it.empty }
            text { getString(R.string.bid_line, s.bid) }
            for (o in given) text { o.rich + if (o.status == OrderStatus.CANCELLED) " [cancel]" else "" }
        }
        val p = Rules.production(s)
        if (game.uses(Part.PRODUCTION)) {
            val bought = s.purchases.filterValues { it > 0 }.map { (u, count) -> "$count [${u.name.lowercase()}] ${screen.getString(u.label)}" } +
                if (p.goods > 0) listOf("${p.goods} [goods] " + screen.getString(R.string.civilian_goods)) else emptyList()
            if (s.repairs.total > 0) text { getString(R.string.label_value, screen.getString(R.string.repairs_heading), s.repairs.parts) }
            text { if (bought.isEmpty()) getString(R.string.nothing_bought) else getString(R.string.bought) + "\n" + bought.joinToString("\n") }
            if (s.trade != Trade.NONE) text { getString(R.string.trade_line, screen.tradeText(s.trade)) }
            text { getString(R.string.left_line, p.left.rich) }
        }
        if (game.uses(Part.MORALE)) text(color = R.color.wr_muted) {
            val m = game.morale(n)
            getString(R.string.zone_line, getString(m.zone.label), m.stress, m.medals + p.goods)
        }
    }
}
