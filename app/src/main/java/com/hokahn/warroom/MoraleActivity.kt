package com.hokahn.warroom

class MoraleActivity : GameActivity(Phase.MORALE) {
    override fun fill() {
        content.text(15, color = R.color.wr_muted) { getString(R.string.morale_hint) }.setPadding(0, 0, 0, dp(8))
        content.nationCards(game.turnOrder, ::summary) { n ->
            val s = game.state(n)
            val threshold = game.threshold(n)
            heading(getString(R.string.lost_units))
            for (u in UnitType.values()) stepper(u.icon, getString(u.label), getString(R.string.points_each, u.points), get = { s.losses[u] ?: 0 }) { s.losses[u] = it }
            text(bold = true) { game.morale(n).points.let { getString(R.string.points_stress, it, Rules.casualtyStress(it)) } }
            heading(getString(R.string.stress_medals))
            stepper(R.drawable.ic_stress, getString(R.string.other_stress), getString(R.string.other_stress_detail), get = { s.otherStress }) { s.otherStress = it }
            stepper(R.drawable.ic_medal, getString(R.string.medals_won), getString(R.string.this_round), get = { s.medalsWon }) { s.medalsWon = it }
            // The limits follow the numbers above, so a medal cannot be spent twice.
            stepper(R.drawable.ic_medal, getString(R.string.medals_against), getString(R.string.one_each), get = { game.morale(n).cancelled }) { s.medalsUsed = it }
            check(getString(R.string.pay_back, threshold), { game.morale(n).movedBack }) { s.stepBack = it }
            check(getString(R.string.homeless), { s.homeless }) { s.homeless = it }
        }
        footer.button(getString(R.string.back)) { go(Phase.MOVEMENT) }
        footer.button(getString(R.string.phase_production), primary = true) { go(Phase.PRODUCTION) }
    }

    private fun summary(n: Nation): String {
        val s = game.state(n)
        val m = game.morale(n)
        val zone = if (m.zone == s.zone) getString(m.zone.label) else "${getString(s.zone.label)} [to] *${getString(m.zone.label)}*"
        return "$zone\n" + getString(R.string.morale_summary, m.stress, game.threshold(n), m.medals) + if (m.zone == Zone.WHITE) "" else "\n" + getString(m.zone.effect)
    }
}
