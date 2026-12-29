# Handoff: where the project stands

For an AI or developer who takes over. Read this file, then `CLAUDE.md` (rules) and `docs/DECISIONS.md` (why the code is as it is). Change this file when the state changes.

## Now

- Latest release: 1.9.1 (`versionCode` 12), see the releases page. `main` is the released state. Nothing is half done.
- The app is called WR Helper (D-36), the repository is `Hokahn/WRHelper`. The applicationId is `com.hokahn.wrhelper`, the Kotlin package keeps the old name.
- The app is not on Google Play yet. Until it is, spend no effort on older versions: no update tests, no compatibility with saved games, no notes about updating. Test a fresh install only.
- The app is a companion for the board game War Room (2nd edition): orders, territories, production, battles, raids, dice. One phone can run the whole game, or each player uses their own phone for their nations (D-43), so build nothing that assumes all nations are present. Offline, no permissions, Kotlin with classic Views, `minSdk` 24, seven languages.

## The owner

- Writes German with Swiss spelling ("ss"). Answer in German, short and plain. Everything in the repository stays English.
- Wants finished and tested changes committed, merged and released without being asked. Say afterwards what was released. Do not release when tests or the build fail, or when a password, key or personal data would go up.
- Likes to see a picture before a larger change of the look.
- Never switch a feature off without asking.

## Code map

All files are in `app/src/main/java/com/hokahn/warroom`.

| File | Holds |
| --- | --- |
| `ScreenActivity.kt` | Frame of every screen (title bar with "<", content, footer), side colours and flags (D-41, D-42), building blocks (cards, buttons, steppers, number fields), `[name]` icon marks in texts |
| `GameActivity.kt` | Base of the phase screens: title, timer, menu, saving, the cover screen against the other side, the way to the next screen and back |
| `MainActivity.kt`, `SetupActivity.kt` | List of games and language button, new game |
| `RoundStartActivity.kt` | Economy phase |
| `PlanningActivity.kt`, `PlanningDoneActivity.kt` | Movement orders with the own key pad, the red screen after them |
| `ExecutionActivity.kt`, `MoraleActivity.kt` | Movement phase, losses and morale |
| `ProductionActivity.kt`, `ProductionPanel.kt`, `ProductionSummaryActivity.kt`, `HistoryActivity.kt` | Buying, summary, past rounds |
| `CalculatorActivity.kt` | Costs without a game |
| `TerritoryActivity.kt`, `Territories.kt` | Who holds what, and the territory data |
| `BattleActivity.kt`, `RaidPanel.kt` | Set up a battle or raid, chances, share and load |
| `DiceActivity.kt`, `DiceView.kt`, `Dice.kt` | Dice table and its physics |
| `Rules.kt`, `Battle.kt`, `Raid.kt` | Rules, combat and raids, covered by unit tests |
| `GameData.kt` | Game state and saved games, one JSON file per game. `Part` (the jobs of a game) and `Phase` (the screens of a round) |

Tests are in `app/src/test/java/com/hokahn/warroom`.

## Common changes

- **A text:** say only what the screen cannot show (D-35). Add it to all seven `app/src/main/res/values*/strings.xml`. `TranslationTest` fails on a missing key, icon mark or placeholder. See D-27 and D-28.
- **An icon inside a text:** a vector drawable and a line in `ICONS` in `ScreenActivity.kt`, then write `[name]` in the text.
- **A screen:** extend `ScreenActivity`, add it to `AndroidManifest.xml`, fill it inside `build { }`. "<" comes by itself and calls `back()`. Override `back()` if it must lead elsewhere (D-30).
- **A screen of a round:** add it to `Phase` with its `parts` (`GameData.kt`) and to `PartsTest.kt` (D-32).
- **A saved value:** write it in `toJson` and read it in `fromJson` (`GameData.kt`).
- **The launcher icon:** change and run `tools/logo.py` (D-31).

## Build, test, release

Needs JDK 17 to 23 (the releases were built with 23, Gradle 8.13 does not run on newer ones), the Android SDK with platform 36, and `ANDROID_HOME` set to the SDK.

```
gradlew testDebugUnitTest lintDebug assembleRelease
```

Lint must show no error. D-25 explains some of the warnings.

1. Branch from `main`. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run the command above. Commit before the build you release, the APK records the commit.
3. Sign with the owner's key. It is outside the repository in `Documents/Apps/Schluessel/WarRoom-Schluessel`, alias `warroom`. Never print or commit the password.

```
zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk aligned.apk
apksigner sign --ks release.keystore --ks-key-alias warroom --ks-pass file:PASSWORD_FILE --out WRHelper.apk aligned.apk
apksigner verify --print-certs WRHelper.apk
```

4. The certificate SHA-256 must be `0090c32009ca931c49a6314faa7b1e1fb7734394d71d30973e10901fa684f8d5`. With another key nobody can update.
5. Look for private data in the diff and in the APK: names, e-mail addresses, local paths, keys. A hit for "gmail" in `classes.dex` is the public list of web address endings. Pictures carry no metadata.
6. Pull request, merge commit, then `gh release create vX.Y WRHelper.apk`. Download the file again and compare the hash.

## Test on a device

The repository has no automatic screen tests. Screens were checked on an emulator (API 36, 1080 x 2400), driven with `adb`. Start it with a time limit and shut it down afterwards. On the owner's Windows PC, set `ANDROID_AVD_HOME` and `ANDROID_SDK_ROOT` with backslashes, with forward slashes the emulator stops with "missing a kernel file".

- Density 420 is 411 dp wide, like the owner's phone. Density 480 is 360 dp, the narrowest case to check.
- `adb shell cmd locale set-app-locales com.hokahn.wrhelper --locales es` switches the language (Android 13 and newer).
- `adb shell uiautomator dump` lists the views. Title bar ids: `btnBack`, `tvTitle`, `tvSubtitle`, `tvTimer`, `btnMenu`.
- After starting the emulator wait for `sys.boot_completed` before you install.
- `run-as` does not work on a release build, read the screen instead of the save files.
- At the end `adb logcat -d -b crash` shows no line of the app.

## Readme pictures

`docs/01` to `07` are 540 x 1200 JPEG files without metadata, taken at density 420, in English, with Global War and all nations. Retake the ones a change of the look touches.

| File | State shown |
| --- | --- |
| `01-round-start` | Economy phase of a new game |
| `02-orders` | British orders 26 to B5, 5 to P-13, 11 to A-5, then command 26 again (the warning) |
| `03-production` | British production |
| `04-battle` | Axis 5 attacking infantry and 2 strategic bombers, Allies 3 attacking infantry, chances |
| `05-dice` | Ten dice after they lie still |
| `06-territories` | Germany in round 2 |
| `07-raid` | Bombing with 2 bombers, loss limit 2 oil, one infantry and one bomber in construction, chances |

## Open

- The jobs of a running game cannot be changed (D-32).
- A language change while the red "Planning finished" screen is open leaves the movement screen below in the old language until it is opened again.
- A game without losses and morale and without income has no round start screen, so "Supply disrupted" cannot be set and all order slots show.
- Narrow phones (360 dp): on the planning screen "British Commonwealth" and its translations take two lines, and the digit keys end up under the footer until you scroll. Since 1.1, not fixed.
- Not tested: Android 7 to 12, the Android 7 launcher icon on a device, and no native speaker has read es, fr, it, zh and ja. All developer tests ran on an emulator.
- Battle chances leave out garrisons, troop transports, carrier fighters lost with their carrier and Quick Battle (D-15).
- A running battle lives only in memory, closing the app ends it (D-23).
- The territory list is not checked against the physical cards (D-18).
- Releases 1.0 to 1.3 and the git history still hold the old icon, the logo of the game (D-31). Removing it rewrites history, ask the owner first.

## Game facts

From the official rulebook of Nightingale Games, and for the territories from the source named in D-18. Take facts only, never rules text or artwork.
