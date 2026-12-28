package com.hokahn.warroom

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class MainActivity : ScreenActivity() {
    override val hasBack = false

    override fun onResume() {
        super.onResume()
        tvTitle.text = getString(R.string.app_name)
        tvSubtitle.text = getString(R.string.app_subtitle)
        val (games, broken) = GameData.list(this)
        build {
            if (games.isEmpty()) content.card { text { getString(R.string.no_games) } }
            if (broken > 0) content.card { text { getString(R.string.broken_games, broken) } }
            for (g in games) content.card {
                line {
                    val open = line(weight = 1f) {
                        column(1f) {
                            text(18, bold = true) { g.name }
                            text(15, color = R.color.wr_muted) {
                                val scenario = getString(g.scenario.label)
                                val phase = getString(g.label(g.phase))
                                // an unnamed game is called like its scenario, which then need not be said twice
                                if (g.name != scenario) getString(R.string.game_line, scenario, g.round, phase)
                                else getString(R.string.label_value, getString(R.string.round_n, g.round), phase)
                            }
                            text(20) { g.nations.keys.joinToString(" ") { "[nation_${it.name.lowercase()}]" } }
                        }
                    }
                    open.contentDescription = getString(R.string.open_named, g.name)
                    open.setOnClickListener {
                        GameData.activate(this@MainActivity, g)
                        startActivity(Intent(this@MainActivity, g.phase.screen))
                    }
                    iconButton(R.drawable.ic_delete, getString(R.string.delete_named, g.name)) {
                        ask(getString(R.string.delete_game), getString(R.string.delete_message, g.name), getString(R.string.delete)) {
                            GameData.delete(this@MainActivity, g.id)
                            onResume()
                        }
                    }
                }
            }
            // a plain link that unlocks nothing, else Google Play would require its own billing (D-34)
            content.text(14, color = R.color.wr_muted) { getString(R.string.support) }.apply {
                layoutParams.width = MATCH_PARENT
                minHeight = dp(48)
                gravity = Gravity.CENTER
                paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                setOnClickListener {
                    // a phone without a browser must not crash the app
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/hokahn"))) }
                }
            }
            content.text(14, color = R.color.wr_muted) { "Feedback" }.apply {
                layoutParams.width = MATCH_PARENT
                minHeight = dp(48)
                gravity = Gravity.CENTER
                paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                setOnClickListener {
                    // a phone without a mail app must not crash the app
                    runCatching { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:hokahn.dev+wrhelper@gmail.com"))) }
                }
            }
            content.text(14, color = R.color.wr_muted) { getString(R.string.privacy) }.apply {
                layoutParams.width = MATCH_PARENT
                minHeight = dp(48)
                gravity = Gravity.CENTER
                paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                setOnClickListener {
                    MaterialAlertDialogBuilder(this@MainActivity).setTitle(R.string.privacy).setMessage(R.string.privacy_text).setPositiveButton(android.R.string.ok, null).show()
                }
            }
            content.text(12, color = R.color.wr_muted) { getString(R.string.unofficial) }.apply {
                layoutParams.width = MATCH_PARENT
                gravity = Gravity.CENTER
            }
            footer.orientation = LinearLayout.VERTICAL
            footer.line {
                button(getString(R.string.costs)) { startActivity(Intent(this@MainActivity, CalculatorActivity::class.java)) }
                button(getString(R.string.battle)) { startActivity(Intent(this@MainActivity, BattleActivity::class.java)) }
                button(getString(R.string.dice)) { startActivity(Intent(this@MainActivity, DiceActivity::class.java).putExtra("mode", "free")) }
            }
            footer.line {
                button(getString(R.string.language), weight = 0f) { language() }
                button(getString(R.string.new_game), primary = true) { startActivity(Intent(this@MainActivity, SetupActivity::class.java)) }
            }
        }
    }

    /** Some players want their own language, others the English words printed on the cards. */
    private fun language() {
        // every name stays in its own language, so a player can find it from any other
        val languages = listOf(
            "" to getString(R.string.language_system), "en" to "English", "de" to "Deutsch", "es" to "Español",
            "fr" to "Français", "it" to "Italiano", "zh-CN" to "简体中文", "ja" to "日本語"
        )
        choose(getString(R.string.language), languages.map { it.second }) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languages[it].first))
        }
    }
}
