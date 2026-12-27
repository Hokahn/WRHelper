package com.hokahn.warroom

import android.widget.LinearLayout

/** Resources, trade, units and civilian goods. Used by the production phase and by the calculator ([nation] is null there). */
fun ScreenActivity.productionPanel(parent: LinearLayout, s: NationState, nation: Nation?, trade: Boolean) = parent.run {
    val oil = nation != Nation.CHINA
    heading("Resources before trade")
    resources("Available", { s.calculated + s.adjust }, { s.adjust = it - s.calculated }, oil)
    if (nation != null) text(14, color = R.color.wr_muted) {
        "Stock ${s.stock.rich}\nIncome ${s.collected.rich}" + if (s.bid > 0) "\nBid ${s.bid} [oil]" else ""
    }
    if (trade) line(8) {
        text { "Trade" }
        val b = button("") {}
        b.setOnClickListener {
            choose("Trade", Trade.values().map { it.label }) { i ->
                s.trade = Trade.values()[i]
                refresh()
            }
        }
        live { b.text = rich(s.trade.label, 16) }
    }
    heading("Units")
    for (u in UnitType.buyable) if (Rules.canBuild(nation, u)) {
        val c = u.cost
        val cost = listOf(c.oil to "oil", c.iron to "iron", c.osr to "osr").filter { it.first > 0 }.joinToString("  ") { "${it.first} [${it.second}]" }
        stepper(u.icon, u.label, cost, get = { s.purchases[u] ?: 0 }) { s.purchases[u] = it }
    }
    heading("Civilian goods, any ${Rules.GOODS_PRICE} resources each")
    resources("Goods", { s.goodsPaid }, { s.goodsPaid = it }, oil)
    text {
        val paid = s.goodsPaid.total
        val missing = (Rules.GOODS_PRICE - paid % Rules.GOODS_PRICE) % Rules.GOODS_PRICE
        "${paid / Rules.GOODS_PRICE} [goods]" + if (missing > 0) "  *$missing more for the next one*" else ""
    }
}

/** What is left, always visible above the buttons. */
fun ScreenActivity.productionResult(parent: LinearLayout, s: NationState) = parent.run {
    val tv = text(18, bold = true) { "" }
    live {
        val p = Rules.production(s)
        tv.text = rich("Left  ${p.left.rich}" + (p.problem?.let { "\n[warning] $it" } ?: ""), 18)
        tv.setTextColor(getColor(if (p.problem == null) R.color.wr_text else R.color.wr_red))
    }
}
