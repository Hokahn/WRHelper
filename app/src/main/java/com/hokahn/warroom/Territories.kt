package com.hokahn.warroom

/**
 * The territories with what their cards show: strategic value and income. Facts only, no card art or rules text.
 * Neutral territories are left out, they give no income. TerritoryTest checks the sums against the amounts
 * printed on the resource charts, see docs/DECISIONS.md before changing a number.
 */
class Territory(val code: String, val name: String, val value: Int, val income: Res) {
    /** The nation that holds it when a game starts. */
    val home get() = Territories.homes.getValue(code.first())
    val capital get() = code in Territories.capitals
}

object Territories {
    internal val homes = Area.values().filter { !it.sea && it != Area.NEUTRAL }.associate { it.prefix to Nation.valueOf(it.name) }
    internal val capitals = setOf("B1", "R1", "U1", "G1", "T1", "J1", "J4")

    val all = listOf(
        Territory("B1", "Great Britain", 8, Res(0, 1, 2)),
        Territory("B2", "Azores", 0, Res(0, 0, 0)),
        Territory("B3", "Gibraltar", 1, Res(0, 0, 0)),
        Territory("B4", "Malta", 1, Res(0, 0, 0)),
        Territory("B5", "Egypt", 3, Res(1, 0, 0)),
        Territory("B6", "Sudan", 1, Res(0, 0, 0)),
        Territory("B7", "Horn of Africa", 1, Res(0, 0, 0)),
        Territory("B8", "British East Africa", 1, Res(0, 0, 1)),
        Territory("B9", "Rhodesia", 1, Res(0, 0, 1)),
        Territory("B10", "South Africa", 3, Res(0, 1, 1)),
        Territory("B11", "Belgian Congo", 1, Res(0, 0, 1)),
        Territory("B12", "French Equatorial Africa", 0, Res(0, 0, 0)),
        Territory("B13", "Nigeria Cameroon", 1, Res(0, 1, 0)),
        Territory("B14", "Gold Coast", 1, Res(0, 0, 1)),
        Territory("B15", "Sierra Leone", 1, Res(0, 0, 0)),
        Territory("B16", "Middle East", 3, Res(2, 0, 0)),
        Territory("B17", "Iran", 2, Res(1, 0, 0)),
        Territory("B18", "India", 5, Res(0, 0, 2)),
        Territory("B19", "Ceylon", 0, Res(0, 0, 0)),
        Territory("B20", "Maldives", 0, Res(0, 0, 0)),
        Territory("B21", "Western Australia", 1, Res(0, 0, 1)),
        Territory("B22", "Northern Territory", 1, Res(0, 0, 1)),
        Territory("B23", "South Australia", 2, Res(0, 1, 0)),
        Territory("B24", "Eastern Australia", 3, Res(0, 1, 1)),
        Territory("B25", "Papua", 1, Res(0, 0, 0)),
        Territory("B26", "New Hebrides", 0, Res(0, 0, 0)),
        Territory("B27", "New Zealand", 2, Res(0, 0, 0)),
        Territory("B28", "Western Canada", 3, Res(1, 2, 1)),
        Territory("B29", "Eastern Canada", 4, Res(0, 1, 1)),
        Territory("B30", "The Guyanas", 0, Res(0, 0, 0)),
        Territory("R1", "Moscow", 5, Res(0, 1, 1)),
        Territory("R2", "Arkhangelsk", 3, Res(0, 0, 1)),
        Territory("R3", "Karelia", 2, Res(0, 1, 0)),
        Territory("R4", "Leningrad", 3, Res(0, 0, 1)),
        Territory("R5", "Bryansk", 2, Res(0, 1, 1)),
        Territory("R6", "Caucasus", 3, Res(2, 0, 0)),
        Territory("R7", "Volga", 2, Res(0, 1, 1)),
        Territory("R8", "Kazakh", 1, Res(0, 0, 2)),
        Territory("R9", "Turkmen Uzbek", 1, Res(0, 0, 0)),
        Territory("R10", "East Kazakh", 1, Res(0, 0, 0)),
        Territory("R11", "Sverdlovsk", 3, Res(0, 0, 2)),
        Territory("R12", "Urals", 2, Res(2, 0, 0)),
        Territory("R13", "Krasnoyarsk", 1, Res(1, 0, 0)),
        Territory("R14", "Amur Irkutsk", 2, Res(0, 1, 1)),
        Territory("R15", "Yakut", 2, Res(1, 0, 0)),
        Territory("R16", "Khabarovsky", 2, Res(0, 1, 0)),
        Territory("R17", "Kamchatsky", 1, Res(0, 0, 1)),
        Territory("R18", "Soviet Sakhalin Island", 0, Res(0, 0, 0)),
        Territory("U1", "Eastern United States", 10, Res(2, 4, 5)),
        Territory("U2", "Central United States", 9, Res(3, 4, 6)),
        Territory("U3", "Western United States", 8, Res(2, 3, 6)),
        Territory("U4", "Alaska", 3, Res(1, 2, 1)),
        Territory("U5", "Aleutian Islands", 1, Res(0, 0, 0)),
        Territory("U6", "Hawaiian Islands", 2, Res(0, 0, 0)),
        Territory("U7", "Midway Islands", 0, Res(0, 0, 0)),
        Territory("U8", "Johnston Atoll", 0, Res(0, 0, 0)),
        Territory("U9", "Samoan Islands", 0, Res(0, 0, 0)),
        Territory("U10", "New Caledonia", 0, Res(0, 0, 0)),
        Territory("C1", "Honan", 1, Res(0, 0, 1)),
        Territory("C2", "Kwangsi", 1, Res(0, 0, 1)),
        Territory("C3", "Szechwan Yunnan", 1, Res(0, 0, 2)),
        Territory("C4", "Tsinghai Ningsia", 2, Res(0, 1, 2)),
        Territory("C5", "Sinkiang", 1, Res(0, 1, 0)),
        Territory("G1", "Greater Germany", 8, Res(1, 2, 3)),
        Territory("G2", "Denmark", 1, Res(0, 0, 1)),
        Territory("G3", "France", 6, Res(0, 2, 3)),
        Territory("G4", "Poland Slovakia Hungary", 4, Res(0, 2, 3)),
        Territory("G5", "Bulgaria Rumania", 4, Res(2, 0, 2)),
        Territory("G6", "Ukraine", 4, Res(1, 0, 3)),
        Territory("G7", "Belarus", 2, Res(0, 2, 1)),
        Territory("G8", "Baltic States", 1, Res(0, 0, 1)),
        Territory("G9", "Finland", 2, Res(0, 2, 0)),
        Territory("G10", "Norway", 2, Res(0, 1, 0)),
        Territory("G11", "French Morocco", 2, Res(1, 0, 1)),
        Territory("G12", "Algeria", 2, Res(1, 0, 0)),
        Territory("G13", "Tunisia", 1, Res(0, 1, 0)),
        Territory("G14", "Crete", 1, Res(0, 0, 0)),
        Territory("G15", "French West Africa", 1, Res(0, 0, 1)),
        Territory("G16", "Madagascar", 0, Res(0, 0, 0)),
        Territory("T1", "Italy", 6, Res(0, 1, 3)),
        Territory("T2", "Balkans", 4, Res(1, 2, 3)),
        Territory("T3", "Sardinia", 1, Res(0, 0, 0)),
        Territory("T4", "Sicily", 1, Res(0, 0, 0)),
        Territory("T5", "Libya", 3, Res(2, 1, 0)),
        Territory("J1", "Imperial Japan", 8, Res(0, 2, 2)),
        Territory("J2", "Korea", 2, Res(0, 1, 1)),
        Territory("J3", "Manchuria", 3, Res(0, 3, 1)),
        Territory("J4", "Peiping", 2, Res(0, 1, 2)),
        Territory("J5", "Chekiang Kwangtung", 2, Res(0, 2, 1)),
        Territory("J6", "Indochina", 1, Res(0, 0, 1)),
        Territory("J7", "Thailand", 1, Res(0, 0, 2)),
        Territory("J8", "Burma", 1, Res(0, 0, 1)),
        Territory("J9", "Malaya", 2, Res(0, 0, 2)),
        Territory("J10", "Sumatra", 2, Res(3, 0, 0)),
        Territory("J11", "Java", 2, Res(2, 0, 0)),
        Territory("J12", "Borneo", 2, Res(2, 0, 1)),
        Territory("J13", "Celebes", 0, Res(0, 0, 0)),
        Territory("J14", "Philippines", 2, Res(0, 1, 2)),
        Territory("J15", "Hainan", 0, Res(0, 0, 0)),
        Territory("J16", "Formosa", 1, Res(0, 0, 0)),
        Territory("J17", "Okinawa", 1, Res(0, 0, 0)),
        Territory("J18", "Palau", 0, Res(0, 0, 0)),
        Territory("J19", "Japanese Sakhalin Island", 0, Res(0, 0, 0)),
        Territory("J20", "Iwo Jima", 1, Res(0, 0, 0)),
        Territory("J21", "Mariana Islands", 0, Res(0, 0, 0)),
        Territory("J22", "Caroline Islands", 2, Res(0, 0, 0)),
        Territory("J23", "New Britain", 1, Res(0, 0, 0)),
        Territory("J24", "New Guinea", 1, Res(0, 0, 0)),
        Territory("J25", "Solomon Islands", 1, Res(0, 0, 0)),
        Territory("J26", "Wake Island", 0, Res(0, 0, 0)),
        Territory("J27", "Marshall Islands", 0, Res(0, 0, 0)),
        Territory("J28", "Gilbert Islands", 0, Res(0, 0, 0)),
    )

    // Which cards a scenario uses (rulebook pages 26 to 30).
    private val europeWithout = setOf("B18", "B19", "B21", "B22", "B23", "B24", "B25", "B26", "B27")
    private val pacificCommonwealth = setOf("B17", "B18", "B19", "B20", "B21", "B22", "B23", "B24", "B25", "B26", "B27", "B28")
    private val africaWithout = europeWithout - "B18"
    private val africaGermany = setOf("G3", "G5", "G11", "G12", "G13", "G14", "G15", "G16")
    private val easternGermany = setOf("G1", "G4", "G5", "G6", "G7", "G8", "G9")

    fun inPlay(scenario: Scenario, code: String): Boolean {
        val nation = code.first()
        return when (scenario) {
            Scenario.GLOBAL -> true
            Scenario.EUROPE -> when (nation) {
                'G', 'T' -> true
                'R' -> code != "R18"
                'U' -> code == "U1" || code == "U2"
                'B' -> code !in europeWithout
                else -> false
            }
            Scenario.PACIFIC -> when (nation) {
                'J', 'C' -> true
                'U' -> code != "U1"
                'B' -> code in pacificCommonwealth
                else -> false
            }
            Scenario.AFRICA -> when (nation) {
                'T' -> true
                'U' -> code == "U1" || code == "U2"
                'G' -> code in africaGermany
                'B' -> code !in africaWithout
                else -> false
            }
            Scenario.EASTERN -> when (nation) {
                'R' -> code != "R18"
                'G' -> code in easternGermany
                else -> false
            }
        }
    }

    fun of(scenario: Scenario) = all.filter { inPlay(scenario, it.code) }
}
