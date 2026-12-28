package com.hokahn.warroom

import android.view.View
import android.widget.LinearLayout

class ExecutionActivity : GameActivity(Phase.MOVEMENT) {
    override fun fill() {
        content.nationCards(game.turnOrder, ::summary) { n ->
            val s = game.state(n)
            if (game.nations.size > 1) line {
                text(15, 1f, R.color.wr_muted) { getString(R.string.turn_place) }
                iconButton(R.drawable.ic_up, getString(R.string.move_up, getString(n.label))) { move(n, -1) }
                iconButton(R.drawable.ic_down, getString(R.string.move_down, getString(n.label))) { move(n, 1) }
            }
            val used = s.orders.indices.filter { !s.orders[it].empty }
            if (used.isEmpty()) text { getString(R.string.no_orders) }
            val hints = Rules.orderHints(n, s.orders)
            for (i in used) order(s, i, hints[i])
        }
        footer.button(nextLabel, primary = true) {
            val open = game.nations.values.sumOf { s -> s.orders.count { !it.empty && it.status == OrderStatus.OPEN } }
            val title = if (game.after(Phase.MOVEMENT) == Phase.MORALE) getString(R.string.go_to_morale) else nextLabel
            if (open == 0) advance()
            else ask(title, getString(R.string.open_orders, open), getString(R.string.continue_on)) { advance() }
        }
    }

    private fun LinearLayout.order(s: NationState, i: Int, hint: Int?) {
        val row = line {
            minimumHeight = dp(48)
            text(18, 1f) { "${i + 1}.  ${s.orders[i].rich}" + (hint?.let { "\n[warning] " + getString(it) } ?: "") }
            text(15) {
                getString(when (s.orders[i].status) {
                    OrderStatus.OPEN -> R.string.status_open
                    OrderStatus.DONE -> R.string.status_done
                    OrderStatus.CANCELLED -> R.string.status_cancelled
                })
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
        val done = orders.count { it.status != OrderStatus.OPEN }
        // The place in the turn order depends on every bid. A phone that lacks some nations does not know it.
        return if (game.allNations) getString(R.string.turn_summary, game.turnOrder.indexOf(n) + 1, s.bid, done, orders.size)
        else getString(R.string.bid_summary, s.bid, done, orders.size)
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
