package com.hokahn.warroom

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ScrollView
import kotlin.concurrent.thread

internal val SIDES = listOf(R.string.side_axis, R.string.side_allies)

fun Context.side(i: Int) = getString(SIDES[i])

/** Enter both forces, then ask for the chances or fight it out on the dice table. The third tab is for raids. */
class BattleActivity : ScreenActivity() {
    companion object {
        /** Kept until the app ends. */
        var setup = BattleSetup()
        var raid = RaidSetup()
        private var raidTab = false

        /** The strategic bombers that survived a battle go on to raid. */
        fun raidWith(bombers: Int) {
            raidTab = true
            raid = raid.copy().also { it.convoy = false; it.units = bombers }
        }
    }

    /** What the search for better stances found, with the chances before and after. */
    private class Advice(val side: Int, val plan: BattleSetup, val before: Odds, val after: Odds)

    private var shown = 0 // the side on the screen
    private var result: Odds? = null
    private var raidResult: RaidOdds? = null
    private var advice: Advice? = null
    private var searching = false

    @Volatile
    private var runId = 0

    /** Views that show results. They disappear as soon as an input changes. */
    private val stale = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tvTitle.text = getString(R.string.battle)
        shown = savedInstanceState?.getInt("side") ?: 0
        show()
        if (savedInstanceState?.getBoolean("odds") == true) calculate()
    }

    // The dice table may have changed things: a battle that runs now, or a raid with the bombers that are left.
    override fun onResume() {
        super.onResume()
        show()
    }

    override fun onDestroy() {
        super.onDestroy()
        runId++ // stops a search that is still running
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("side", shown)
        outState.putBoolean("odds", result != null || raidResult != null)
    }

    /** Every input makes the old results wrong. */
    private fun edited(rebuild: Boolean = false) {
        runId++
        result = null
        raidResult = null
        advice = null
        searching = false
        if (rebuild) content.post { show() } else stale.forEach { it.visibility = View.GONE }
    }

    private fun show(): Unit = build {
        sideLook(if (raidTab) null else shown == 1)
        stale.clear()
        val s = setup
        content.line {
            button(getString(R.string.land), primary = !raidTab && !s.sea) { raidTab = false; s.sea = false; edited(true) }
            button(getString(R.string.sea), primary = !raidTab && s.sea) { raidTab = false; s.sea = true; edited(true) }
            button(getString(R.string.raid), primary = raidTab) { raidTab = true; edited(true) }
        }
        if (raidTab) raidScreen() else battleScreen()
    }

    private fun battleScreen() {
        val s = setup
        val running = DiceActivity.battle?.let { it.started && it.turn != null } == true
        if (running) content.card {
            text { getString(R.string.battle_running) }
            line { button(getString(R.string.continue_battle), primary = true) { startActivity(Intent(this@BattleActivity, DiceActivity::class.java)) } }
        }
        content.line(4) {
            for (i in 0..1) {
                val tab = button(side(i), primary = shown == i) { shown = i; show() }
                onChange { tab.text = getString(R.string.side_units, side(i), units(i)) }
            }
        }
        // who belongs to which side
        content.line { for (i in 0..1) line(weight = 1f) { gravity = Gravity.CENTER; sideFlags(i == 1) } }.setPadding(0, dp(2), 0, dp(6))
        val mine = s.units[shown]
        content.card {
            for (st in Stance.values().filter { it.sea == s.sea }) stepper(
                st.unit.icon, stanceTitle(st),
                when {
                    st.air == 0 -> getString(if (s.sea) R.string.dice_ships else R.string.dice_surface, st.surface)
                    else -> getString(if (s.sea) R.string.dice_both_ships else R.string.dice_both, st.air, st.surface)
                },
                max = 30, get = { mine[st] ?: 0 }
            ) { mine[st] = it; edited() }
        }
        content.line { button(getString(R.string.best_stances, side(shown))) { search() } }
        if (searching) stale += content.text(color = R.color.wr_muted) { getString(R.string.searching) }
        advice?.let { show(it) }
        content.card {
            check(getString(R.string.allies_first), { s.first == 1 }) { s.first = if (it) 1 else 0; edited() }
            if (s.sea) for (i in 0..1) check(getString(R.string.port_advantage, side(i)), { s.port[i] }) { s.port[i] = it; edited() }
        }
        content.line {
            button(getString(R.string.share)) { share() }
            button(getString(R.string.load)) { load() }
        }
        result?.let { chances(it) }
        content.text(14, color = R.color.wr_muted) { getString(R.string.not_covered) }
        footer.button(getString(R.string.clear)) { setup = BattleSetup().also { it.sea = s.sea }; edited(true) }
        footer.button(getString(R.string.chances), primary = true) { calculate() }
        footer.button(getString(R.string.roll_dice), primary = true) {
            when {
                !setup.ready -> needUnits()
                running -> ask(getString(R.string.new_battle), getString(R.string.new_battle_message), getString(R.string.start)) { fight() }
                else -> fight()
            }
        }
    }

    private fun units(i: Int) = setup.units[i].filterKeys { it.sea == setup.sea }.values.sum()

    private fun fight() {
        DiceActivity.battle = setup.battle()
        startActivity(Intent(this, DiceActivity::class.java))
    }

    private fun needUnits() = ask(getString(R.string.units_missing), getString(R.string.units_missing_message), getString(R.string.ok)) {}

    private fun calculate() {
        if (raidTab) return calculateRaid()
        if (!setup.ready) { needUnits(); return }
        val id = ++runId
        val copy = setup.copy()
        searching = false
        thread {
            val o = odds({ copy.battle() })
            runOnUiThread {
                if (id == runId && !isDestroyed) {
                    result = o
                    show()
                    reveal(content.getChildAt(content.childCount - 2))
                }
            }
        }
    }

    private fun reveal(view: View) {
        content.post { (content.parent as ScrollView).smoothScrollTo(0, view.top) }
    }

    /** Looks for better stances of the side on the screen, then compares both plans with many battles. */
    private fun search() {
        if (!setup.ready) { needUnits(); return }
        val id = ++runId
        val current = setup.copy()
        val who = shown
        advice = null
        searching = true
        show()
        thread {
            val plan = bestStances(current, who) { id != runId }
            if (id != runId) return@thread
            // The same dice for both, so the difference comes from the stances.
            val found = Advice(who, plan, odds({ current.battle() }, random = java.util.Random(2)), odds({ plan.battle() }, random = java.util.Random(2)))
            runOnUiThread {
                if (id == runId && !isDestroyed) {
                    searching = false
                    advice = found
                    show()
                }
            }
        }
    }

    private fun show(a: Advice) {
        val before = a.before.trade(a.side)
        val after = a.after.trade(a.side)
        stale += content.card {
            if (after - before < .25) text { getString(R.string.already_best) } else {
                text(18, bold = true) { getString(R.string.suggestion, side(a.side)) }
                for ((st, n) in a.plan.units[a.side]) if (st.sea == a.plan.sea && n > 0) text { "[${st.unit.name.lowercase()}] ${stanceTitle(st)}: $n" }
                text(color = R.color.wr_muted) { getString(R.string.suggestion_score, oneDecimal(after), oneDecimal(before)) }
                line { button(getString(R.string.use_stances), primary = true) { setup = a.plan; edited(true) } }
            }
            // The search does not count what a raid is worth, so it leaves these bombers alone and says so.
            if (!a.plan.sea && (a.plan.units[a.side][Stance.BMR_STRATEGIC] ?: 0) > 0) text(14, color = R.color.wr_muted) { getString(R.string.bombers_kept) }
        }
    }

    private fun share() {
        if (!setup.ready) { needUnits(); return }
        val forces = (0..1).joinToString(", ") { getString(R.string.side_units, side(it), units(it)) }
        val title = getString(if (setup.sea) R.string.sea else R.string.land) + ", " + forces
        val message = getString(R.string.share_title, title) + "\n" + getString(R.string.share_code) + "\n" + setup.code()
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun load() {
        val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this).toString() else ""
        val loaded = BattleSetup.parse(text)
        if (loaded == null) ask(getString(R.string.load), getString(R.string.no_code), getString(R.string.ok)) {}
        else {
            setup = loaded
            edited(true)
        }
    }

    private fun chances(o: Odds) {
        stale += content.card {
            text(18, bold = true) { getString(R.string.after_round) }
            text { getString(R.string.only_axis, percent(o.onlyAxis)) }
            text { getString(R.string.only_allies, percent(o.onlyAllies)) }
            text { getString(R.string.both_left, percent(o.both)) }
            text { getString(R.string.nothing_left, percent(o.nobody)) }
            for (i in 0..1) {
                heading(getString(R.string.average_losses, side(i)))
                if (o.lost[i].isEmpty()) text { getString(R.string.none) }
                for ((unit, n) in o.lost[i]) text { "[${unit.name.lowercase()}] ${getString(unit.label)}: ${oneDecimal(n)}" }
                val cost = lostCost(o.lost[i]).zip(listOf("oil", "iron", "osr")).filter { it.first >= .05 }
                if (cost.isNotEmpty()) text { getString(R.string.label_value, getString(R.string.costs), cost.joinToString("  ") { (n, mark) -> "${oneDecimal(n)} [$mark]" }) }
                text(color = R.color.wr_muted) { getString(R.string.points_repairs, oneDecimal(stressPoints(o.lost[i])), oneDecimal(o.repairs[i])) }
            }
            text(14, color = R.color.wr_muted) { getString(R.string.simulated) }.setPadding(0, dp(8), 0, 0)
        }
    }

    private fun raidScreen() {
        raidPanel(content, raid, ::edited, ::pickTerritory)
        raidResult?.let { raidChances(it) }
        footer.button(getString(R.string.clear)) { raid = RaidSetup().also { it.convoy = raid.convoy }; edited(true) }
        footer.button(getString(R.string.chances), primary = true) { calculate() }
        footer.button(getString(R.string.roll_dice), primary = true) {
            if (raid.units == 0) needRaiders() else {
                DiceActivity.raid = Raid(raid.copy())
                startActivity(Intent(this, DiceActivity::class.java).putExtra("mode", "raid"))
            }
        }
    }

    private fun needRaiders() = ask(getString(R.string.units_missing), getString(R.string.raiders_missing), getString(R.string.ok)) {}

    private fun calculateRaid() {
        if (raid.units == 0) { needRaiders(); return }
        val id = ++runId
        val copy = raid.copy()
        thread {
            val o = raidOdds(copy)
            runOnUiThread {
                if (id == runId && !isDestroyed) {
                    raidResult = o
                    show()
                    reveal(content.getChildAt(content.childCount - 1))
                }
            }
        }
    }

    private fun raidChances(o: RaidOdds) {
        stale += content.card {
            text(18, bold = true) { getString(R.string.raid_result) }
            text { "[oil] ${oneDecimal(o.oil)}   [iron] ${oneDecimal(o.iron)}   [osr] ${oneDecimal(o.osr)}" }
            if (!raid.convoy) {
                for ((color, n) in o.destroyed) text { getString(R.string.label_value, getString(CONSTRUCTION.getValue(color).second), oneDecimal(n)) }
                text { getString(R.string.chance_bomb, percent(o.bombChance)) }
            }
            text(14, color = R.color.wr_muted) { getString(R.string.raid_simulated) }.setPadding(0, dp(8), 0, 0)
        }
    }

    /** Sets the loss limit to what a territory produces, in the running game or on a fresh card. */
    private fun pickTerritory() {
        val game = GameData.restore(this)
        val territories = Territories.of(game?.scenario ?: Scenario.GLOBAL)
        fun owner(t: Territory) = game?.owner(t) ?: t.home
        fun income(t: Territory) = game?.embattled?.get(t.code) ?: t.income
        val nations = Nation.values().filter { n -> territories.any { owner(it) == n } }
        choose(getString(R.string.pick_territory), nations.map { "[nation_${it.name.lowercase()}]  ${getString(it.label)}" }) { i ->
            val own = territories.filter { owner(it) == nations[i] }
            choose(getString(R.string.territory_of, getString(nations[i].label)), own.map { "${it.code} ${it.name}:  ${income(it).rich}" }) { k ->
                raid.limit = income(own[k])
                edited(true)
            }
        }
    }
}
