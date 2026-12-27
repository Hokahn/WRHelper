package com.hokahn.warroom

import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt

// Physics of the dice table, no Android code. Idea taken from the owner's dice game: nothing decides the result
// beforehand, the colour is read from the die once it lies still. Reasons: docs/DECISIONS.md

data class Vec(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = Vec(x * k, y * k, z * k)
    infix fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length get() = sqrt(this dot this)
    fun unit() = this * (1 / length)
}

/** A regular dodecahedron. The distance from its centre to a side is 1. */
object Dodecahedron {
    private val phi = (1 + sqrt(5.0)) / 2
    private val signs = listOf(-1.0, 1.0)
    private fun turned(a: Double, b: Double, c: Double) = listOf(Vec(a, b, c), Vec(c, a, b), Vec(b, c, a))

    /** The directions of the twelve sides. */
    val normals = signs.flatMap { s -> signs.flatMap { t -> turned(0.0, s * phi, t) } }.map { it.unit() }
    private val raw = signs.flatMap { x -> signs.flatMap { y -> signs.map { z -> Vec(x, y, z) } } } + signs.flatMap { s -> signs.flatMap { t -> turned(0.0, s / phi, t * phi) } }
    val corners = raw.map { it * (1 / raw.maxOf { r -> r dot normals[0] }) }

    /** The five corners of every side, in order around it. */
    val sides = normals.map { n ->
        val five = corners.indices.filter { corners[it] dot n > .999 }
        val u = (corners[five[0]] - n).unit()
        val v = n cross u
        five.sortedBy { kotlin.math.atan2(corners[it] dot v, corners[it] dot u) }
    }
}

class Die(val colors: List<DieColor>) {
    var pos = Vec(0.0, 1.0, 0.0)
    var speed = Vec(0.0, 0.0, 0.0)
    var spin = Vec(0.0, 0.0, 0.0)

    /** The three axes of the die. */
    var axes = listOf(Vec(1.0, 0.0, 0.0), Vec(0.0, 1.0, 0.0), Vec(0.0, 0.0, 1.0))
    var still = 0.0
    var lies = true

    fun turn(p: Vec) = axes[0] * p.x + axes[1] * p.y + axes[2] * p.z
    val top get() = Dodecahedron.normals.indices.maxByOrNull { turn(Dodecahedron.normals[it]).y }!!
    val color get() = colors[top]

    fun rotate(by: Vec) {
        val a = axes[0] + (by cross axes[0])
        val b = axes[1] + (by cross axes[1])
        val x = a.unit()
        val y = (b - x * (x dot b)).unit()
        axes = listOf(x, y, x cross y)
    }

    /** Puts the die flat on the side it is closest to. */
    fun layDown() {
        repeat(8) { rotate(turn(Dodecahedron.normals[top]) cross Vec(0.0, 1.0, 0.0)) }
        pos = pos.copy(y = 1.0)
        speed = Vec(0.0, 0.0, 0.0)
        spin = speed
        lies = true
    }
}

/** A table with walls. One unit is half the height of a die. */
class DiceTable(var halfWidth: Double, var halfLength: Double, private val random: Random) {
    var dice = listOf<Die>()
        private set
    private var time = 0.0
    val rolling get() = dice.any { !it.lies }

    fun setCount(n: Int) {
        dice = List(n) { i -> Die(DieColor.sides).also { it.pos = Vec((i % 5 - (minOf(n, 5) - 1) / 2.0) * 2.6, 1.0, if (n > 5) (i / 5) * 2.8 - 1.4 else 0.0); tumble(it); it.layDown() } }
    }

    private fun swing(size: Double) = (random.nextDouble() * 2 - 1) * size

    /** A new random position in space. All sides are then equally likely, because the body is the same towards every side. */
    private fun tumble(d: Die) {
        fun gauss() = Vec(random.nextGaussian(), random.nextGaussian(), random.nextGaussian())
        val x = gauss().unit()
        val y = gauss().let { it - x * (x dot it) }.unit()
        d.axes = listOf(x, y, x cross y)
    }

    /** The dice in the closed hand at this point. Called again and again while the finger moves. */
    fun hold(x: Double, z: Double) = dice.forEachIndexed { i, d ->
        tumble(d)
        val angle = i * 2.4
        val far = .75 * sqrt(i.toDouble())
        d.pos = inside(Vec(x + kotlin.math.cos(angle) * far + swing(.2), 4.0 + swing(.5), z + kotlin.math.sin(angle) * far + swing(.2)))
        d.lies = false
    }

    private fun inside(p: Vec) = p.copy(x = p.x.coerceIn(-halfWidth + 1.3, halfWidth - 1.3), z = p.z.coerceIn(-halfLength + 1.3, halfLength - 1.3))

    /** Lets go of the held dice with the speed of the finger. */
    fun release(vx: Double, vz: Double) {
        time = 0.0
        val push = Vec(vx, 0.0, vz).let { if (it.length > 35) it * (35 / it.length) else it }
        for (d in dice) {
            d.speed = push + Vec(swing(7.0), swing(3.0), swing(7.0))
            d.spin = Vec(swing(20.0), swing(20.0), swing(20.0))
            d.still = 0.0
            d.lies = false
        }
    }

    /** A throw without a finger. */
    fun roll() {
        val side = if (random.nextBoolean()) 1.0 else -1.0
        hold(swing(halfWidth), side * halfLength)
        release(swing(12.0), -side * 25)
    }

    fun step(seconds: Double) = repeat((seconds / STEP).toInt().coerceIn(1, 24)) { step() }

    private fun step() {
        time += STEP
        for (d in dice) if (!d.lies) {
            d.speed = (d.speed + Vec(0.0, -GRAVITY * STEP, 0.0)) * .9995
            d.spin = d.spin * .998
            d.pos += d.speed * STEP
            d.rotate(d.spin * STEP)
            touch(d, Vec(0.0, 1.0, 0.0), 0.0)
            touch(d, Vec(1.0, 0.0, 0.0), -halfWidth)
            touch(d, Vec(-1.0, 0.0, 0.0), -halfWidth)
            touch(d, Vec(0.0, 0.0, 1.0), -halfLength)
            touch(d, Vec(0.0, 0.0, -1.0), -halfLength)
        }
        for (i in dice.indices) for (j in 0 until i) push(dice[i], dice[j])
        for (d in dice) if (!d.lies) {
            val flat = d.pos.y < 1.02 && d.turn(Dodecahedron.normals[d.top]).y > .998
            d.still = if (flat && d.speed.length < .8 && d.spin.length < .8) d.still + STEP else 0.0
            if (d.still > .1 || time > LONGEST) d.layDown()
        }
        if (!rolling) spread()
    }

    /** Moves lying dice apart and back onto the table, so every top face can be seen. Their colours stay. */
    fun spread() {
        repeat(60) {
            for (d in dice) d.pos = inside(d.pos)
            for (i in dice.indices) for (j in 0 until i) {
                val between = dice[i].pos - dice[j].pos
                val gap = 2.5 - between.length
                if (gap <= 0) continue
                val shift = (if (between.length < 1e-3) Vec(1.0, 0.0, 0.0) else between.unit()) * (gap / 2)
                dice[i].pos = inside(dice[i].pos + shift)
                dice[j].pos = inside(dice[j].pos - shift)
            }
        }
    }

    /** Corners that went through the plane [n] bounce back, with friction. */
    private fun touch(d: Die, n: Vec, height: Double) {
        if ((d.pos dot n) - height > 1.27) return
        var deepest = 0.0
        for (corner in Dodecahedron.corners) {
            val arm = d.turn(corner)
            val depth = height - ((d.pos + arm) dot n)
            if (depth <= 0) continue
            deepest = maxOf(deepest, depth)
            val v = d.speed + (d.spin cross arm)
            val into = v dot n
            if (into >= 0) continue
            val j = -(1 + if (into < -3) BOUNCE else 0.0) * into / (1 + (arm cross n).let { it dot it } / INERTIA)
            impulse(d, arm, n * j)
            val slide = v - n * into
            val s = slide.length
            if (s < 1e-6) continue
            val t = slide * (1 / s)
            impulse(d, arm, t * -minOf(FRICTION * j, s / (1 + (arm cross t).let { it dot it } / INERTIA)))
        }
        d.pos += n * deepest
    }

    private fun impulse(d: Die, arm: Vec, j: Vec) {
        d.speed += j
        d.spin += (arm cross j) * (1 / INERTIA)
    }

    /** Two dice push each other sideways only, so none can come to rest on top of another. */
    private fun push(a: Die, b: Die) {
        val between = a.pos - b.pos
        if (abs(between.y) > 2 * RADIUS || between.length > 2 * RADIUS || a.lies && b.lies) return
        var flat = between.copy(y = 0.0)
        if (flat.length < 1e-3) flat = Vec(swing(1.0) + .01, 0.0, swing(1.0))
        val n = flat.unit()
        val gap = sqrt(maxOf(0.0, 4 * RADIUS * RADIUS - between.y * between.y)) - flat.length
        if (gap <= 0) return
        val shift = n * minOf(gap / 2, .05)
        a.pos = inside(a.pos + shift)
        b.pos = inside(b.pos - shift)
        val closing = (a.speed - b.speed) dot n
        if (closing >= 0) return
        val j = n * (-.65 * closing)
        // A die that already lies is moved but not turned: its colour is settled.
        if (!a.lies) a.speed += j
        if (!b.lies) b.speed -= j
    }

    private companion object {
        const val STEP = 1 / 240.0
        const val GRAVITY = 90.0
        const val BOUNCE = .4
        const val FRICTION = .35
        const val INERTIA = .49 // solid dodecahedron with mass 1
        const val RADIUS = 1.15
        const val LONGEST = 5.0
    }
}
