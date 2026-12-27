package com.hokahn.warroom

import kotlin.math.min

// All calculations of the app. No Android code in here, so RulesTest can check every number.
// Sources and reasons: docs/DECISIONS.md

data class Res(val oil: Int = 0, val iron: Int = 0, val osr: Int = 0) {
    operator fun plus(o: Res) = Res(oil + o.oil, iron + o.iron, osr + o.osr)
    operator fun minus(o: Res) = Res(oil - o.oil, iron - o.iron, osr - o.osr)
    operator fun times(n: Int) = Res(oil * n, iron * n, osr * n)
    val total get() = oil + iron + osr
    val valid get() = oil >= 0 && iron >= 0 && osr >= 0
}

enum class Nation(val label: String, val icon: Int, val allied: Boolean) {
    COMMONWEALTH("British Commonwealth", R.drawable.ic_commonwealth, true),
    SOVIET("Soviet Union", R.drawable.ic_soviet, true),
    USA("United States", R.drawable.ic_usa, true),
    CHINA("China", R.drawable.ic_china, true),
    GERMANY("Germany", R.drawable.ic_germany, false),
    ITALY("Italy", R.drawable.ic_italy, false),
    JAPAN("Japan", R.drawable.ic_japan, false)
}

/** The nations of a scenario with their stress thresholds. */
enum class Scenario(val label: String, val thresholds: Map<Nation, Int>) {
    GLOBAL("Global War", mapOf(Nation.COMMONWEALTH to 6, Nation.SOVIET to 6, Nation.USA to 5, Nation.CHINA to 4, Nation.GERMANY to 6, Nation.ITALY to 4, Nation.JAPAN to 7)),
    EUROPE("War in Europe", mapOf(Nation.COMMONWEALTH to 4, Nation.SOVIET to 5, Nation.USA to 4, Nation.GERMANY to 6, Nation.ITALY to 4)),
    PACIFIC("War in the Pacific", mapOf(Nation.COMMONWEALTH to 4, Nation.USA to 4, Nation.CHINA to 4, Nation.JAPAN to 6)),
    AFRICA("North Africa", mapOf(Nation.COMMONWEALTH to 4, Nation.USA to 4, Nation.GERMANY to 6, Nation.ITALY to 4)),
    EASTERN("Eastern Front", mapOf(Nation.SOVIET to 6, Nation.GERMANY to 6))
}

enum class Zone(val label: String, val color: Int, val effect: String) {
    WHITE("White", 0xFFFFFFFF.toInt(), "No penalty"),
    BLUE("Blue", 0xFF9DBDF0.toInt(), "Pay 3 resources"),
    YELLOW("Yellow", 0xFFF3D24B.toInt(), "Rails and ports blocked"),
    ORANGE("Orange", 0xFFF0A24A.toInt(), "3 fewer orders"),
    RED("Red", 0xFFE88080.toInt(), "No new resources"),
    GRAY("Gray", 0xFFB4B4B4.toInt(), "Remove units equal to stress")
}

/** [points] are the casualty points of one lost unit. */
enum class UnitType(val label: String, val icon: Int, val cost: Res, val points: Int) {
    INF("Infantry", R.drawable.ic_inf, Res(0, 0, 2), 2),
    ART("Artillery", R.drawable.ic_art, Res(0, 2, 1), 2),
    ARM("Armor", R.drawable.ic_arm, Res(1, 2, 1), 4),
    FTR("Fighter", R.drawable.ic_ftr, Res(2, 1, 1), 4),
    BMR("Bomber", R.drawable.ic_bmr, Res(2, 2, 1), 6),
    SS("Submarine", R.drawable.ic_ss, Res(1, 2, 1), 6),
    CR("Cruiser", R.drawable.ic_cr, Res(2, 3, 2), 10),
    CV("Carrier", R.drawable.ic_cv, Res(4, 3, 3), 20),
    BB("Battleship", R.drawable.ic_bb, Res(3, 4, 3), 20),
    CONVOY("Convoy", R.drawable.ic_convoy, Res(), 6);

    companion object {
        /** A convoy can be lost but not bought. */
        val buyable = values().filter { it != CONVOY }
    }
}

enum class Trade(val label: String, val give: Res, val get: Res) {
    NONE("No trade", Res(), Res()),
    OIL_IRON("2 [oil] [to] 3 [iron]", Res(oil = 2), Res(iron = 3)),
    OIL_OSR("2 [oil] [to] 5 [osr]", Res(oil = 2), Res(osr = 5)),
    IRON_OIL("3 [iron] [to] 2 [oil]", Res(iron = 3), Res(oil = 2)),
    IRON_OSR("3 [iron] [to] 5 [osr]", Res(iron = 3), Res(osr = 5)),
    OSR_OIL("5 [osr] [to] 2 [oil]", Res(osr = 5), Res(oil = 2)),
    OSR_IRON("5 [osr] [to] 3 [iron]", Res(osr = 5), Res(iron = 3))
}

/** Regions carry a letter and a number. Sea regions are written with a hyphen (P-13), land regions without (J5).
 * [numbers] are the regions printed on the world map, without gaps. */
enum class Area(val prefix: Char, val label: String, val icon: Int, val numbers: IntRange, val sea: Boolean = false) {
    COMMONWEALTH('B', "British Commonwealth", R.drawable.ic_commonwealth, 1..30),
    SOVIET('R', "Soviet Union", R.drawable.ic_soviet, 1..18),
    USA('U', "United States", R.drawable.ic_usa, 1..10),
    CHINA('C', "China", R.drawable.ic_china, 1..5),
    GERMANY('G', "Germany", R.drawable.ic_germany, 1..16),
    ITALY('T', "Italy", R.drawable.ic_italy, 1..5),
    JAPAN('J', "Japan", R.drawable.ic_japan, 1..28),
    NEUTRAL('N', "Neutral", R.drawable.ic_neutral, 1..19),
    ATLANTIC('A', "Atlantic", R.drawable.ic_sea, 1..19, true),
    PACIFIC('P', "Pacific", R.drawable.ic_sea, 0..20, true),
    MEDITERRANEAN('M', "Mediterranean", R.drawable.ic_sea, 1..6, true),
    INDIAN('I', "Indian Ocean", R.drawable.ic_sea, 1..10, true);

    val start get() = if (sea) "$prefix-" else "$prefix"

    companion object {
        fun of(region: String) = values().find { it.prefix == region.firstOrNull() }
    }
}

enum class CommandType(val label: String, val icon: Int) {
    SEA("Naval", R.drawable.ic_cmd_sea), AIR("Air", R.drawable.ic_cmd_air), LAND("Land", R.drawable.ic_cmd_land);

    companion object {
        val numbers = (1..150) - 10

        fun of(command: String) = when (command.toIntOrNull()) {
            in 1..9 -> SEA
            in 11..19 -> AIR // there is no command 10
            in 20..150 -> LAND
            else -> null
        }
    }
}

enum class OrderStatus { OPEN, DONE, CANCELLED }

data class Order(val command: String = "", val region: String = "", val status: OrderStatus = OrderStatus.OPEN) {
    val empty get() = command.isEmpty() && region.isEmpty()
}

object Rules {
    const val SLOTS = 9
    const val GOODS_PRICE = 5

    fun maxOrders(nation: Nation, scenario: Scenario, disrupted: Boolean): Int {
        val small = nation == Nation.CHINA || nation == Nation.ITALY || scenario == Scenario.AFRICA ||
            (scenario == Scenario.EUROPE || scenario == Scenario.PACIFIC) && (nation == Nation.USA || nation == Nation.COMMONWEALTH)
        return (if (small) 6 else SLOTS) - (if (disrupted) 3 else 0)
    }

    /** True if [digits] is a number in [numbers] or the start of one, so a wrong number cannot be typed at all. */
    fun startsNumber(digits: String, numbers: Iterable<Int>) = numbers.any { it.toString().startsWith(digits) }

    fun mayEnter(nation: Nation, command: String, area: Area) = when (CommandType.of(command)) {
        CommandType.SEA -> area.sea
        CommandType.LAND -> !area.sea || nation != Nation.CHINA
        else -> true
    }

    /** Commands with more than one order, with the numbers (from 0) of these orders. */
    fun duplicates(orders: List<Order>): Map<String, List<Int>> =
        orders.indices.filter { orders[it].command.isNotEmpty() }.groupBy { orders[it].command }.filterValues { it.size > 1 }

    /** What is wrong with an order, or null. The key pad prevents most of it, but a command can change after its region. */
    fun orderHints(nation: Nation, orders: List<Order>): List<String?> = orders.mapIndexed { i, o ->
        val type = CommandType.of(o.command)
        val area = Area.of(o.region)
        val number = o.region.trimStart { !it.isDigit() }.toIntOrNull()
        when {
            o.empty -> null
            o.command.isEmpty() -> "Command missing"
            type == null -> "Unknown command"
            i in duplicates(orders)[o.command].orEmpty() -> "Command used twice"
            area == null || number == null -> "Region missing"
            number !in area.numbers -> "No such region"
            !mayEnter(nation, o.command, area) -> if (area.sea) "China has no sea transport" else "Ships stay at sea"
            else -> null
        }
    }

    /** Highest bid first. Equal bids are drawn by lot. */
    fun turnOrder(bids: Map<Nation, Int>, random: kotlin.random.Random = kotlin.random.Random): List<Nation> =
        bids.keys.shuffled(random).sortedByDescending { bids.getValue(it) }

    fun mayTrade(nation: Nation, scenario: Scenario) = scenario == Scenario.GLOBAL && nation != Nation.CHINA

    fun canBuild(nation: Nation?, unit: UnitType) = nation != Nation.CHINA || unit.cost.oil == 0

    fun casualtyStress(points: Int) = listOf(20, 36, 52, 70, 90, 110).count { points >= it }

    data class Morale(val points: Int, val gained: Int, val cancelled: Int, val zone: Zone, val stress: Int, val medals: Int, val movedBack: Boolean)

    fun morale(s: NationState, threshold: Int): Morale {
        val points = s.losses.entries.sumOf { it.key.points * it.value }
        val gained = casualtyStress(points) + s.otherStress
        var stress = s.stress + gained
        var medals = s.medals + s.medalsWon
        val cancelled = min(s.medalsUsed, min(medals, stress))
        stress -= cancelled
        medals -= cancelled
        var zone = s.zone.ordinal
        while (stress >= threshold && zone < Zone.GRAY.ordinal) {
            stress -= threshold
            zone++
        }
        if (s.homeless && zone < Zone.GRAY.ordinal) zone++
        val back = s.stepBack && medals >= threshold && zone > 0
        if (back) {
            medals -= threshold
            zone--
        }
        return Morale(points, gained, cancelled, Zone.values()[zone], stress, medals, back)
    }

    data class Production(val available: Res, val traded: Res, val cost: Res, val left: Res, val goods: Int, val problem: String?)

    fun production(s: NationState): Production {
        val available = s.calculated + s.adjust
        val paid = available - s.trade.give
        val traded = paid + s.trade.get
        val cost = s.purchases.entries.fold(s.goodsPaid) { sum, (unit, n) -> sum + unit.cost * n }
        val left = traded - cost
        val problem = when {
            !available.valid -> "Resources below zero"
            !paid.valid -> "Not enough for the trade"
            !left.valid -> "Not enough resources"
            s.goodsPaid.total % GOODS_PRICE != 0 -> "Civilian goods cost $GOODS_PRICE resources each"
            else -> null
        }
        return Production(available, traded, cost, left, s.goodsPaid.total / GOODS_PRICE, problem)
    }
}
