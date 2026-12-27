package com.hokahn.warroom

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class Phase(val label: String, val screen: Class<out GameActivity>) {
    ROUND_START("Economy", RoundStartActivity::class.java),
    PLANNING("Planning", PlanningActivity::class.java),
    MOVEMENT("Movement", ExecutionActivity::class.java),
    MORALE("Morale", MoraleActivity::class.java),
    PRODUCTION("Production", ProductionActivity::class.java),
    SUMMARY("Summary", ProductionSummaryActivity::class.java);

    val timed get() = this == PLANNING || this == PRODUCTION
}

/**
 * Only inputs are stored. Results (resources left, new zone) are calculated by [Rules] when needed
 * and move into the next round in [GameState.nextRound] only, so going back never counts anything twice.
 */
class NationState {
    // carried from round to round
    var stock = Res()
    var income = Res()
    var zone = Zone.WHITE
    var stress = 0
    var medals = 0
    var disrupted = false

    // this round only
    var collected = Res()
    var bid = 0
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
    val calculated get() = stock + collected - Res(oil = bid)

    fun toJson() = JSONObject().put("stock", res(stock)).put("income", res(income)).put("zone", zone.name).put("stress", stress)
        .put("medals", medals).put("disrupted", disrupted).put("collected", res(collected)).put("bid", bid)
        .put("orders", JSONArray(orders.map { JSONArray(listOf(it.command, it.region, it.status.name)) }))
        .put("losses", counts(losses)).put("otherStress", otherStress).put("medalsWon", medalsWon).put("medalsUsed", medalsUsed)
        .put("stepBack", stepBack).put("homeless", homeless).put("adjust", res(adjust)).put("trade", trade.name)
        .put("purchases", counts(purchases)).put("goodsPaid", res(goodsPaid))

    companion object {
        private fun res(r: Res) = JSONArray(listOf(r.oil, r.iron, r.osr))
        private fun counts(m: Map<UnitType, Int>) = JSONObject(m.filterValues { it > 0 }.mapKeys { it.key.name })
        private fun JSONObject.res(key: String) = optJSONArray(key)?.let { Res(it.getInt(0), it.getInt(1), it.getInt(2)) } ?: Res()
        private fun JSONObject.readCounts(key: String, into: MutableMap<UnitType, Int>) {
            optJSONObject(key)?.let { o -> o.keys().forEach { into[UnitType.valueOf(it)] = o.getInt(it) } }
        }

        // A field that is missing in an older file keeps its default, so new fields need no migration.
        fun fromJson(j: JSONObject) = NationState().apply {
            stock = j.res("stock")
            income = j.res("income")
            zone = Zone.valueOf(j.optString("zone", zone.name))
            stress = j.optInt("stress")
            medals = j.optInt("medals")
            disrupted = j.optBoolean("disrupted")
            collected = j.res("collected")
            bid = j.optInt("bid")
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

class GameState(val id: String, val name: String, val scenario: Scenario, val timerMinutes: Int, nationList: Collection<Nation>) {
    var round = 1
    var phase = Phase.ROUND_START
    var remainingMillis = 0L
    val nations: Map<Nation, NationState> = nationList.associateWith { NationState() }.toMutableMap()
    var turnOrder: List<Nation> = nationList.toList()
    val past = mutableListOf<GameState>()

    fun state(n: Nation) = nations.getValue(n)
    fun threshold(n: Nation) = scenario.thresholds.getValue(n)
    fun morale(n: Nation) = Rules.morale(state(n), threshold(n))
    fun maxOrders(n: Nation) = Rules.maxOrders(n, scenario, state(n).disrupted)
    val bothSides get() = nations.keys.any { it.allied } && nations.keys.any { !it.allied }

    fun enter(next: Phase) {
        phase = next
        remainingMillis = if (next.timed) timerMinutes * 60_000L else 0
    }

    /** Red zone or worse: no new resources. The remembered income stays for later. */
    fun collectIncome() = nations.values.forEach { it.collected = if (it.zone >= Zone.RED) Res() else it.income }

    fun drawTurnOrder() {
        turnOrder = Rules.turnOrder(nations.mapValues { it.value.bid })
    }

    /** The one place where results of a round become the start of the next one. */
    fun nextRound(): GameState = GameState(id, name, scenario, timerMinutes, nations.keys).also { new ->
        new.round = round + 1
        new.past += past
        new.past += this
        past.clear()
        for ((n, old) in nations) new.state(n).run {
            val production = Rules.production(old)
            val morale = morale(n)
            stock = production.left
            income = old.income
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

    companion object {
        fun fromJson(j: JSONObject): GameState {
            val list = j.getJSONArray("nations").let { a -> List(a.length()) { a.getJSONObject(it) } }
            val states = list.associate { Nation.valueOf(it.getString("nation")) to NationState.fromJson(it) }
            return GameState(j.getString("id"), j.getString("name"), Scenario.valueOf(j.getString("scenario")), j.optInt("timerMinutes"), states.keys).apply {
                round = j.optInt("round", 1)
                phase = Phase.valueOf(j.getString("phase"))
                remainingMillis = j.optLong("remainingMillis")
                (nations as MutableMap).putAll(states)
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
