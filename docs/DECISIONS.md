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
- **D-09 A cover screen ("Pass the phone to ...") only if both alliances are on the phone.** Why: orders of 1.0 leaked to the other side. It can be switched off per game (D-33).
- **D-10 The timer pauses while the game is not on the screen** (as in 1.0). Time-out never accepts an invalid purchase.
- **D-11 Always the light theme.** Why: the dark variant of 1.0 was unreadable and nobody asked for it.

## Combat and dice

- **D-12 Twelve-sided dice:** 4 yellow, 3 blue, 2 green, 1 red, 1 black, 1 white (component list of the official rulebook). Six sides could not give these chances.
- **D-13 Combat values** come from the pictures of the two battle boards in the official rulebook. `Stance` holds them.
- **D-14 Chances are simulated** (5000 battles), not calculated. Why: hit assignment is a decision, a closed formula does not cover it. The strategy of the simulation: most stress points per missing hit; the escort cruiser only saves a ship from its last hit. It is a simple strategy, not the best possible one. Check: `BattleTest.oddsMatchHandCalculation`.
- **D-15 Not covered:** strategic bombing raids, convoy raids, garrisons, troop transports, carrier fighters lost with their carrier, the Quick Battle variant. These need map knowledge or are optional. **Replaced by D-20** for raids, the rest is still not covered.
- **D-16 Own small dice physics in Kotlin, drawn on a Canvas.** Why: the owner asked for the mechanics of their Godot dice game. That game uses a 3D engine and six-sided loaded dice, so only the principle is taken over: real motion, the result is read from the die lying still, nothing is decided beforehand. **Not chosen:** embedding Godot (size, second build system), a random number with an animation on top. Every throw starts from a random 3D orientation, so all sides are equally likely. Check: `BattleTest.diceTableIsFairAndComesToRest` (chi square over 4000 dice).
- **D-17 A running battle lives only in memory.** Turning the phone keeps it, Back or closing the app ends it. `shortcut:` save it with the game if players miss that. **Replaced by D-23.**

## Territories, raids and sharing (1.2)

- **D-18 The territory list is data in `Territories.kt`** (112 territories, neutrals left out because they give no income). Source: the export of a community "Nation Breakdown" sheet, found in the `references` folder of the public fan project `lionel-panhaleux/warroom-app`, which has no licence. Only the facts were taken (code, name, strategic value, income). No file, picture or code of that project is in this repository. Why: without a list the player adds up the income by hand after every capture. Not chosen: typing 112 cards in by the player. **Not checked against the physical cards.** Where: `Territories.kt`, `TerritoryActivity.kt`. Check: `TerritoryTest` compares the sums with the amounts on the resource charts and with the scenario start totals.
- **D-19 Income follows from who holds what.** `GameState.income()` adds the territories (embattled ones with the typed numbers) and a typed correction `incomeFix`. The numbers of the striped side of a card are not in the list, the player types them. A capture in battle gives the former controller stress equal to the strategic value and the new owner 1 medal, 3 for a capital. The table may award medals to another participating nation, then change them by hand on the morale screen. "Only correct the owner" changes neither. China gets no oil. Games saved with 1.1 keep their typed income (`fromMap` is missing there and reads as false). The box "Income from the territory list" switches, the numbers on screen stay. Check: `TerritoryTest`.
- **D-20 Raids** follow pages 17 and 18 of the rulebook. The app chooses for the attacker. Bombing: a coloured die destroys a unit under construction of that colour, otherwise takes one resource. Black dice are used after the other dice of the same bomber: the most expensive unit first (red, green, blue, yellow), then a resource (oil, iron, OSR), then a bomb token. A raid takes no more than the territory produces now. Convoy: 1 die per unit, at most 30. One hit of a colour sinks all ships of that colour, a black die takes the colour worth most (2 oil = 3 iron = 5 OSR). Only coastal convoys have the loss limit. Where: `Raid.kt`, `RaidPanel.kt`. Check: `RaidTest`.
- **D-21 "Best stances" is a local search.** It tries every split of one unit type over its two stances, one type after the other, until nothing gets better (at most 3 passes). Score: stress points the other side loses minus the own ones, 600 simulated battles, the same random seed for every plan. It answers the stances entered for the other side, it does not prove a best one. Strategic bombers stay as entered on purpose: their worth is the raid after the battle, which the score does not count, and the card says so. Where: `Battle.bestStances`.
- **D-22 A battle is shared as one line of text** (`WR1;land;0;00;STANCE:n,...;STANCE:n,...`) through the Android share sheet and read from the clipboard. Why: no internet permission, no accounts. A broken code is refused as a whole, no units are dropped in silence. The stance names are part of the format: renaming a `Stance` breaks old codes. Where: `BattleSetup.code()` and `parse()`. Check: `BattleTest`.
- **D-23 Three dice trays** (free dice, battle, raid). A running battle stays when the player leaves the screen or throws other dice, "Continue battle" opens it, a new battle asks first. It is still only in memory: closing the app ends it. `shortcut:` save it with the game if players miss that. Where: the companion object of `DiceActivity`.

## Languages and checks (1.2)

- **D-24 English and German.** Every text is in `res/values` and `res/values-de`. German is written the Swiss way ("ss", never the sharp s). The app follows the language of the phone, the button "Language" switches (AppCompat per-app language, `res/xml/locales_config.xml`). Territory names and region codes stay as in the list. Marks such as `[oil]` must be in both files. German texts are longer: check new ones on a 360 dp wide screen. Tested on Android 16 only, Android 7 to 12 use the AppCompat backport and are **not tested**. **Replaced by D-27** for the list of languages, the rest still holds.
- **D-25 Lint** (`lintDebug`) has no errors. The `PluralsCandidate` warnings left are on purpose: the number there is never 1 (unit points and stress thresholds are 2 or more, a nation has 3 orders or more, a civilian good costs 5) or the word does not change (lost, damaged, left, stress). Check again when you change one of these numbers. `Typos` is off for the German file because of the Swiss "ss".
- **D-26 Open for the owner: the app icon** dates from version 1.0. Whether to replace it with an own drawing in the shapes and colours of D-01 is the owner's decision, so it was not changed. The owner then asked for an own logo modelled on the original. **Replaced by D-31.**

## Seven languages (1.3)

- **D-27 Spanish, French, Italian, Simplified Chinese and Japanese** next to English and German, at the owner's request. An AI wrote the texts, **no native speaker checked them**. Territory names and region codes stay English, as in the list. Not chosen: Traditional Chinese, a phone set to it shows English (checked with zh-TW on Android 16). Where: `res/values-*`, `res/xml/locales_config.xml`, the language picker in `MainActivity`.
- **D-28 Rules for every translation.** Same `[name]` icon marks and `%` placeholders as English. `who_assigns`, `who_rolls`, `left_count`, `damaged_count` and `lost_count` carry no colon, the dice screen writes them after "label: ". French has a non-breaking space before `: ? ! ; »` and `%`, Spanish before `%`. Long words: buttons that share a row have 8 dp side padding (`ScreenActivity.button`), without it "Pronóstico", "Incursione" and "Probabilità" broke in the middle, and the Spanish keypad says "Sig.". Check new texts on a 360 dp wide screen. Check: `TranslationTest` (keys, marks, placeholders, colons). Spanish and Italian put a nation name after a colon, never after a preposition, because it would need an article there. The die colour words are lowercase in the throw result, except in German (`bool/lowercase_die_words`). The strings keep the capital because `hit_question` starts with it.
- **D-29 The free dice table shows `ic_dice`**, a 12-sided die in outline. Why: the empty square before it looked like a checkbox.

## Navigation (1.4)

- **D-30 Back is "<" left of the title**, on every screen but the start screen, at the owner's request. It replaces the "Back" buttons at the bottom, and a footer with no button left is hidden. In a game it goes to the phase before (Morale, Production, Summary), else to the list of games (economy, planning, movement). Planning and movement never go back a phase on purpose: orders are not changed after they are shown. The back gesture of the phone is unchanged. An empty subtitle is hidden, else the title would stand higher than the "<". Where: `ScreenActivity.back()` and `hasBack`.

## App icon (1.4)

- **D-31 The launcher icon is an own drawing:** a ring of seven nation fields around a globe, with the badge colours and emblems of the app, on navy. Why: the logo of the game was the icon from 1.0 to 1.3, against D-01. The owner asked for an own logo modelled on the original. So it keeps the idea (a round emblem of the nations around the world) and takes no artwork and no lettering from it. The nations run clockwise from the top, Allies before Axis. Not chosen: the seven badges standing around the globe (the second draft, the owner can still ask for it). Where: `tools/logo.py` draws everything (the vector for Android 8 and newer, the webp files for Android 7, `app/src/main/ic_launcher-playstore.png` for a store page), so do not edit those files by hand. Keep the emblem within radius 33 of the 108 unit canvas, a launcher may cut off the rest. Check: run `python tools/logo.py`, `git diff` shows only what you meant to change.

## Jobs and secrecy (1.5)

- **D-32 A game takes over only the ticked jobs:** orders and movement, losses and morale, income and buying units. All are ticked by default. The owner asked for it, for players who want the app for one job only. Each `Phase` lists its `parts`, `GameState.after` and `before` replace fixed targets. Rules so that numbers cannot drift: without production no income is collected and the resources stay from round to round (an oil bid is not taken off). Without morale `GameState.morale` returns the typed zone, stress and medals, so captures change nothing. Without orders the oil bid is typed on the production screen. The zone button stays on the round start screen, because the red zone stops the income. The choice is fixed when the game starts, a change in the middle would leave skipped rounds wrong. Saved as `parts`, older saves use everything. Battle, dice and costs need no tick, they never ask for attention.
- **D-33 The cover screen can be switched off** (changes D-09). The app is also for one player who plays several nations. Default on, offered only when both sides are on the phone. Saved as `cover`.

## Support link (1.6)

- **D-34 One Ko-fi link at the end of the start screen**, at the owner's request, and it must not be pushy: a muted text line, no button, popup or reminder. It gives nothing in return (no perk, badge or unlock), because Google Play allows a tip without its billing only then. Where: `MainActivity`.

## Verified facts

- Region numbers, without gaps: B1-30, R1-18, U1-10, C1-5, G1-16, T1-5, J1-28, N1-19, A-1..19, P-0..20, M-1..6, I-1..10. Sources: territory list, an independent code list and a photo of the world map agree.
- Commands in the setup list go up to 115 (1-9 sea, 11-19 air, from 20 land, there is no 10). The app allows up to 150.
- Morale: medals cancel first; at stress of at least the threshold the zone moves on by one and the threshold is subtracted (several times possible); the Gray zone does not move; no units or no territory adds one zone; paying the threshold in medals or goods moves one zone back.
- Trade exists only in Global War and not for China.

## Test recipe

Device details are in `docs/HANDOFF.md`.

`gradlew testDebugUnitTest assembleRelease lintDebug`, then on a device: new game, two full rounds, a game with only one job ticked into round 2, planning with a doubled command, both finishing windows and the red screen (also with a time limit running out while a window is open), turn the phone, leave and reopen the app during planning, a search with two words and a capture in the territory list and undo it, repairs on the production screen, battle with chances and with dice, a raid, share and load a battle, free dice, every "<" leads where D-30 says, then all screens once in German, the changed screens in every other language (Spanish and Italian have the longest words), and `adb logcat -d -b crash` must show no line of the app. Do not test an update over an older APK while the app is not on Google Play. Shut the emulator down afterwards and look that no `qemu` process is left.

## Texts and name (1.7)

- **D-35 A text says only what the screen cannot show.** The owner: users are not slow, the screen has to explain itself. No line that says where to tap or what the app does, headings are one or two words. Costs, rule facts, the limits of a calculation and warnings before something is lost stay. A row that opens something shows an arrow, an empty time limit says "off". Where: `res/values*`, `TerritoryActivity`, `SetupActivity`.
- **D-36 The app is called WR Helper** (the owner, because War Room is a trademark). War Room appears only where a text describes the game. The applicationId `com.hokahn.wrhelper` can still change until the first upload to Google Play, after that never. The repository was renamed from `WarRoomHelper` to `WRHelper` after 1.7.1, and GitHub redirects old links. The Kotlin package and the signing alias keep the old name.

## Final planning, undo, costs, repairs (1.8)

- **D-37 Planning is final after two windows and a red screen.** The owner: nobody may change the attacks afterwards. The first window lists the warnings, asks whether the oil bid was placed (not with China alone) and ends with the bold line that the orders cannot be changed. The second window asks again. Then `PlanningDoneActivity` lies over the movement screen in red, to show around the table. It holds no state: the phase is saved before it opens, so OK, Back or a restart all show the movement screen. A time limit that runs out skips both windows and closes an open one. **Not chosen:** one window, a way back into planning. Where: `PlanningActivity`, `PlanningDoneActivity`, `res/layout/activity_planning_done.xml`. Check: after the red screen neither Back nor a restart leads to the orders.
- **D-38 Undo takes back territory changes of the running round, newest first.** Why: a wrong capture also moves stress and medals, by hand that takes several corrections. **Not chosen:** undo for everything. Orders must stay final (D-37), numbers are corrected where they stand. Where: `GameState.changes` (`GameData.kt`), `TerritoryActivity`. Check: `TerritoryTest.undoTakesBackACaptureAndKeepsLaterCorrections` and `undoIsSavedAndEndsWithTheRound`.
- **D-39 Repairs are an amount the player types on the production screen,** taken from the resources before the trade. Why: the app does not know which units are damaged. The rule: one resource of any type for each damaged unit. **Not chosen:** counting damaged units in the app, and Bomb Damage Repair for 9 iron (an optional advanced rule). Where: `NationState.repairs`, `ProductionPanel`, `ProductionSummaryActivity`. Check: `RulesTest.repairsComeOutOfTheResourcesBeforeTheTrade`.
- **D-40 "Costs" under the losses is what the lost units cost to build** (`lostCost` in `Battle.kt`), as an average under the chances and as a sum at the end of a dice battle. Damaged ships are not in it, their repair is D-39. Raid results already count in resources. Check: `BattleTest.lossesCostWhatTheUnitsCost`.
