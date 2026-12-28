package com.hokahn.warroom

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.view.updatePaddingRelative
import androidx.core.widget.addTextChangedListener
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Frame of every screen: title bar in the colour of the side that is on, scrolling content, fixed footer, plus the building blocks for the content.
 * Values on the screen are "live": [changed] refreshes all of them after an input, nothing is rebuilt, so focus and scroll position stay.
 */
abstract class ScreenActivity : AppCompatActivity() {
    protected lateinit var content: LinearLayout
    protected lateinit var footer: LinearLayout
    protected lateinit var tvTitle: TextView
    protected lateinit var tvSubtitle: TextView
    protected lateinit var tvTimer: TextView
    protected lateinit var btnMenu: ImageButton
    private val live = mutableListOf<() -> Unit>()

    /** Colour of title bar, buttons and frames: navy, or the colour of the side that is on. */
    protected var accent = 0
        private set

    /** The start screen has nothing to go back to. */
    protected open val hasBack = true

    /** What "<" beside the title does. */
    protected open fun back() = finish()

    protected val landscape get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_screen)
        accent = getColor(R.color.wr_navy)
        content = findViewById(R.id.content)
        footer = findViewById(R.id.footer)
        tvTitle = findViewById(R.id.tvTitle)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        tvTimer = findViewById(R.id.tvTimer)
        btnMenu = findViewById(R.id.btnMenu)
        if (hasBack) {
            findViewById<View>(R.id.header).updatePaddingRelative(start = dp(4))
            findViewById<View>(R.id.btnBack).apply { visibility = View.VISIBLE; setOnClickListener { back() } }
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            findViewById<View>(R.id.header).updatePadding(top = bars.top)
            v.updatePadding(left = bars.left, right = bars.right, bottom = bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    fun sideColor(allied: Boolean) = getColor(if (allied) R.color.wr_allies else R.color.wr_axis)

    /** Title bar, page and footer of the side that is on. Null is the neutral look. Call it before the content is built. */
    protected fun sideLook(allied: Boolean?) {
        val (bar, page, foot) = when (allied) {
            true -> Triple(R.color.wr_allies, R.color.wr_allies_page, R.color.wr_allies_footer)
            false -> Triple(R.color.wr_axis, R.color.wr_axis_page, R.color.wr_axis_footer)
            null -> Triple(R.color.wr_navy, R.color.wr_parchment, R.color.wr_footer)
        }
        accent = getColor(bar)
        findViewById<View>(R.id.header).setBackgroundColor(accent)
        findViewById<View>(R.id.root).setBackgroundColor(getColor(page))
        findViewById<View>(R.id.footer).setBackgroundColor(getColor(foot))
    }

    /** The flag of the nation the screen is about, beside the title. */
    protected fun flagInTitle(n: Nation?) = findViewById<ImageView>(R.id.ivFlag).run {
        visibility = if (n == null) View.GONE else View.VISIBLE
        if (n != null) setImageResource(n.flag)
    }

    /** A flag to tell at a glance who is who. The name stands next to it, so a screen reader skips it. */
    fun LinearLayout.flag(n: Nation, height: Int = 20) = ImageView(context).also {
        it.setImageResource(n.flag)
        it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(it, LinearLayout.LayoutParams(dp(height * 3 / 2), dp(height)).apply { marginStart = dp(3); marginEnd = dp(5) })
    }

    /** The flags of all nations of one side. */
    fun LinearLayout.sideFlags(allied: Boolean, height: Int = 18) = Nation.values().filter { it.allied == allied }.forEach { flag(it, height) }

    /** Empties the screen and fills it again. */
    protected fun build(fill: () -> Unit) {
        live.clear()
        content.removeAllViews()
        footer.removeAllViews()
        fill()
        footer.visibility = if (footer.childCount > 0) View.VISIBLE else View.GONE
        // an empty second line would push the title above the "<" beside it
        tvSubtitle.visibility = if (tvSubtitle.text.isEmpty()) View.GONE else View.VISIBLE
        changed()
    }

    protected fun changed() = refresh()
    fun refresh() = live.forEach { it() }
    protected fun onChange(update: () -> Unit) = live(update)
    fun live(update: () -> Unit) { live += update }

    fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    fun LinearLayout.line(gap: Int = 0, weight: Float = 0f, fill: LinearLayout.() -> Unit) = LinearLayout(context).also {
        it.gravity = Gravity.CENTER_VERTICAL
        addView(it, LinearLayout.LayoutParams(if (weight > 0) 0 else MATCH_PARENT, WRAP_CONTENT, weight).apply { topMargin = dp(gap) })
        it.fill()
    }

    fun LinearLayout.column(weight: Float = 0f, fill: LinearLayout.() -> Unit) = LinearLayout(context).also {
        it.orientation = LinearLayout.VERTICAL
        addView(it, LinearLayout.LayoutParams(if (weight > 0) 0 else MATCH_PARENT, WRAP_CONTENT, weight))
        it.fill()
    }

    fun LinearLayout.card(border: Int = 0, fill: LinearLayout.() -> Unit) = column(fill = fill).also {
        it.background = box(getColor(R.color.wr_card), 12, border)
        it.setPadding(dp(12), dp(8), dp(12), dp(8))
        (it.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(8)
    }

    fun box(color: Int, radius: Int, border: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border != 0) setStroke(dp(2), border)
    }

    /** Text with [oil]-style icon marks and *bold* parts, see [rich]. */
    fun LinearLayout.text(size: Int = 16, weight: Float = 0f, color: Int = R.color.wr_text, bold: Boolean = false, value: () -> String) = TextView(context).also { tv ->
        tv.textSize = size.toFloat()
        tv.setTextColor(getColor(color))
        if (bold) tv.typeface = Typeface.DEFAULT_BOLD
        addView(tv, LinearLayout.LayoutParams(if (weight > 0) 0 else WRAP_CONTENT, WRAP_CONTENT, weight))
        onChange { tv.text = rich(value(), size) }
    }

    fun LinearLayout.heading(value: String) = text(14, color = R.color.wr_muted, bold = true) { value }.also { it.setPadding(0, dp(12), 0, dp(4)) }

    fun LinearLayout.icon(res: Int, size: Int = 32) = ImageView(context).also {
        it.setImageResource(res)
        it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(it, LinearLayout.LayoutParams(dp(size), dp(size)).apply { marginEnd = dp(10) })
    }

    fun LinearLayout.iconButton(res: Int, label: String, click: () -> Unit) = ImageButton(context, null, android.R.attr.borderlessButtonStyle).also {
        it.setImageResource(res)
        it.contentDescription = label
        it.setPadding(dp(12), dp(12), dp(12), dp(12))
        it.scaleType = ImageView.ScaleType.FIT_CENTER
        it.setOnClickListener { click() }
        addView(it, LinearLayout.LayoutParams(dp(48), dp(48)))
    }

    fun LinearLayout.button(label: String, primary: Boolean = false, weight: Float = 1f, click: () -> Unit) = MaterialButton(context).also {
        it.text = label
        it.isAllCaps = false
        it.letterSpacing = 0f
        it.cornerRadius = dp(10)
        it.minHeight = dp(48)
        // buttons that share a row need the width for their word, else "Pronóstico" breaks in the middle
        if (weight > 0) it.setPadding(dp(8), it.paddingTop, dp(8), it.paddingBottom)
        it.backgroundTintList = ColorStateList.valueOf(getColor(if (primary) R.color.wr_gold else R.color.wr_card))
        it.setTextColor(getColor(R.color.wr_text))
        it.setOnClickListener { click() }
        addView(it, LinearLayout.LayoutParams(if (weight > 0) 0 else WRAP_CONTENT, WRAP_CONTENT, weight).apply { marginStart = dp(4); marginEnd = dp(4) })
    }

    /** One row: icon, text, minus, number, plus. */
    fun LinearLayout.stepper(icon: Int, name: String, detail: String = "", max: Int = 99, get: () -> Int, set: (Int) -> Unit) = line {
        icon(icon)
        column(1f) {
            text { name }
            if (detail.isNotEmpty()) text(15) { detail }
        }.setPadding(0, 0, dp(8), 0)
        lateinit var number: TextView
        fun round(sign: String, action: String, step: Int) = MaterialButton(context).also {
            it.text = sign
            it.textSize = 20f
            it.contentDescription = "$action $name"
            it.setPadding(0, 0, 0, 0)
            it.cornerRadius = dp(10)
            it.backgroundTintList = ColorStateList.valueOf(accent)
            it.setOnClickListener { set((get() + step).coerceIn(0, max)); changed() }
            addView(it, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        round("−", getString(R.string.less), -1)
        number = text(18, bold = true) { "${get()}" }
        number.gravity = Gravity.CENTER
        number.layoutParams = LinearLayout.LayoutParams(dp(40), WRAP_CONTENT)
        round("+", getString(R.string.more), 1)
    }

    /**
     * A number typed by the player. [get] refreshes the field only while it has no focus, so typing is never disturbed.
     * The field keeps no state of its own (saveEnabled false): the game data is the only source.
     */
    fun LinearLayout.number(icon: Int, label: String, max: Int = 999, empty: String = "0", get: () -> Int, set: (Int) -> Unit) = line(weight = 1f) {
        ImageView(context).also { it.setImageResource(icon); addView(it, LinearLayout.LayoutParams(dp(28), dp(28))) }
        val field = EditText(context)
        field.id = View.generateViewId()
        field.isSaveEnabled = false
        field.inputType = InputType.TYPE_CLASS_NUMBER
        field.filters = arrayOf(InputFilter.LengthFilter(max.toString().length))
        field.imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        field.hint = empty
        field.contentDescription = label
        field.gravity = Gravity.CENTER
        field.setTextColor(getColor(R.color.wr_text))
        field.setSelectAllOnFocus(true)
        field.minHeight = dp(48)
        addView(field, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        var filling = false
        field.addTextChangedListener {
            if (!filling) {
                set((it.toString().toIntOrNull() ?: 0).coerceIn(0, max))
                changed()
            }
        }
        onChange {
            if (!field.hasFocus()) {
                filling = true
                field.setText(get().let { if (it == 0) "" else "$it" })
                filling = false
            }
        }
    }

    /** Three number fields. [what] names them for screen readers. */
    fun LinearLayout.resources(what: Int, get: () -> Res, set: (Res) -> Unit, oil: Boolean = true) = line {
        fun name(resource: Int) = getString(what) + " " + getString(resource)
        if (oil) number(R.drawable.ic_oil, name(R.string.res_oil), get = { get().oil }) { set(get().copy(oil = it)) }
        number(R.drawable.ic_iron, name(R.string.res_iron), get = { get().iron }) { set(get().copy(iron = it)) }
        number(R.drawable.ic_osr, name(R.string.res_osr), get = { get().osr }) { set(get().copy(osr = it)) }
    }

    fun LinearLayout.check(label: String, get: () -> Boolean, set: (Boolean) -> Unit) = CheckBox(context).also { box ->
        box.text = label
        box.textSize = 16f
        box.isSaveEnabled = false
        box.minHeight = dp(48)
        box.setTextColor(getColor(R.color.wr_text))
        addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        box.setOnClickListener { set(box.isChecked); changed() }
        onChange { box.isChecked = get() }
    }

    /** One card per nation. Closed it shows a summary, a tap opens the details. Only one card is open at a time. */
    fun LinearLayout.nationCards(nations: List<Nation>, summary: (Nation) -> String, details: LinearLayout.(Nation) -> Unit) {
        val bodies = mutableListOf<View>()
        for (n in nations) card(sideColor(n.allied)) {
            lateinit var body: LinearLayout
            val head = line {
                icon(n.icon, 40)
                column(1f) {
                    line {
                        text(17, bold = true) { getString(n.label) }.setPadding(0, 0, dp(6), 0)
                        flag(n, 16)
                    }
                    text(15, color = R.color.wr_muted) { summary(n) }
                }
            }
            val arrow = ImageView(context).also { it.setImageResource(R.drawable.ic_down); head.addView(it, LinearLayout.LayoutParams(dp(24), dp(24))) }
            head.contentDescription = getString(n.label)
            head.minimumHeight = dp(52)
            body = column { setPadding(0, dp(4), 0, dp(4)); details(n) }
            body.visibility = View.GONE
            bodies += body
            onChange { arrow.rotation = if (body.visibility == View.VISIBLE) 180f else 0f }
            head.setOnClickListener {
                val open = body.visibility != View.VISIBLE
                currentFocus?.clearFocus()
                bodies.forEach { it.visibility = View.GONE }
                body.visibility = if (open) View.VISIBLE else View.GONE
                changed()
            }
        }
    }

    /** A row of nation icons, the chosen one is framed. */
    fun LinearLayout.nationTabs(nations: Collection<Nation>, chosen: () -> Nation, choose: (Nation) -> Unit) = line {
        for (n in nations) {
            val tab = ImageButton(context)
            tab.setImageResource(n.icon)
            tab.contentDescription = getString(n.label)
            tab.scaleType = ImageView.ScaleType.FIT_CENTER
            tab.setPadding(dp(5), dp(5), dp(5), dp(5))
            tab.setOnClickListener { choose(n) }
            addView(tab, LinearLayout.LayoutParams(0, dp(52), 1f))
            onChange {
                tab.isSelected = n == chosen()
                // tinted by side, so allies and axis are told apart in the row
                val rest = getColor(if (n.allied) R.color.wr_allies_footer else R.color.wr_axis_footer)
                tab.background = box(if (tab.isSelected) getColor(R.color.wr_card) else rest, 10, if (tab.isSelected) sideColor(n.allied) else 0)
            }
        }
    }

    fun ask(title: String, message: String, yes: String, action: () -> Unit): AlertDialog =
        MaterialAlertDialogBuilder(this).setTitle(title).setMessage(rich(message, 16)).setPositiveButton(yes) { _, _ -> action() }.setNegativeButton(R.string.cancel, null).show()

    fun choose(title: String, options: List<String>, action: (Int) -> Unit) {
        MaterialAlertDialogBuilder(this).setTitle(title).setItems(options.map { rich(it, 18) }.toTypedArray()) { _, i -> action(i) }.show()
    }
}

private val MARK = Regex("""\[([a-z_]+)]|\*([^*]+)\*""")

/** Turns "[oil]" into the drawable ic_oil and "*text*" into bold text. A screen reader hears the word of the icon. */
fun Context.rich(source: String, size: Int): CharSequence {
    val out = SpannableStringBuilder()
    var last = 0
    for (m in MARK.findAll(source)) {
        out.append(source, last, m.range.first)
        last = m.range.last + 1
        val start = out.length
        val name = m.groupValues[1]
        val mark = ICONS[name]
        if (name.isNotEmpty() && mark == null) {
            out.append(m.value) // brackets in a name the player typed
            continue
        }
        val span = if (mark == null) {
            out.append(m.groupValues[2])
            StyleSpan(Typeface.BOLD)
        } else {
            val (drawable, word) = mark
            out.append(getString(word))
            val px = (size * 1.35f * resources.displayMetrics.scaledDensity).toInt()
            val icon = getDrawable(drawable)!!.apply { setBounds(0, 0, px, px) }
            ImageSpan(icon, if (Build.VERSION.SDK_INT >= 29) ImageSpan.ALIGN_CENTER else ImageSpan.ALIGN_BOTTOM)
        }
        out.setSpan(span, start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return out.append(source, last, source.length)
}

/** Every icon that may appear inside a text, with its word. Nations and units use their enum name in small letters. */
private val ICONS: Map<String, Pair<Int, Int>> by lazy {
    mapOf(
        "oil" to (R.drawable.ic_oil to R.string.res_oil), "iron" to (R.drawable.ic_iron to R.string.res_iron), "osr" to (R.drawable.ic_osr to R.string.res_osr),
        "goods" to (R.drawable.ic_goods to R.string.word_goods), "medal" to (R.drawable.ic_medal to R.string.word_medals),
        "stress" to (R.drawable.ic_stress to R.string.word_stress), "to" to (R.drawable.ic_to to R.string.word_to),
        "warning" to (R.drawable.ic_warning to R.string.word_warning), "done" to (R.drawable.ic_done to R.string.word_done),
        "cancel" to (R.drawable.ic_cancel to R.string.word_cancelled), "open" to (R.drawable.ic_open to R.string.word_open)
    ) + UnitType.values().associate { it.name.lowercase() to (it.icon to it.label) } +
        Area.values().associate { "area_" + it.name.lowercase() to (it.icon to it.label) } +
        CommandType.values().associate { "cmd_" + it.name.lowercase() to (it.icon to it.label) } +
        Nation.values().associate { "nation_" + it.name.lowercase() to (it.icon to it.label) } +
        // no word of their own: the colour is written next to every die
        DieColor.values().associate { "die_" + it.name.lowercase() to (it.icon to R.string.word_die) }
}

val Res.rich get() = "$oil [oil]  $iron [iron]  $osr [osr]"

/** Only the resources that are not zero. */
val Res.parts get() = listOf(oil to "oil", iron to "iron", osr to "osr").filter { it.first > 0 }.joinToString("  ") { "${it.first} [${it.second}]" }

val Order.rich get() = listOfNotNull(
    CommandType.of(command)?.let { "[cmd_${it.name.lowercase()}]" }, "*${command.ifEmpty { "?" }}*", "[to]",
    Area.of(region)?.let { "[area_${it.name.lowercase()}]" }, "*${region.ifEmpty { "?" }}*"
).joinToString(" ")

fun Context.tradeText(t: Trade) = if (t == Trade.NONE) getString(R.string.trade_none) else "${t.give.parts} [to] ${t.get.parts}"

/** "Infantry, offensive". */
fun Context.stanceTitle(s: Stance) = if (s.label == 0) getString(s.unit.label) else getString(R.string.stance_title, getString(s.unit.label), getString(s.label))

/** One decimal, written the way the language of the app writes numbers. */
fun Context.oneDecimal(v: Double): String = String.format(resources.configuration.locales[0], "%.1f", v)

fun Context.percent(p: Double) = when {
    p > 0 && p < .005 -> getString(R.string.under_one)
    p < 1 && p > .995 -> getString(R.string.over_99)
    else -> getString(R.string.percent, Math.round(p * 100).toInt())
}
