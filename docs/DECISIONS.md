# Decision log (from version 1.1)

For the next AI or developer. It says why the code is the way it is. Read the entry for your area before you change it, and add an entry in the same form when you decide something the code cannot show. Never delete an entry: mark it "replaced by D-xx".

Form: **Why** (reason), **Not chosen** (rejected options), **Where** (files), **Check** (how you notice that it broke).

## Ground rules

- **D-01 No rules text or artwork of the game in this repository.** Why: the owner's rule, the game belongs to Nightingale Games. Facts (costs, thresholds, combat values, region numbers) are encoded as data. All icons are own drawings that reuse only the shape and colour system (square = land, circle = air, hexagon = sea; yellow, blue, green, red = unit type). The vector files are in `app/src/main/res/drawable`.
- **D-02 All calculations are plain Kotlin** (`Rules.kt`, `Battle.kt`, `Dice.kt`), without Android. Why: unit tests check every number. Check: `gradlew testDebugUnitTest`.
- **D-03 A game stores only inputs and results of finished rounds.** Resources left, zone, stress and medals are derived, and move on only in `GameState.nextRound()`. Why: going back or reloading must never count twice. Where: `GameData.kt`.
- **D-04 One JSON file per game** (`files/game_<random id>.json`, written atomically, missing fields get defaults). Why: names with "/" and two games with the same name crashed or overwrote in 1.0. **No import of 1.0 saves:** the 1.0 signing key is lost, so 1.0 must be uninstalled and its data goes with it.

## Screens

- **D-05 One layout (`activity_screen.xml`) and building blocks in `ScreenActivity`** instead of ten layouts. Values refresh in place, nothing is rebuilt while typing.
- **D-06 Planning has its own key pad.** Why: the system keyboard covered the last orders and the finish button. Delete and Next share the digit rows so the pad fits the screen.
- **D-07 Wrong regions cannot be typed.** Keys that no real command or region begins with are switched off. Only Pacific region 0 exists. Where: `Rules.startsNumber`, `Area.numbers`, `PlanningActivity.typed`. A command can still change after its region, so `orderHints` also checks.
- **D-08 Hints warn, they do not block.** Why: the table decides. A command with two orders is shown at once above the key pad with both targets (only the first counts in the game).
- **D-09 A cover screen ("Pass the phone to ...") only if both alliances are on the phone.** Why: orders of 1.0 leaked to the other side.
- **D-10 The timer pauses while the game is not on the screen** (as in 1.0). Time-out never accepts an invalid purchase.
- **D-11 Always the light theme.** Why: the dark variant of 1.0 was unreadable and nobody asked for it.

## Combat and dice

- **D-12 Twelve-sided dice:** 4 yellow, 3 blue, 2 green, 1 red, 1 black, 1 white (component list of the official rulebook). Six sides could not give these chances.
- **D-13 Combat values** come from the pictures of the two battle boards in the official rulebook. `Stance` holds them.
- **D-14 Chances are simulated** (5000 battles), not calculated. Why: hit assignment is a decision, a closed formula does not cover it. The strategy of the simulation: most stress points per missing hit; the escort cruiser only saves a ship from its last hit. It is a simple strategy, not the best possible one. Check: `BattleTest.oddsMatchHandCalculation`.
- **D-15 Not covered:** strategic bombing raids, convoy raids, garrisons, troop transports, carrier fighters lost with their carrier, the Quick Battle variant. These need map knowledge or are optional.
- **D-16 Own small dice physics in Kotlin, drawn on a Canvas.** Why: the owner asked for the mechanics of their Godot dice game. That game uses a 3D engine and six-sided loaded dice, so only the principle is taken over: real motion, the result is read from the die lying still, nothing is decided beforehand. **Not chosen:** embedding Godot (size, second build system), a random number with an animation on top. Every throw starts from a random 3D orientation, so all sides are equally likely. Check: `BattleTest.diceTableIsFairAndComesToRest` (chi square over 4000 dice).
- **D-17 A running battle lives only in memory.** Turning the phone keeps it, Back or closing the app ends it. `shortcut:` save it with the game if players miss that.

## Verified facts

- Region numbers, without gaps: B1-30, R1-18, U1-10, C1-5, G1-16, T1-5, J1-28, N1-19, A-1..19, P-0..20, M-1..6, I-1..10. Sources: territory list, an independent code list and a photo of the world map agree.
- Commands in the setup list go up to 115 (1-9 sea, 11-19 air, from 20 land, there is no 10). The app allows up to 150.
- Morale: medals cancel first; at stress of at least the threshold the zone moves on by one and the threshold is subtracted (several times possible); the Gray zone does not move; no units or no territory adds one zone; paying the threshold in medals or goods moves one zone back.
- Trade exists only in Global War and not for China.

## Test recipe

`gradlew testDebugUnitTest assembleRelease lintDebug`, then on a device: new game, two full rounds, planning with a doubled command, turn the phone, leave and reopen the app during planning, battle with chances and with dice, free dice, and `adb logcat -d -b crash` must stay empty.
