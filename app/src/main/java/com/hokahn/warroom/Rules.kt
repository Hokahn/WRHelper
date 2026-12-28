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
    fun atLeastZero() = Res(maxOf(oil, 0), maxOf(iron, 0), maxOf(osr, 0))
}

enum class Nation(val label: Int, val icon: Int, val flag: Int, val allied: Boolean) {
    COMMONWEALTH(R.string.nation_commonwealth, R.drawable.ic_commonwealth, R.drawable.flag_commonwealth, true),
    SOVIET(R.string.nation_soviet, R.drawable.ic_soviet, R.drawable.flag_soviet, true),
    USA(R.string.nation_usa, R.drawable.ic_usa, R.drawable.flag_usa, true),
    CHINA(R.string.nation_china, R.drawable.ic_china, R.drawable.flag_china, true),
    GERMANY(R.string.nation_germany, R.drawable.ic_germany, R.drawable.flag_germany, false),
    ITALY(R.string.nation_italy, R.drawable.ic_italy, R.drawable.flag_italy, false),
    JAPAN(R.string.nation_japan, R.drawable.ic_japan, R.drawable.flag_japan, false)
}

/** The nations of a scenario with their stress thresholds. */
enum class Scenario(val label: Int, val thresholds: Map<Nation, Int>) {
    GLOBAL(R.string.scenario_global, mapOf(Nation.COMMONWEALTH to 6, Nation.SOVIET to 6, Nation.USA to 5, Nation.CHINA to 4, Nation.GERMANY to 6, Nation.ITALY to 4, Nation.JAPAN to 7)),
    EUROPE(R.string.scenario_europe, mapOf(Nation.COMMONWEALTH to 4, Nation.SOVIET to 5, Nation.USA to 4, Nation.GERMANY to 6, Nation.ITALY to 4)),
    PACIFIC(R.string.scenario_pacific, mapOf(Nation.COMMONWEALTH to 4, Nation.USA to 4, Nation.CHINA to 4, Nation.JAPAN to 6)),
    AFRICA(R.string.scenario_africa, mapOf(Nation.COMMONWEALTH to 4, Nation.USA to 4, Nation.GERMANY to 6, Nation.ITALY to 4)),
    EASTERN(R.string.scenario_eastern, mapOf(Nation.SOVIET to 6, Nation.GERMANY to 6))
}

enum class Zone(val label: Int, val color: Int, val effect: Int) {
    WHITE(R.string.zone_white, 0xFFFFFFFF.toInt(), R.string.zone_white_effect),
    BLUE(R.string.zone_blue, 0xFF9DBDF0.toInt(), R.string.zone_blue_effect),
    YELLOW(R.string.zone_yellow, 0xFFF3D24B.toInt(), R.string.zone_yellow_effect),
    ORANGE(R.string.zone_orange, 0xFFF0A24A.toInt(), R.string.zone_orange_effect),
    RED(R.string.zone_red, 0xFFE88080.toInt(), R.string.zone_red_effect),
    GRAY(R.string.zone_gray, 0xFFB4B4B4.toInt(), R.string.zone_gray_effect)
}

/** [points] are the casualty points of one lost unit. */
enum class UnitType(val label: Int, val icon: Int, val cost: Res, val points: Int) {
    INF(R.string.unit_inf, R.drawable.ic_inf, Res(0, 0, 2), 2),
    ART(R.string.unit_art, R.drawable.ic_art, Res(0, 2, 1), 2),
    ARM(R.string.unit_arm, R.drawable.ic_arm, Res(1, 2, 1), 4),
    FTR(R.string.unit_ftr, R.drawable.ic_ftr, Res(2, 1, 1), 4),
    BMR(R.string.unit_bmr, R.drawable.ic_bmr, Res(2, 2, 1), 6),
    SS(R.string.unit_ss, R.drawable.ic_ss, Res(1, 2, 1), 6),
    CR(R.string.unit_cr, R.drawable.ic_cr, Res(2, 3, 2), 10),
    CV(R.string.unit_cv, R.drawable.ic_cv, Res(4, 3, 3), 20),
    BB(R.string.unit_bb, R.drawable.ic_bb, Res(3, 4, 3), 20),
    CONVOY(R.string.unit_convoy, R.drawable.ic_convoy, Res(), 6);

    companion object {
        /** A convoy can be lost but not bought. */
        val buyable = values().filter { it != CONVOY }
    }
}

enum class Trade(val give: Res, val get: Res) {
    NONE(Res(), Res()),
    OIL_IRON(Res(oil = 2), Res(iron = 3)),
    OIL_OSR(Res(oil = 2), Res(osr = 5)),
    IRON_OIL(Res(iron = 3), Res(oil = 2)),
    IRON_OSR(Res(iron = 3), Res(osr = 5)),
    OSR_OIL(Res(osr = 5), Res(oil = 2)),
    OSR_IRON(Res(osr = 5), Res(iron = 3))
}

/** Regions carry a letter and a number. Sea regions are written with a hyphen (P-13), land regions without (J5).
 * [numbers] are the regions printed on the world map, without gaps. */
enum class Area(val prefix: Char, val label: Int, val icon: Int, val numbers: IntRange, val sea: Boolean = false) {
    COMMONWEALTH('B', R.string.nation_commonwealth, R.drawable.ic_commonwealth, 1..30),
    SOVIET('R', R.string.nation_soviet, R.drawable.ic_soviet, 1..18),
    USA('U', R.string.nation_usa, R.drawable.ic_usa, 1..10),
    CHINA('C', R.string.nation_china, R.drawable.ic_china, 1..5),
    GERMANY('G', R.string.nation_germany, R.drawable.ic_germany, 1..16),
    ITALY('T', R.string.nation_italy, R.drawable.ic_italy, 1..5),
    JAPAN('J', R.string.nation_japan, R.drawable.ic_japan, 1..28),
    NEUTRAL('N', R.string.area_neutral, R.drawable.ic_neutral, 1..19),
    ATLANTIC('A', R.string.area_atlantic, R.drawable.ic_sea, 1..19, true),
    PACIFIC('P', R.string.area_pacific, R.drawable.ic_sea, 0..20, true),
    MEDITERRANEAN('M', R.string.area_mediterranean, R.drawable.ic_sea, 1..6, true),
    INDIAN('I', R.string.area_indian, R.drawable.ic_sea, 1..10, true);

    val start get() = if (sea) "$prefix-" else "$prefix"

    companion object {
        fun of(region: String) = values().find { it.prefix == region.firstOrNull() }
    }
}

enum class CommandType(val label: Int, val icon: Int) {
    SEA(R.string.cmd_sea, R.drawable.ic_cmd_sea), AIR(R.string.cmd_air, R.drawable.ic_cmd_air), LAND(R.string.cmd_land, R.drawable.ic_cmd_land);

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
    fun orderHints(nation: Nation, orders: List<Order>): List<Int?> = orders.mapIndexed { i, o ->
        val type = CommandType.of(o.command)
        val area = Area.of(o.region)
        val number = o.region.trimStart { !it.isDigit() }.toIntOrNull()
        when {
            o.empty -> null
            o.command.isEmpty() -> R.string.hint_command_missing
            type == null -> R.string.hint_unknown_command
            i in duplicates(orders)[o.command].orEmpty() -> R.string.hint_command_twice
            area == null || number == null -> R.string.hint_region_missing
            number !in area.numbers -> R.string.hint_no_region
            !mayEnter(nation, o.command, area) -> if (area.sea) R.string.hint_china_sea else R.string.hint_ships_sea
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

    data class Production(val available: Res, val traded: Res, val cost: Res, val left: Res, val goods: Int, val problem: Int?)

    fun production(s: NationState): Production {
        val available = s.calculated + s.adjust
        val paid = available - s.trade.give
        val traded = paid + s.trade.get
        val cost = s.purchases.entries.fold(s.goodsPaid) { sum, (unit, n) -> sum + unit.cost * n }
        val left = traded - cost
        val problem = when {
            !available.valid -> R.string.problem_negative
            !paid.valid -> R.string.problem_trade
            !left.valid -> R.string.problem_short
            s.goodsPaid.total % GOODS_PRICE != 0 -> R.string.problem_goods
            else -> null
        }
        return Production(available, traded, cost, left, s.goodsPaid.total / GOODS_PRICE, problem)
    }
}
