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
        tvTitle.text = phase.label
        tvSubtitle.text = "${game.name}, round ${game.round}"
        btnMenu.visibility = View.VISIBLE
        btnMenu.setOnClickListener { menu() }
        show()
    }

    /** Builds the content of the screen for [nation]. */
    protected abstract fun fill()

    protected fun show() {
        currentFocus?.clearFocus()
        if (secret && game.bothSides && shownSide != nation.allied) build(::cover) else build(::fill)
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
            icon(nation.icon, 96)
            text(20, bold = true) { "Pass the phone to ${nation.label}" }
            text(color = R.color.wr_muted) { "The other side should not see this screen." }.setPadding(0, dp(4), 0, dp(16))
            line { button("Show ${nation.label}", primary = true) { shownSide = nation.allied; show() } }
        }
    }

    protected fun go(next: Phase) {
        timer?.cancel()
        game.enter(next)
        save()
        startActivity(Intent(this, next.screen))
        finish()
    }

    protected fun save() {
        if (!GameData.save(this)) Toast.makeText(this, "The game could not be saved. Check the free storage.", Toast.LENGTH_LONG).show()
    }

    /** Called when the timer reaches zero. */
    protected open fun timeUp() {}

    override fun onResume() {
        super.onResume()
        if (!::game.isInitialized) return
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
        if (secret && !isChangingConfigurations && !isFinishing && ::game.isInitialized && game.bothSides) {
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

    private fun menu() = choose("Menu", listOf("Past rounds", "Production calculator", "Battle and chances", "Dice", "Exit game")) {
        when (it) {
            0 -> startActivity(Intent(this, HistoryActivity::class.java))
            1 -> startActivity(Intent(this, CalculatorActivity::class.java))
            2 -> startActivity(Intent(this, BattleActivity::class.java))
            3 -> startActivity(Intent(this, DiceActivity::class.java).putExtra("free", true))
            4 -> finish() // MainActivity is always below
        }
    }
}
