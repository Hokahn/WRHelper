package com.hokahn.warroom

import android.widget.LinearLayout

/** Resources, trade, units and civilian goods. Used by the production phase and by the calculator ([nation] is null there). */
fun ScreenActivity.productionPanel(parent: LinearLayout, s: NationState, nation: Nation?, trade: Boolean) = parent.run {
    val oil = nation != Nation.CHINA
    // Damaged units are repaired after the battle, so before any trade. The calculator has no battle.
    if (nation != null) {
        heading(getString(R.string.repairs_heading))
        resources(R.string.repairs_heading, { s.repairs }, { s.repairs = it }, oil)
    }
    heading(getString(R.string.before_trade))
    resources(R.string.available, { s.calculated + s.adjust }, { s.adjust = it - s.calculated }, oil)
    if (nation != null) text(14, color = R.color.wr_muted) {
        getString(R.string.stock_line, s.stock.rich) + "\n" + getString(R.string.income_line, s.collected.rich) +
            if (s.bid > 0) "\n" + getString(R.string.bid_line, s.bid) else ""
    }
    if (trade) line(8) {
        text { getString(R.string.trade) }
        val b = button("") {}
        b.setOnClickListener {
            choose(getString(R.string.trade), Trade.values().map { tradeText(it) }) { i ->
                s.trade = Trade.values()[i]
                refresh()
            }
        }
        live { b.text = rich(tradeText(s.trade), 16) }
    }
    heading(getString(R.string.units))
    for (u in UnitType.buyable) if (Rules.canBuild(nation, u)) stepper(u.icon, getString(u.label), u.cost.parts, get = { s.purchases[u] ?: 0 }) { s.purchases[u] = it }
    heading(getString(R.string.goods_heading, Rules.GOODS_PRICE))
    resources(R.string.goods, { s.goodsPaid }, { s.goodsPaid = it }, oil)
    text {
        val paid = s.goodsPaid.total
        val missing = (Rules.GOODS_PRICE - paid % Rules.GOODS_PRICE) % Rules.GOODS_PRICE
        "${paid / Rules.GOODS_PRICE} [goods]" + if (missing > 0) "  " + getString(R.string.goods_missing, missing) else ""
    }
}

/** What is left, always visible above the buttons. */
fun ScreenActivity.productionResult(parent: LinearLayout, s: NationState) = parent.run {
    val tv = text(18, bold = true) { "" }
    live {
        val p = Rules.production(s)
        tv.text = rich(getString(R.string.left_line, p.left.rich) + (p.problem?.let { "\n[warning] " + getString(it, Rules.GOODS_PRICE) } ?: ""), 18)
        tv.setTextColor(getColor(if (p.problem == null) R.color.wr_text else R.color.wr_red))
    }
}
