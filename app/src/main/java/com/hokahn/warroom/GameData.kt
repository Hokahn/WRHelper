package com.hokahn.warroom

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** The jobs the app can take over in a game, picked when the game starts. */
enum class Part(val label: Int) {
    ORDERS(R.string.part_orders), MORALE(R.string.part_morale), PRODUCTION(R.string.part_production)
}

/** The screens of a round. A screen is shown if the game uses one of its [parts]. */
enum class Phase(val label: Int, val screen: Class<out GameActivity>, val parts: Set<Part>) {
    ROUND_START(R.string.phase_economy, RoundStartActivity::class.java, setOf(Part.MORALE, Part.PRODUCTION)),
    PLANNING(R.string.phase_planning, PlanningActivity::class.java, setOf(Part.ORDERS)),
    MOVEMENT(R.string.phase_movement, ExecutionActivity::class.java, setOf(Part.ORDERS)),
    MORALE(R.string.phase_morale, MoraleActivity::class.java, setOf(Part.MORALE)),
    PRODUCTION(R.string.phase_production, ProductionActivity::class.java, setOf(Part.PRODUCTION)),
    SUMMARY(R.string.phase_summary, ProductionSummaryActivity::class.java, setOf(Part.PRODUCTION));

    val timed get() = this == PLANNING || this == PRODUCTION
}

/**
 * Only inputs are stored. Results (resources left, new zone) are calculated by [Rules] when needed
 * and move into the next round in [GameState.nextRound] only, so going back never counts anything twice.
 */
class NationState {
    // carried from round to round
    var stock = Res()
    var income = Res() // typed by hand, used while the territory list is off
    var incomeFix = Res() // typed changes on top of the territory list
    var zone = Zone.WHITE
    var stress = 0
    var medals = 0
    var disrupted = false

    // this round only
    var collected = Res()
    var bid = 0
    /** Resources paid after battles to repair damaged units, before the trade. */
    var repairs = Res()
    val orders = MutableList(Rules.SLOTS) { Order() }
    val losses = mutableMapOf<UnitType, Int>()
    var otherStress = 0
    var medalsWon = 0
    var medalsUsed = 0
    var stepBack = false
    var homeless = false
    var adjust = Res()
    var trade = Trade.NONE
    val purchases = mutableMapOf<UnitType, Int>()
    var goodsPaid = Res()

    /** What the nation should own before production. [adjust] holds the correction typed by the player. */
    val calculated get() = stock + collected - Res(oil = bid) - repairs

    fun toJson() = JSONObject().put("stock", res(stock)).put("income", res(income)).put("incomeFix", res(incomeFix)).put("zone", zone.name).put("stress", stress)
        .put("medals", medals).put("disrupted", disrupted).put("collected", res(collected)).put("bid", bid).put("repairs", res(repairs))
        .put("orders", JSONArray(orders.map { JSONArray(listOf(it.command, it.region, it.status.name)) }))
        .put("losses", counts(losses)).put("otherStress", otherStress).put("medalsWon", medalsWon).put("medalsUsed", medalsUsed)
        .put("stepBack", stepBack).put("homeless", homeless).put("adjust", res(adjust)).put("trade", trade.name)
        .put("purchases", counts(purchases)).put("goodsPaid", res(goodsPaid))

    companion object {
        internal fun res(r: Res) = JSONArray(listOf(r.oil, r.iron, r.osr))
        internal fun res(a: JSONArray) = Res(a.getInt(0), a.getInt(1), a.getInt(2))
        private fun counts(m: Map<UnitType, Int>) = JSONObject(m.filterValues { it > 0 }.mapKeys { it.key.name })
        private fun JSONObject.res(key: String) = optJSONArray(key)?.let { res(it) } ?: Res()
        private fun JSONObject.readCounts(key: String, into: MutableMap<UnitType, Int>) {
            optJSONObject(key)?.let { o -> o.keys().forEach { into[UnitType.valueOf(it)] = o.getInt(it) } }
        }

        // A field that is missing in an older file keeps its default, so new fields need no migration.
        fun fromJson(j: JSONObject) = NationState().apply {
            stock = j.res("stock")
            income = j.res("income")
            incomeFix = j.res("incomeFix")
            zone = Zone.valueOf(j.optString("zone", zone.name))
            stress = j.optInt("stress")
            medals = j.optInt("medals")
            disrupted = j.optBoolean("disrupted")
            collected = j.res("collected")
            bid = j.optInt("bid")
            repairs = j.res("repairs")
            j.optJSONArray("orders")?.let { a ->
                for (i in 0 until a.length()) a.getJSONArray(i).let { orders[i] = Order(it.getString(0), it.getString(1), OrderStatus.valueOf(it.getString(2))) }
            }
            j.readCounts("losses", losses)
            otherStress = j.optInt("otherStress")
            medalsWon = j.optInt("medalsWon")
            medalsUsed = j.optInt("medalsUsed")
            stepBack = j.optBoolean("stepBack")
            homeless = j.optBoolean("homeless")
            adjust = j.res("adjust")
            trade = Trade.valueOf(j.optString("trade", trade.name))
            j.readCounts("purchases", purchases)
            goodsPaid = j.res("goodsPaid")
        }
    }
}

/** One change on the territory screen: what the territory was before, so it can be taken back. */
data class TerritoryChange(val code: String, val owner: Nation, val embattled: Res?, val captured: Boolean)

class GameState(
    val id: String, val name: String, val scenario: Scenario, val timerMinutes: Int, nationList: Collection<Nation>,
    val parts: Set<Part> = Part.values().toSet(),
    /** Cover the secret screens when the phone goes to the other side. */
    val cover: Boolean = true
) {
    /** The screens of one round, in order. */
    val phases = Phase.values().filter { p -> p.parts.any { it in parts } }
    var round = 1
    var phase = phases.first()
    var remainingMillis = 0L
    val nations: Map<Nation, NationState> = nationList.associateWith { NationState() }.toMutableMap()
    var turnOrder: List<Nation> = nationList.toList()
    val past = mutableListOf<GameState>()

    /** Income comes from the territory list. Off in games saved by version 1.1, so their numbers stay as typed. */
    var fromMap = true
    /** Territories that changed hands. */
    val owners = mutableMapOf<String, Nation>()
    /** Embattled territories with the income typed from the striped side of their card. */
    val embattled = mutableMapOf<String, Res>()
    /** Changes of this round on the territory screen, newest last. */
    val changes = mutableListOf<TerritoryChange>()

    init { enter(phase) } // a timed first screen needs its timer

    fun state(n: Nation) = nations.getValue(n)
    fun threshold(n: Nation) = scenario.thresholds.getValue(n)
    fun maxOrders(n: Nation) = Rules.maxOrders(n, scenario, state(n).disrupted)
    val bothSides get() = nations.keys.any { it.allied } && nations.keys.any { !it.allied }
    val coversScreen get() = cover && bothSides
    /** Every nation of the scenario is played on this phone, so it knows the whole turn order. */
    val allNations get() = nations.keys.containsAll(scenario.thresholds.keys)
    /** The side this phone plays, or null when it plays both. */
    val onlySide get() = if (bothSides) null else nations.keys.first().allied

    fun uses(part: Part) = part in parts

    /** The screen after [p], or null if [p] ends the round. */
    fun after(p: Phase) = phases.firstOrNull { it > p }

    /** Where "<" leads from [p], or null for the list of games. Never back into secret planning or the round start. */
    fun before(p: Phase) = phases.lastOrNull { it < p && it >= Phase.MOVEMENT }

    /** Without income and units the round starts with a look at the morale, so it is not called "Economy". */
    fun label(p: Phase) = if (p == Phase.ROUND_START && !uses(Part.PRODUCTION)) R.string.phase_start else p.label

    /** Without the morale part the app keeps the zone as typed and counts nothing. */
    fun morale(n: Nation) = if (uses(Part.MORALE)) Rules.morale(state(n), threshold(n))
    else state(n).run { Rules.Morale(0, 0, 0, zone, stress, medals, false) }

    fun enter(next: Phase) {
        phase = next
        remainingMillis = if (next.timed) timerMinutes * 60_000L else 0
    }

    fun owner(t: Territory) = owners[t.code] ?: t.home
    fun territories(n: Nation) = Territories.of(scenario).filter { owner(it) == n }

    fun mapIncome(n: Nation): Res {
        val sum = territories(n).fold(Res()) { sum, t -> sum + (embattled[t.code] ?: t.income) }
        return if (n == Nation.CHINA) sum.copy(oil = 0) else sum // China neither gains nor spends oil
    }

    /** Income per round of a nation on this phone. */
    fun income(n: Nation) = if (fromMap) (mapIncome(n) + state(n).incomeFix).atLeastZero() else state(n).income

    fun setIncome(n: Nation, typed: Res) {
        if (fromMap) state(n).incomeFix = typed - mapIncome(n) else state(n).income = typed
    }

    fun useMap(on: Boolean) {
        if (!on && fromMap) nations.keys.forEach { state(it).income = income(it) } // the numbers on screen stay
        fromMap = on
    }

    /** A capture in battle also brings stress to the loser and medals to the winner, if they are on this phone. */
    fun give(t: Territory, to: Nation, captured: Boolean) {
        val from = owner(t)
        changes += TerritoryChange(t.code, from, embattled[t.code], captured)
        if (captured) {
            nations[from]?.let { it.otherStress += t.value }
            nations[to]?.let { it.medalsWon += medalsFor(t) }
            embattled.remove(t.code)
        }
        if (to == t.home) owners.remove(t.code) else owners[t.code] = to
    }

    fun medalsFor(t: Territory) = if (t.capital) 3 else 1

    /** The income typed from the striped side of the card, or null when the fighting there is over. */
    fun setEmbattled(t: Territory, income: Res?) {
        if (embattled[t.code] == income) return
        changes += TerritoryChange(t.code, owner(t), embattled[t.code], false)
        if (income == null) embattled.remove(t.code) else embattled[t.code] = income
    }

    /** Takes back the newest change. Stress and medals of a capture come off again, so corrections typed since then stay. */
    fun undo() {
        val c = changes.removeLastOrNull() ?: return
        val t = Territories.of(scenario).first { it.code == c.code }
        if (c.captured) {
            nations[c.owner]?.let { it.otherStress = maxOf(it.otherStress - t.value, 0) }
            nations[owner(t)]?.let { it.medalsWon = maxOf(it.medalsWon - medalsFor(t), 0) }
        }
        if (c.owner == t.home) owners.remove(t.code) else owners[t.code] = c.owner
        if (c.embattled == null) embattled.remove(t.code) else embattled[t.code] = c.embattled
    }

    /** Red zone or worse: no new resources. The remembered income stays for later. */
    fun collectIncome() {
        if (uses(Part.PRODUCTION)) nations.forEach { (n, s) -> s.collected = if (s.zone >= Zone.RED) Res() else income(n) }
    }

    fun drawTurnOrder() {
        turnOrder = Rules.turnOrder(nations.mapValues { it.value.bid })
    }

    /** The one place where results of a round become the start of the next one. */
    fun nextRound(): GameState = GameState(id, name, scenario, timerMinutes, nations.keys, parts, cover).also { new ->
        new.round = round + 1
        new.past += past
        new.past += this
        past.clear()
        new.fromMap = fromMap
        new.owners += owners
        new.embattled += embattled
        for ((n, old) in nations) new.state(n).run {
            val production = Rules.production(old)
            val morale = morale(n)
            // Without income and units the resources stay, or an oil bid would be taken off for nothing.
            stock = if (uses(Part.PRODUCTION)) production.left else old.stock
            income = old.income
            incomeFix = old.incomeFix
            zone = morale.zone
            stress = morale.stress
            medals = morale.medals + production.goods
            // A manual tick survives as long as the zone does not change.
            disrupted = if (zone == old.zone) old.disrupted else zone >= Zone.ORANGE
        }
    }

    fun toJson(): JSONObject = JSONObject().put("version", 1).put("id", id).put("name", name).put("scenario", scenario.name)
        .put("timerMinutes", timerMinutes).put("round", round).put("phase", phase.name).put("remainingMillis", remainingMillis)
        .put("nations", JSONArray(nations.map { (n, s) -> s.toJson().put("nation", n.name) }))
        .put("turnOrder", JSONArray(turnOrder.map { it.name })).put("past", JSONArray(past.map { it.toJson() }))
        .put("parts", JSONArray(parts.map { it.name })).put("cover", cover)
        .put("fromMap", fromMap).put("owners", JSONObject(owners.mapValues { it.value.name }))
        .put("embattled", JSONObject(embattled.mapValues { NationState.res(it.value) }))
        .put("changes", JSONArray(changes.map { JSONArray(listOf(it.code, it.owner.name, it.embattled?.let { r -> NationState.res(r) } ?: JSONObject.NULL, it.captured)) }))

    companion object {
        fun fromJson(j: JSONObject): GameState {
            val list = j.getJSONArray("nations").let { a -> List(a.length()) { a.getJSONObject(it) } }
            val states = list.associate { Nation.valueOf(it.getString("nation")) to NationState.fromJson(it) }
            // missing in saves up to version 1.4, where the app did everything
            val parts = j.optJSONArray("parts")?.let { a -> List(a.length()) { Part.valueOf(a.getString(it)) }.toSet() } ?: Part.values().toSet()
            return GameState(
                j.getString("id"), j.getString("name"), Scenario.valueOf(j.getString("scenario")), j.optInt("timerMinutes"), states.keys,
                parts, j.optBoolean("cover", true)
            ).apply {
                round = j.optInt("round", 1)
                phase = Phase.valueOf(j.getString("phase"))
                remainingMillis = j.optLong("remainingMillis")
                (nations as MutableMap).putAll(states)
                fromMap = j.optBoolean("fromMap") // missing in version 1.1 saves
                j.optJSONObject("owners")?.let { o -> o.keys().forEach { owners[it] = Nation.valueOf(o.getString(it)) } }
                j.optJSONObject("embattled")?.let { o -> o.keys().forEach { embattled[it] = NationState.res(o.getJSONArray(it)) } }
                j.optJSONArray("changes")?.let { a ->
                    for (i in 0 until a.length()) a.getJSONArray(i).let { c ->
                        changes += TerritoryChange(c.getString(0), Nation.valueOf(c.getString(1)), c.optJSONArray(2)?.let { NationState.res(it) }, c.getBoolean(3))
                    }
                }
                j.optJSONArray("turnOrder")?.let { a -> turnOrder = List(a.length()) { Nation.valueOf(a.getString(it)) } }
                j.optJSONArray("past")?.let { a -> for (i in 0 until a.length()) past += fromJson(a.getJSONObject(i)) }
            }
        }
    }
}

/** Saved games: one JSON file per game, named after a random id, so a game name may hold any character. */
object GameData {
    var activeGame: GameState? = null

    private fun file(c: Context, id: String) = File(c.filesDir, "game_$id.json")
    private fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun newId(): String = UUID.randomUUID().toString()

    fun activate(c: Context, game: GameState) {
        activeGame = game
        prefs(c).edit().putString("active", game.id).apply()
    }

    /** Brings the game back after Android has ended the app in the background. */
    fun restore(c: Context): GameState? = activeGame
        ?: prefs(c).getString("active", null)?.let { runCatching { read(file(c, it)) }.getOrNull() }?.also { activeGame = it }

    fun save(c: Context): Boolean {
        val game = activeGame ?: return false
        val target = AtomicFile(file(c, game.id))
        return runCatching {
            val out = target.startWrite()
            try {
                out.write(game.toJson().toString().toByteArray())
                target.finishWrite(out)
            } catch (e: Exception) {
                target.failWrite(out)
                throw e
            }
        }.isSuccess
    }

    fun delete(c: Context, id: String) {
        AtomicFile(file(c, id)).delete()
        if (activeGame?.id == id) activeGame = null
    }

    /** Readable games, newest first, and the number of files that could not be read. */
    fun list(c: Context): Pair<List<GameState>, Int> {
        val files = c.filesDir.listFiles { f -> f.name.startsWith("game_") && f.name.endsWith(".json") }.orEmpty().sortedByDescending { it.lastModified() }
        val games = files.mapNotNull { runCatching { read(it) }.getOrNull() }
        return games to files.size - games.size
    }

    private fun read(f: File) = GameState.fromJson(JSONObject(String(AtomicFile(f).readFully())))
}
