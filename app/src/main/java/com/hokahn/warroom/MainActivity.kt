package com.hokahn.warroom

import android.content.Intent
import android.widget.LinearLayout

class MainActivity : ScreenActivity() {
    override fun onResume() {
        super.onResume()
        tvTitle.text = getString(R.string.app_name)
        tvSubtitle.text = getString(R.string.app_subtitle)
        val (games, broken) = GameData.list(this)
        build {
            if (games.isEmpty()) content.card { text { "No games yet. Start your first one below." } }
            if (broken > 0) content.card { text { "[warning] Saved games that this version cannot read: $broken" } }
            for (g in games) content.card {
                line {
                    val open = line(weight = 1f) {
                        column(1f) {
                            text(18, bold = true) { g.name }
                            text(15, color = R.color.wr_muted) { "${g.scenario.label}, round ${g.round}, ${g.phase.label.lowercase()}" }
                            text(20) { g.nations.keys.joinToString(" ") { "[nation_${it.name.lowercase()}]" } }
                        }
                    }
                    open.contentDescription = "Open ${g.name}"
                    open.setOnClickListener {
                        GameData.activate(this@MainActivity, g)
                        startActivity(Intent(this@MainActivity, g.phase.screen))
                    }
                    iconButton(R.drawable.ic_delete, "Delete ${g.name}") {
                        ask("Delete game", "\"${g.name}\" and its past rounds will be gone for good.", "Delete") {
                            GameData.delete(this@MainActivity, g.id)
                            onResume()
                        }
                    }
                }
            }
            footer.orientation = LinearLayout.VERTICAL
            footer.line {
                button("Costs") { startActivity(Intent(this@MainActivity, CalculatorActivity::class.java)) }
                button("Battle") { startActivity(Intent(this@MainActivity, BattleActivity::class.java)) }
                button("Dice") { startActivity(Intent(this@MainActivity, DiceActivity::class.java).putExtra("free", true)) }
            }
            footer.line { button("New game", primary = true) { startActivity(Intent(this@MainActivity, SetupActivity::class.java)) } }
        }
    }
}
