package com.hokahn.warroom

import android.os.Bundle
import android.widget.LinearLayout

class CalculatorActivity : ScreenActivity() {
    companion object {
        /** Kept until the app ends, so turning the phone does not clear the numbers. */
        private var sheet = NationState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tvTitle.text = getString(R.string.calculator)
        show()
    }

    private fun show(): Unit = build {
        productionPanel(content, sheet, null, trade = true)
        footer.orientation = LinearLayout.VERTICAL
        productionResult(footer, sheet)
        footer.line(4) {
            button(getString(R.string.back)) { finish() }
            button(getString(R.string.clear)) {
                currentFocus?.clearFocus()
                sheet = NationState()
                show()
            }
        }
    }
}
