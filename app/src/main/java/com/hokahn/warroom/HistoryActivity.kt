package com.hokahn.warroom

import android.os.Bundle

class HistoryActivity : ScreenActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val past = GameData.restore(this)?.past.orEmpty()
        tvTitle.text = "Past rounds"
        build {
            if (past.isEmpty()) content.card { text { "No past rounds yet" } }
            for (g in past.reversed()) {
                content.heading("Round ${g.round}")
                for (n in g.turnOrder) content.nationReport(this, g, n, orders = true)
            }
            footer.button("Back") { finish() }
        }
    }
}
