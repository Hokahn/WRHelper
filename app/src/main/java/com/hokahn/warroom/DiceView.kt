package com.hokahn.warroom

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View

/** Looks at a [DiceTable] from above. Drag to shake the dice, let go to throw them. */
class DiceView(context: Context, private val table: DiceTable, private val canThrow: () -> Boolean, private val thrown: () -> Unit, private val settled: () -> Unit) : View(context) {
    private val scale = 23 * resources.displayMetrics.density // pixels per unit, a die is two units high
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    private var last = 0L
    private var tracker: VelocityTracker? = null

    /** True from the throw until the result has been read. */
    var waiting = false

    init {
        contentDescription = "Dice table. Drag and let go to throw."
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        table.halfWidth = maxOf(4.0, w / 2 / scale.toDouble())
        table.halfLength = maxOf(3.0, h / 2 / scale.toDouble())
        if (!table.rolling) table.spread()
    }

    fun throwDice() {
        if (waiting || !canThrow()) return
        table.roll()
        start()
    }

    private fun start() {
        waiting = true
        last = 0
        thrown()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(context.getColor(R.color.wr_felt))
        if (table.rolling && tracker == null) {
            val now = System.nanoTime()
            table.step(if (last == 0L) 1 / 60.0 else minOf((now - last) / 1e9, .05))
            last = now
            postInvalidateOnAnimation()
        }
        for (d in table.dice.sortedBy { it.pos.y }) draw(canvas, d)
        if (waiting && !table.rolling) {
            waiting = false
            post { settled() }
        }
    }

    private fun draw(canvas: Canvas, d: Die) {
        val size = scale * (1 + (d.pos.y - 1) * .05).toFloat() // higher dice look a bit larger
        val cx = width / 2f + d.pos.x.toFloat() * scale
        val cy = height / 2f + d.pos.z.toFloat() * scale
        fill.color = 0x40000000
        canvas.drawCircle(cx + size * .3f, cy + size * .3f, scale, fill)
        for ((i, five) in Dodecahedron.sides.withIndex()) {
            val up = d.turn(Dodecahedron.normals[i]).y
            if (up <= .02) continue
            path.rewind()
            five.forEachIndexed { k, c ->
                val p = d.turn(Dodecahedron.corners[c])
                val x = cx + p.x.toFloat() * size
                val y = cy + p.z.toFloat() * size
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val base = d.colors[i].argb
            val light = .45f + .55f * up.toFloat()
            fill.color = Color.rgb((Color.red(base) * light).toInt(), (Color.green(base) * light).toInt(), (Color.blue(base) * light).toInt())
            canvas.drawPath(path, fill)
            edge.color = 0xCC1A1A1A.toInt()
            edge.strokeWidth = resources.displayMetrics.density
            canvas.drawPath(path, edge)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && (waiting || !canThrow())) return false
        parent?.requestDisallowInterceptTouchEvent(true)
        val t = tracker ?: VelocityTracker.obtain().also { tracker = it }
        t.addMovement(e)
        val x = (e.x - width / 2f) / scale.toDouble()
        val z = (e.y - height / 2f) / scale.toDouble()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> table.hold(x, z)
            MotionEvent.ACTION_UP -> {
                t.computeCurrentVelocity(1000)
                table.release(t.xVelocity / scale.toDouble(), t.yVelocity / scale.toDouble())
                t.recycle()
                tracker = null
                performClick()
                start()
            }
            MotionEvent.ACTION_CANCEL -> {
                t.recycle()
                tracker = null
                table.release(0.0, 0.0)
                start()
            }
        }
        invalidate()
        return true
    }
}
