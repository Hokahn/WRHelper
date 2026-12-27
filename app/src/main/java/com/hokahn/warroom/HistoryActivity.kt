package com.hokahn.warroom

import android.os.Bundle

class HistoryActivity : ScreenActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val past = GameData.restore(this)?.past.orEmpty()
        tvTitle.text = getString(R.string.past_rounds)
        build {
            if (past.isEmpty()) content.card { text { getString(R.string.no_past) } }
            for (g in past.reversed()) {
                content.heading(getString(R.string.round_n, g.round))
                for (n in g.turnOrder) content.nationReport(this, g, n, orders = true)
            }
            footer.button(getString(R.string.back)) { finish() }
        }
    }
}
