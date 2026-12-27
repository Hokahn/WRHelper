package com.hokahn.warroom

import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let { s ->
            scenario = Scenario.valueOf(s.getString("scenario")!!)
            minutes = s.getInt("minutes")
            nations.clear()
            nations += s.getStringArray("nations")!!.map { Nation.valueOf(it) }
        }
        tvTitle.text = "New game"
        build {
            content.heading("Name")
            name = EditText(this).also {
                it.setText(savedInstanceState?.getString("name").orEmpty())
                it.hint = "Friday night"
                it.contentDescription = "Name"
                it.setSingleLine()
                it.minHeight = dp(48)
                it.filters = arrayOf(InputFilter.LengthFilter(40))
                it.setTextColor(getColor(R.color.wr_text))
                content.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
            content.heading("Scenario")
            val pick = content.line { button(scenario.label) {} }.getChildAt(0) as com.google.android.material.button.MaterialButton
            pick.setOnClickListener {
                choose("Scenario", Scenario.values().map { it.label }) { i ->
                    scenario = Scenario.values()[i]
                    nations.clear()
                    nations += scenario.thresholds.keys
                    changed()
                }
            }
            onChange { pick.text = scenario.label }
            content.heading("Nations on this phone")
            content.card {
                for (n in Nation.values()) {
                    val row = line {
                        icon(n.icon)
                        check(n.label, { n in nations }) { if (it) nations += n else nations -= n }
                    }
                    onChange { row.visibility = if (n in scenario.thresholds) android.view.View.VISIBLE else android.view.View.GONE }
                }
            }
            content.heading("Minutes for planning and for production, 0 for no timer")
            content.line { number(R.drawable.ic_timer, "Minutes", 60, { minutes }) { minutes = it } }
            footer.button("Create game", primary = true) { start() }
        }
    }

    private fun start() {
        if (nations.isEmpty()) return Toast.makeText(this, "Choose at least one nation", Toast.LENGTH_SHORT).show()
        val game = GameState(GameData.newId(), name.text.toString().trim().ifEmpty { "War Room" }, scenario, minutes, nations.sorted())
        GameData.activate(this, game)
        if (!GameData.save(this)) return Toast.makeText(this, "The game could not be saved. Check the free storage.", Toast.LENGTH_LONG).show()
        startActivity(Intent(this, game.phase.screen))
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("name", name.text.toString())
        outState.putString("scenario", scenario.name)
        outState.putInt("minutes", minutes)
        outState.putStringArray("nations", nations.map { it.name }.toTypedArray())
    }
}
