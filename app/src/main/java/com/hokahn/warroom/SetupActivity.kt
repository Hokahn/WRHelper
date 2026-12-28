package com.hokahn.warroom

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputFilter
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

class SetupActivity : ScreenActivity() {
    private lateinit var name: EditText
    private var scenario = Scenario.GLOBAL
    private var minutes = 0
    private val nations = Scenario.GLOBAL.thresholds.keys.toMutableSet()
    private val parts = Part.values().toMutableSet()
    private var cover = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let { s ->
            scenario = Scenario.valueOf(s.getString("scenario")!!)
            minutes = s.getInt("minutes")
            nations.clear()
            nations += s.getStringArray("nations")!!.map { Nation.valueOf(it) }
            parts.clear()
            parts += s.getStringArray("parts")!!.map { Part.valueOf(it) }
            cover = s.getBoolean("cover")
        }
        tvTitle.text = getString(R.string.new_game)
        build {
            fun tint(on: Boolean) = ColorStateList.valueOf(getColor(if (on) R.color.wr_gold else R.color.wr_card))
            content.heading(getString(R.string.name))
            name = EditText(this).also {
                it.setText(savedInstanceState?.getString("name").orEmpty())
                it.hint = getString(R.string.name_hint)
                it.contentDescription = getString(R.string.name)
                it.setSingleLine()
                it.minHeight = dp(48)
                it.filters = arrayOf(InputFilter.LengthFilter(40))
                it.setTextColor(getColor(R.color.wr_text))
                content.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
            content.heading(getString(R.string.scenario))
            val pick = content.line { button(getString(scenario.label)) {} }.getChildAt(0) as com.google.android.material.button.MaterialButton
            pick.setOnClickListener {
                choose(getString(R.string.scenario), Scenario.values().map { getString(it.label) }) { i ->
                    scenario = Scenario.values()[i]
                    nations.clear()
                    nations += scenario.thresholds.keys
                    changed()
                }
            }
            onChange { pick.text = getString(scenario.label) }
            content.heading(getString(R.string.nations_here))
            // one phone for the whole game, or each player with their own nations
            content.line {
                val whole = button(getString(R.string.whole_game)) { nations.clear(); nations += scenario.thresholds.keys; changed() }
                val mine = button(getString(R.string.my_nations)) { nations.clear(); changed() }
                onChange {
                    val all = nations.containsAll(scenario.thresholds.keys)
                    whole.backgroundTintList = tint(all)
                    mine.backgroundTintList = tint(!all)
                }
            }
            for (allied in listOf(true, false)) content.card(sideColor(allied)) {
                text(14, color = if (allied) R.color.wr_allies else R.color.wr_axis, bold = true) { side(if (allied) 1 else 0) }
                for (n in Nation.values().filter { it.allied == allied }) {
                    val row = line {
                        flag(n, 24)
                        check(getString(n.label), { n in nations }) { if (it) nations += n else nations -= n }
                    }
                    onChange { row.visibility = if (n in scenario.thresholds) View.VISIBLE else View.GONE }
                }
            }
            content.heading(getString(R.string.parts_heading))
            content.card {
                for (p in Part.values()) check(getString(p.label), { p in parts }) { if (it) parts += p else parts -= p }
                val secrecy = check(getString(R.string.cover), { cover }) { cover = it }
                // only two sides on one phone have something to hide
                onChange { secrecy.visibility = if (timed() && nations.any { it.allied } && nations.any { !it.allied }) View.VISIBLE else View.GONE }
            }
            val timer = content.column {
                heading(getString(R.string.minutes_heading))
                line { number(R.drawable.ic_timer, getString(R.string.minutes), 60, getString(R.string.off), { minutes }) { minutes = it } }
            }
            onChange { timer.visibility = if (timed()) View.VISIBLE else View.GONE }
            footer.button(getString(R.string.create_game), primary = true) { start() }
        }
    }

    /** Planning and production are secret and run against the clock. */
    private fun timed() = Part.ORDERS in parts || Part.PRODUCTION in parts

    private fun start() {
        if (nations.isEmpty()) return Toast.makeText(this, R.string.choose_nation, Toast.LENGTH_SHORT).show()
        if (parts.isEmpty()) return Toast.makeText(this, R.string.choose_part, Toast.LENGTH_SHORT).show()
        val game = GameState(GameData.newId(), name.text.toString().trim().ifEmpty { getString(scenario.label) }, scenario, minutes, nations.sorted(), parts.toSet(), cover)
        GameData.activate(this, game)
        if (!GameData.save(this)) return Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show()
        startActivity(Intent(this, game.phase.screen))
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("name", name.text.toString())
        outState.putString("scenario", scenario.name)
        outState.putInt("minutes", minutes)
        outState.putStringArray("nations", nations.map { it.name }.toTypedArray())
        outState.putStringArray("parts", parts.map { it.name }.toTypedArray())
        outState.putBoolean("cover", cover)
    }
}
