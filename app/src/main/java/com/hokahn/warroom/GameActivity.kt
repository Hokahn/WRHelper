package com.hokahn.warroom

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import java.util.Locale

/** Base of all screens that belong to a phase of the running game: title, timer, saving, menu, secrecy. */
abstract class GameActivity(private val phase: Phase, private val secret: Boolean = false) : ScreenActivity() {
    protected lateinit var game: GameState
    protected lateinit var nation: Nation
    protected val state get() = game.state(nation)
    private var timer: CountDownTimer? = null
    private var shownSide: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = GameData.restore(this) ?: run {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        nation = savedInstanceState?.getString("nation")?.let { Nation.valueOf(it) } ?: game.nations.keys.first()
        shownSide = savedInstanceState?.getString("side")?.toBooleanStrictOrNull()
        tvTitle.text = getString(game.label(phase))
        tvSubtitle.text = getString(R.string.subtitle, game.name, game.round)
        btnMenu.visibility = View.VISIBLE
        btnMenu.setOnClickListener { menu() }
        show()
    }

    /** Builds the content of the screen for [nation]. */
    protected abstract fun fill()

    /** The nation the screen is about, null on screens that list them all. */
    protected open val own: Nation? get() = null

    protected fun show() {
        currentFocus?.clearFocus()
        val one = own ?: game.nations.keys.singleOrNull()
        sideLook(one?.allied ?: game.onlySide)
        flagInTitle(one)
        if (secret && game.coversScreen && shownSide != nation.allied) build(::cover) else build(::fill)
    }

    protected fun pick(n: Nation) {
        currentFocus?.clearFocus() // a field with focus belongs to the nation before
        nation = n
        show()
    }

    private fun cover() {
        content.nationTabs(game.nations.keys, { nation }, ::pick)
        content.card {
            setPadding(dp(16), dp(32), dp(16), dp(16))
            line {
                icon(nation.icon, 96)
                flag(nation, 64)
            }
            text(20, bold = true) { getString(R.string.pass_phone, getString(nation.label)) }.setPadding(0, 0, 0, dp(16))
            line { button(getString(R.string.show_named, getString(nation.label)), primary = true) { shownSide = nation.allied; show() } }
        }
    }

    protected fun go(next: Phase) {
        timer?.cancel()
        game.enter(next)
        save()
        startActivity(Intent(this, next.screen))
        finish()
    }

    override fun back() = game.before(phase)?.let { go(it) } ?: finish()

    /** The button that ends a screen names what comes next. */
    protected val nextLabel get() = game.after(phase)?.let { getString(game.label(it)) } ?: getString(R.string.start_round, game.round + 1)

    /** To the next screen of the round, or into the next round after the last one. */
    protected fun advance() {
        game.after(phase)?.let { return go(it) }
        game = game.nextRound()
        GameData.activate(this, game)
        go(game.phase)
    }

    protected fun save() {
        if (!GameData.save(this)) Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show()
    }

    /** Called when the timer reaches zero. */
    protected open fun timeUp() {}

    override fun onResume() {
        super.onResume()
        if (!::game.isInitialized) return
        refresh() // the territory screen may have changed stress, medals or income
        val running = phase.timed && game.timerMinutes > 0
        tvTimer.visibility = if (running) View.VISIBLE else View.GONE
        if (!running) return
        showTime(game.remainingMillis)
        if (game.remainingMillis <= 0) return
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        timer = object : CountDownTimer(game.remainingMillis, 500) {
            override fun onTick(left: Long) {
                game.remainingMillis = left
                showTime(left)
            }

            override fun onFinish() {
                game.remainingMillis = 0
                showTime(0)
                beep()
                timeUp()
            }
        }.start()
    }

    private fun showTime(millis: Long) {
        val seconds = (millis + 999) / 1000
        tvTimer.text = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
    }

    private fun beep() {
        // A phone without a free audio channel throws here. The screen shows the end as well.
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200)
            tvTimer.postDelayed({ tone.release() }, 1500)
        }
    }

    // The timer pauses while the game is not on the screen. A break at the table costs nobody any time.
    override fun onPause() {
        super.onPause()
        timer?.cancel()
        if (::game.isInitialized && GameData.activeGame === game) save()
    }

    override fun onStop() {
        super.onStop()
        if (secret && !isChangingConfigurations && !isFinishing && ::game.isInitialized && game.coversScreen) {
            shownSide = null
            show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::game.isInitialized) return
        outState.putString("nation", nation.name)
        outState.putString("side", shownSide.toString())
    }

    private fun menu() {
        // territories decide the income and what a capture does to the morale
        val entries = listOfNotNull(
            R.string.territories.takeIf { game.uses(Part.MORALE) || game.uses(Part.PRODUCTION) },
            R.string.past_rounds, R.string.production_calculator, R.string.battle_and_chances, R.string.dice, R.string.exit_game
        )
        choose(getString(R.string.menu), entries.map { getString(it) }) {
            when (entries[it]) {
                R.string.territories -> startActivity(Intent(this, TerritoryActivity::class.java).putExtra("nation", nation.name))
                R.string.past_rounds -> startActivity(Intent(this, HistoryActivity::class.java))
                R.string.production_calculator -> startActivity(Intent(this, CalculatorActivity::class.java))
                R.string.battle_and_chances -> startActivity(Intent(this, BattleActivity::class.java))
                R.string.dice -> startActivity(Intent(this, DiceActivity::class.java).putExtra("mode", "free"))
                else -> finish() // MainActivity is always below
            }
        }
    }
}
