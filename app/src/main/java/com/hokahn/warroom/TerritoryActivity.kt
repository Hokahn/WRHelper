package com.hokahn.warroom

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Filter
import android.widget.LinearLayout
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** The territory cards of the running game: who holds what, which are embattled, and the income that follows from it. */
class TerritoryActivity : ScreenActivity() {
    private lateinit var game: GameState
    private lateinit var nation: Nation

    /** Every nation that has cards in this scenario, on this phone or not. */
    private val nations get() = Nation.values().filter { n -> Territories.of(game.scenario).any { it.home == n } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = GameData.restore(this) ?: run { finish(); return }
        val wanted = (savedInstanceState?.getString("nation") ?: intent.getStringExtra("nation"))?.let { Nation.valueOf(it) }
        nation = wanted?.takeIf { it in nations } ?: nations.first()
        tvTitle.text = getString(R.string.territories)
        tvSubtitle.text = getString(R.string.subtitle, game.name, game.round)
        show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::nation.isInitialized) outState.putString("nation", nation.name)
    }

    private fun income(t: Territory) = game.embattled[t.code] ?: t.income

    private fun save() {
        if (!GameData.save(this)) Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show()
        show()
    }

    private fun label(t: Territory) = "${t.code} ${t.name}"

    /** A few letters or the number find a territory of any nation and open its menu. */
    private fun search() {
        val all = Territories.of(game.scenario)
        val field = AutoCompleteTextView(this)
        field.hint = getString(R.string.search)
        field.isSaveEnabled = false
        field.threshold = 1
        field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        field.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        field.minHeight = dp(48)
        field.setAdapter(Matches(this, all.map(::label)))
        field.setOnItemClickListener { list, _, position, _ ->
            val picked = list.getItemAtPosition(position)
            val t = all.first { label(it) == picked }
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken, 0)
            nation = game.owner(t)
            show()
            actions(t)
        }
        content.addView(field, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private fun show(): Unit = build {
        sideLook(nation.allied)
        flagInTitle(nation)
        search()
        content.nationTabs(nations, { nation }) { nation = it; show() }
        content.text(18, bold = true) { getString(nation.label) }.setPadding(0, dp(8), 0, 0)
        content.text { game.mapIncome(nation).rich }.setPadding(0, 0, 0, dp(8))
        val own = game.territories(nation)
        if (own.isEmpty()) content.card { text { getString(R.string.no_territories) } }
        for (t in own) content.card {
            val row = line {
                column(1f) {
                    text(16, bold = true) { "${t.code}  ${t.name}" + if (t.capital) " (${getString(R.string.capital)})" else "" }
                    text(14, color = R.color.wr_muted) { "SV ${t.value}   " + income(t).rich }
                    if (t.code in game.embattled) text(14, color = R.color.wr_red) { "[warning] " + getString(R.string.embattled) }
                }
                icon(R.drawable.ic_down, 24).rotation = -90f // the row opens a menu
            }
            row.minimumHeight = dp(48)
            row.setOnClickListener { actions(t) }
        }
        game.changes.lastOrNull()?.let { change ->
            val changed = Territories.of(game.scenario).first { it.code == change.code }
            footer.button(getString(R.string.undo_change, label(changed))) {
                game.undo()
                nation = game.owner(changed)
                save()
            }
        }
    }

    private fun actions(t: Territory) {
        val options = if (t.code in game.embattled) listOf(R.string.embattled, R.string.no_longer_embattled, R.string.new_owner)
        else listOf(R.string.mark_embattled, R.string.new_owner)
        choose(label(t), options.map { getString(it) }) {
            when (options[it]) {
                R.string.new_owner -> newOwner(t)
                R.string.no_longer_embattled -> { game.setEmbattled(t, null); save() }
                else -> askEmbattled(t)
            }
        }
    }

    /** The striped side of a card has its own numbers, they cannot be worked out. */
    private fun askEmbattled(t: Territory) {
        var typed = game.embattled[t.code] ?: Res()
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(8), dp(24), 0) }
        box.text(15, color = R.color.wr_muted) { getString(R.string.embattled_hint) }
        box.resources(R.string.produces_short, { typed }, { typed = it }, oil = game.owner(t) != Nation.CHINA)
        refresh() // fills the text and the fields of the dialog
        MaterialAlertDialogBuilder(this).setTitle(label(t)).setView(box)
            .setPositiveButton(R.string.ok) { _, _ -> game.setEmbattled(t, typed); save() }
            .setNegativeButton(R.string.cancel, null).show()
    }

    private fun newOwner(t: Territory) {
        val from = game.owner(t)
        val others = nations.filter { it != from }
        choose(getString(R.string.new_owner), others.map { "[nation_${it.name.lowercase()}]  ${getString(it.label)}" }) { i ->
            val to = others[i]
            // What a capture changes, for the nations this phone keeps track of.
            val effects = if (!game.uses(Part.MORALE)) emptyList() else listOfNotNull(
                if (from in game.nations) getString(R.string.capture_stress, getString(from.label), t.value) else null,
                if (to in game.nations) getString(R.string.capture_medals, getString(to.label), game.medalsFor(t)) else null
            )
            val captured = getString(R.string.captured) + if (effects.isEmpty()) "" else "\n" + effects.joinToString("\n")
            choose(label(t), listOf(captured, getString(R.string.correct_owner))) { k ->
                game.give(t, to, captured = k == 0)
                save()
            }
        }
    }
}

/** Finds the typed text anywhere in "code name". The filter of ArrayAdapter finds nothing once the text has a space. */
private class Matches(context: Context, private val all: List<String>) : ArrayAdapter<String>(context, android.R.layout.simple_dropdown_item_1line, all.toMutableList()) {
    private val contains = object : Filter() {
        override fun performFiltering(typed: CharSequence?) = FilterResults().also { result ->
            val found = all.filter { it.contains(typed?.toString()?.trim().orEmpty(), ignoreCase = true) }
            result.values = found
            result.count = found.size
        }

        override fun publishResults(typed: CharSequence?, results: FilterResults) {
            clear()
            @Suppress("UNCHECKED_CAST") addAll(results.values as List<String>)
        }
    }

    override fun getFilter() = contains
}
