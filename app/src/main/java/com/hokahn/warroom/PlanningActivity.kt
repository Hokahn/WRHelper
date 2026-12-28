package com.hokahn.warroom

import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

/**
 * Orders are typed on an own key pad. The system keyboard covered the last row of orders and the button below.
 * The slots are plain texts that show the game data, so no text can stay behind when the nation changes.
 */
class PlanningActivity : GameActivity(Phase.PLANNING, secret = true) {
    private var slot = 0
    private var inRegion = false
    private var dialog: AlertDialog? = null

    override fun fill() {
        slot = 0
        inRegion = false
        val s = state
        content.nationTabs(game.nations.keys, { nation }, ::pick)
        content.line(8) {
            text(18, 1f, bold = true) { getString(nation.label) }
            if (nation == Nation.CHINA) text(color = R.color.wr_muted) { getString(R.string.no_oil_bid) }
            else line(weight = 1f) {
                text(15) { getString(if (s.bid > (s.stock + s.collected).oil && (s.stock + s.collected).total > 0) R.string.bid_too_high else R.string.bid) }.setPadding(0, 0, dp(6), 0)
                number(R.drawable.ic_oil, getString(R.string.oil_bid), 99, get = { s.bid }) { s.bid = it }
            }
        }
        val main = LinearLayout(this).also { it.orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; content.addView(it) }
        main.column(if (landscape) 1f else 0f) {
            for (row in 0 until game.maxOrders(nation) / 3) line(4) { for (i in 0..2) order(row * 3 + i) }
        }
        main.column(if (landscape) 1f else 0f) {
            val twice = text(16, color = R.color.wr_red, bold = true) {
                Rules.duplicates(state.orders).entries.joinToString("\n") { (command, at) ->
                    val where = at.joinToString(", ") { getString(R.string.order_to, it + 1, state.orders[it].region.ifEmpty { "?" }) }
                    getString(R.string.command_twice, command, at.size, where)
                }
            }
            twice.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            onChange { twice.visibility = if (twice.text.isEmpty()) View.GONE else View.VISIBLE }
            keys()
        }
        footer.button(getString(R.string.finish_planning), primary = true) { confirm() }
    }

    private fun LinearLayout.order(i: Int) = column(1f) {
        (layoutParams as LinearLayout.LayoutParams).setMargins(dp(2), 0, dp(2), 0)
        background = box(getColor(R.color.wr_card), 8)
        text(12, color = R.color.wr_muted) { getString(R.string.order_n, i + 1) }.setPadding(dp(8), dp(4), 0, 0)
        field(i, false)
        field(i, true)
        val hint = text(12, color = R.color.wr_red) { Rules.orderHints(nation, state.orders)[i]?.takeUnless { i == slot }?.let { getString(it) }.orEmpty() }
        hint.setPadding(dp(6), 0, 0, dp(4))
    }

    private fun LinearLayout.field(i: Int, region: Boolean) {
        val tv = TextView(context)
        tv.textSize = 18f
        tv.gravity = Gravity.CENTER
        tv.isSingleLine = true
        tv.setTextColor(getColor(R.color.wr_text))
        tv.setHintTextColor(getColor(R.color.wr_muted))
        tv.hint = getString(if (region) R.string.region else R.string.command)
        tv.setOnClickListener { select(i, region) }
        addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply { setMargins(dp(4), 0, dp(4), 0) })
        onChange {
            val o = state.orders[i]
            val icon = if (region) Area.of(o.region)?.let { "[area_${it.name.lowercase()}]" } else CommandType.of(o.command)?.let { "[cmd_${it.name.lowercase()}]" }
            val value = if (region) o.region else o.command
            tv.text = rich(if (value.isEmpty()) "" else "${icon.orEmpty()} *$value*", 18)
            tv.contentDescription = getString(R.string.order_n, i + 1) + " ${tv.hint} $value"
            tv.background = if (i == slot && region == inRegion) box(Color.WHITE, 6, getColor(R.color.wr_navy)) else null
        }
    }

    private fun select(i: Int, region: Boolean) {
        currentFocus?.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(content.windowToken, 0)
        slot = i
        inRegion = region
        changed()
    }

    private fun LinearLayout.keys() {
        fun LinearLayout.key(label: String, description: String = label, enabled: () -> Boolean = { true }, weight: Float = 1f, press: () -> Unit) {
            val b = Button(context, null, android.R.attr.borderlessButtonStyle)
            b.text = label
            b.isAllCaps = false
            b.textSize = 18f
            b.contentDescription = description
            b.setPadding(0, 0, 0, 0)
            b.setTextColor(Color.WHITE)
            b.minWidth = 0
            b.minimumWidth = 0
            b.background = box(getColor(R.color.wr_navy), 8)
            b.setOnClickListener { press(); changed() }
            addView(b, LinearLayout.LayoutParams(0, dp(46), weight).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
            onChange { b.isEnabled = enabled(); b.alpha = if (b.isEnabled) 1f else .35f }
        }
        fun LinearLayout.digits(range: Iterable<Int>) = range.forEach { d -> key("$d", enabled = { typed("$d") != null }) { typed("$d")?.let { o -> edit { o } } } }
        line(8) { Area.values().filter { !it.sea }.forEach { a -> key("${a.prefix}", getString(a.label), { allowed(a) }) { area(a) } } }
        line { Area.values().filter { it.sea }.forEach { a -> key(a.start, getString(a.label), { allowed(a) }) { area(a) } } }
        // The two word keys are wider, or the German "Weiter" breaks in two on a narrow phone.
        line { digits(1..5); key(getString(R.string.key_del), getString(R.string.key_del_long), weight = 1.5f) { delete() } }
        line { digits((6..9) + 0); key(getString(R.string.key_next), weight = 1.5f) { next() } }
    }

    private fun edit(change: (Order) -> Order) { state.orders[slot] = change(state.orders[slot]) }

    /** A letter always means a region, so it moves on from the command by itself. */
    private fun area(a: Area) {
        inRegion = true
        edit { it.copy(region = a.start) }
    }

    private fun allowed(a: Area) = Rules.mayEnter(nation, state.orders[slot].command, a)

    /** The order after typing [d], or null if no command or region begins like that. Such keys are switched off. */
    private fun typed(d: String): Order? {
        val o = state.orders[slot]
        if (!inRegion) return o.copy(command = o.command + d).takeIf { Rules.startsNumber(it.command, CommandType.numbers) }
        val area = Area.of(o.region) ?: return null
        return o.copy(region = o.region + d).takeIf { Rules.startsNumber(it.region.removePrefix(area.start), area.numbers) }
    }

    private fun delete() = edit { o ->
        if (inRegion) o.copy(region = if (o.region.any { it.isDigit() }) o.region.dropLast(1) else "") else o.copy(command = o.command.dropLast(1))
    }

    private fun next() {
        if (inRegion) slot = (slot + 1) % game.maxOrders(nation)
        inRegion = !inRegion
    }

    private fun confirm() {
        val notes = game.nations.keys.flatMap { n ->
            val s = game.state(n)
            val hints = Rules.orderHints(n, s.orders).mapIndexedNotNull { i, hint -> hint?.let { getString(R.string.order_note, getString(n.label), i + 1, getString(it)) } }
            if (s.orders.all { it.empty }) listOf(getString(R.string.no_orders_note, getString(n.label))) else hints
        }
        // China has no oil to bid with.
        val bid = listOfNotNull(getString(R.string.bid_question).takeIf { game.nations.keys.any { it != Nation.CHINA } })
        val last = "*" + getString(R.string.orders_final) + "*"
        // Two windows: after the second one there is no way back to the orders.
        dialog = ask(getString(R.string.finish_planning), (notes + bid + last).joinToString("\n"), getString(R.string.finish)) {
            dialog = ask(getString(R.string.really_finish), last, getString(R.string.finish)) { finishPlanning() }
        }
    }

    private fun finishPlanning() {
        if (game.phase != Phase.PLANNING) return // the timer and a window can both end up here
        dialog?.dismiss()
        currentFocus?.clearFocus()
        // Orders beyond the limit can remain if the limit was lowered on the round start screen.
        game.nations.forEach { (n, s) -> for (i in game.maxOrders(n) until Rules.SLOTS) s.orders[i] = Order() }
        game.drawTurnOrder()
        go(Phase.MOVEMENT)
        startActivity(Intent(this, PlanningDoneActivity::class.java))
    }

    override fun timeUp() = finishPlanning()
}
