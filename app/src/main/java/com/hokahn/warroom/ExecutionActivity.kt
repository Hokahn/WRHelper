package com.hokahn.warroom

import android.view.View
import android.widget.LinearLayout

class ExecutionActivity : GameActivity(Phase.MOVEMENT) {
    override fun fill() {
        content.text(15, color = R.color.wr_muted) { "Highest bid first, equal bids drawn. Tap a nation when its turn comes." }.setPadding(0, 0, 0, dp(8))
        content.nationCards(game.turnOrder, ::summary) { n ->
            val s = game.state(n)
            line {
                text(15, 1f, R.color.wr_muted) { "Place in turn order" }
                iconButton(R.drawable.ic_up, "Move ${n.label} up") { move(n, -1) }
                iconButton(R.drawable.ic_down, "Move ${n.label} down") { move(n, 1) }
            }
            val used = s.orders.indices.filter { !s.orders[it].empty }
            if (used.isEmpty()) text { "No orders" }
            val hints = Rules.orderHints(n, s.orders)
            for (i in used) order(s, i, hints[i])
        }
        footer.button("Morale", primary = true) {
            val open = game.nations.values.sumOf { s -> s.orders.count { !it.empty && it.status == OrderStatus.OPEN } }
            if (open == 0) go(Phase.MORALE) else ask("Go to morale", "Orders still open: $open", "Continue") { go(Phase.MORALE) }
        }
    }

    private fun LinearLayout.order(s: NationState, i: Int, hint: String?) {
        val row = line {
            minimumHeight = dp(48)
            text(18, 1f) { "${i + 1}.  ${s.orders[i].rich}" + (hint?.let { "\n[warning] $it" } ?: "") }
            text(15) {
                when (s.orders[i].status) {
                    OrderStatus.OPEN -> "Open [open]"
                    OrderStatus.DONE -> "Done [done]"
                    OrderStatus.CANCELLED -> "Cancelled [cancel]"
                }
            }
        }
        row.setOnClickListener {
            val o = s.orders[i]
            s.orders[i] = o.copy(status = OrderStatus.values()[(o.status.ordinal + 1) % OrderStatus.values().size])
            changed()
        }
        row.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun summary(n: Nation): String {
        val s = game.state(n)
        val orders = s.orders.filter { !it.empty }
        return "${game.turnOrder.indexOf(n) + 1}. turn, bid ${s.bid} [oil], ${orders.count { it.status != OrderStatus.OPEN }} of ${orders.size} orders resolved"
    }

    private fun move(n: Nation, step: Int) {
        val list = game.turnOrder.toMutableList()
        val from = list.indexOf(n)
        val to = from + step
        if (to !in list.indices) return
        list.add(to, list.removeAt(from))
        game.turnOrder = list
        show()
    }
}
