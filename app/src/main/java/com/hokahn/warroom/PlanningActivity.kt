package com.hokahn.warroom

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Orders are typed on an own key pad. The system keyboard covered the last row of orders and the button below.
 * The slots are plain texts that show the game data, so no text can stay behind when the nation changes.
 */
class PlanningActivity : GameActivity(Phase.PLANNING, secret = true) {
    private var slot = 0
    private var inRegion = false

    override fun fill() {
        slot = 0
        inRegion = false
        val s = state
        content.nationTabs(game.nations.keys, { nation }, ::pick)
        content.line(8) {
            text(18, 1f, bold = true) { nation.label }
            if (nation == Nation.CHINA) text(color = R.color.wr_muted) { "No oil bid" }
            else line(weight = 1f) {
                text(15) { if (s.bid > (s.stock + s.collected).oil && (s.stock + s.collected).total > 0) "[warning] Bid" else "Bid" }.setPadding(0, 0, dp(6), 0)
                number(R.drawable.ic_oil, "Oil bid", 99, { s.bid }) { s.bid = it }
            }
        }
        val main = LinearLayout(this).also { it.orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; content.addView(it) }
        main.column(if (landscape) 1f else 0f) {
            for (row in 0 until game.maxOrders(nation) / 3) line(4) { for (i in 0..2) order(row * 3 + i) }
        }
        main.column(if (landscape) 1f else 0f) {
            val twice = text(16, color = R.color.wr_red, bold = true) {
                Rules.duplicates(state.orders).entries.joinToString("\n") { (command, at) ->
                    "[warning] Command $command has ${at.size} orders: " + at.joinToString(", ") { "${it + 1} to ${state.orders[it].region.ifEmpty { "?" }}" }
                }
            }
            twice.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            onChange { twice.visibility = if (twice.text.isEmpty()) View.GONE else View.VISIBLE }
            keys()
        }
        footer.button("Finish planning", primary = true) { confirm() }
    }

    private fun LinearLayout.order(i: Int) = column(1f) {
        (layoutParams as LinearLayout.LayoutParams).setMargins(dp(2), 0, dp(2), 0)
        background = box(getColor(R.color.wr_card), 8)
        text(12, color = R.color.wr_muted) { "Order ${i + 1}" }.setPadding(dp(8), dp(4), 0, 0)
        field(i, false)
        field(i, true)
        val hint = text(12, color = R.color.wr_red) { Rules.orderHints(nation, state.orders)[i]?.takeUnless { i == slot }.orEmpty() }
        hint.setPadding(dp(6), 0, 0, dp(4))
    }

    private fun LinearLayout.field(i: Int, region: Boolean) {
        val tv = TextView(context)
        tv.textSize = 18f
        tv.gravity = Gravity.CENTER
        tv.isSingleLine = true
        tv.setTextColor(getColor(R.color.wr_text))
        tv.setHintTextColor(getColor(R.color.wr_muted))
        tv.hint = if (region) "Region" else "Command"
        tv.setOnClickListener { select(i, region) }
        addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply { setMargins(dp(4), 0, dp(4), 0) })
        onChange {
            val o = state.orders[i]
            val icon = if (region) Area.of(o.region)?.let { "[area_${it.name.lowercase()}]" } else CommandType.of(o.command)?.let { "[cmd_${it.name.lowercase()}]" }
            val value = if (region) o.region else o.command
            tv.text = rich(if (value.isEmpty()) "" else "${icon.orEmpty()} *$value*", 18)
            tv.contentDescription = "Order ${i + 1} ${tv.hint} $value"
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
        fun LinearLayout.key(label: String, description: String = label, enabled: () -> Boolean = { true }, press: () -> Unit) {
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
            addView(b, LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
            onChange { b.isEnabled = enabled(); b.alpha = if (b.isEnabled) 1f else .35f }
        }
        fun LinearLayout.digits(range: Iterable<Int>) = range.forEach { d -> key("$d", enabled = { typed("$d") != null }) { typed("$d")?.let { o -> edit { o } } } }
        line(8) { Area.values().filter { !it.sea }.forEach { a -> key("${a.prefix}", a.label, { allowed(a) }) { area(a) } } }
        line { Area.values().filter { it.sea }.forEach { a -> key(a.start, a.label, { allowed(a) }) { area(a) } } }
        line { digits(1..5); key("Del", "Delete last sign") { delete() } }
        line { digits((6..9) + 0); key("Next") { next() } }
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
            val hints = Rules.orderHints(n, s.orders).mapIndexedNotNull { i, hint -> hint?.let { "[warning] ${n.label}, order ${i + 1}: ${it.lowercase()}" } }
            if (s.orders.all { it.empty }) listOf("[warning] ${n.label} has no orders") else hints
        }
        ask("Finish planning", (notes + "Orders cannot be changed afterwards.").joinToString("\n"), "Finish") { finishPlanning() }
    }

    private fun finishPlanning() {
        currentFocus?.clearFocus()
        // Orders beyond the limit can remain if the limit was lowered on the round start screen.
        game.nations.forEach { (n, s) -> for (i in game.maxOrders(n) until Rules.SLOTS) s.orders[i] = Order() }
        game.drawTurnOrder()
        go(Phase.MOVEMENT)
    }

    override fun timeUp() = finishPlanning()
}
