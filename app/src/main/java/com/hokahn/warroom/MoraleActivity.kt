package com.hokahn.warroom

class MoraleActivity : GameActivity(Phase.MORALE) {
    override fun fill() {
        content.text(15, color = R.color.wr_muted) { "Enter the losses. The app works out stress and zone." }.setPadding(0, 0, 0, dp(8))
        content.nationCards(game.turnOrder, ::summary) { n ->
            val s = game.state(n)
            val threshold = game.threshold(n)
            heading("Lost units")
            for (u in UnitType.values()) stepper(u.icon, u.label, "${u.points} points", get = { s.losses[u] ?: 0 }) { s.losses[u] = it }
            text(bold = true) { game.morale(n).points.let { "$it points, ${Rules.casualtyStress(it)} [stress]" } }
            heading("Stress and medals")
            stepper(R.drawable.ic_stress, "Other stress", "Lost territory, broken pact", get = { s.otherStress }) { s.otherStress = it }
            stepper(R.drawable.ic_medal, "Medals won", "This round", get = { s.medalsWon }) { s.medalsWon = it }
            // The limits follow the numbers above, so a medal cannot be spent twice.
            stepper(R.drawable.ic_medal, "Medals against stress", "One medal or good each", get = { game.morale(n).cancelled }) { s.medalsUsed = it }
            check("Pay $threshold medals or goods, one zone back", { game.morale(n).movedBack }) { s.stepBack = it }
            check("No units or no territories left", { s.homeless }) { s.homeless = it }
        }
        footer.button("Back") { go(Phase.MOVEMENT) }
        footer.button("Production", primary = true) { go(Phase.PRODUCTION) }
    }

    private fun summary(n: Nation): String {
        val s = game.state(n)
        val m = game.morale(n)
        val zone = if (m.zone == s.zone) m.zone.label else "${s.zone.label} [to] *${m.zone.label}*"
        return "$zone\nStress ${m.stress} of ${game.threshold(n)}, ${m.medals} [medal]" + if (m.zone == Zone.WHITE) "" else "\n${m.zone.effect}"
    }
}
