# WR Helper

WR Helper is an unofficial Android companion app for the board game War Room (2nd Edition). It replaces the paper planning pads. You plan movement orders on the phone, keep track of the territories and the income, calculate the build costs in Oil, Iron and OSR, run a phase timer, fight out battles and raids with their chances and with dice, and review past rounds. The app speaks English, German, Spanish, French, Italian, Chinese and Japanese. The app applies the special rules of each nation and scenario for you. It's a fan project, free, and works offline.

**One phone or many.** One phone can run the whole game and go around the table. Or every player uses their own phone and picks only their one or two nations.

<table>
  <tr>
    <td><img src="docs/01-round-start.jpg" width="190" alt="War Room companion app: economy phase with all nations"></td>
    <td><img src="docs/02-orders.jpg" width="190" alt="Digital movement orders for War Room with a warning for a command used twice"></td>
    <td><img src="docs/03-production.jpg" width="190" alt="War Room production calculator with Oil, Iron and OSR"></td>
    <td><img src="docs/06-territories.jpg" width="190" alt="War Room territory list with strategic value and income"></td>
  </tr>
  <tr>
    <td align="center"><sub>Round start</sub></td>
    <td align="center"><sub>Movement orders</sub></td>
    <td align="center"><sub>Production</sub></td>
    <td align="center"><sub>Territories</sub></td>
  </tr>
  <tr>
    <td><img src="docs/04-battle.jpg" width="190" alt="War Room battle odds calculator"></td>
    <td><img src="docs/07-raid.jpg" width="190" alt="War Room strategic bombing raid calculator"></td>
    <td><img src="docs/05-dice.jpg" width="190" alt="War Room 12 sided dice roller"></td>
  </tr>
  <tr>
    <td align="center"><sub>Battle chances</sub></td>
    <td align="center"><sub>Raid chances</sub></td>
    <td align="center"><sub>Dice table</sub></td>
  </tr>
</table>

The [3-minute demo video](https://youtu.be/uJH_s1w5L-E) shows version 1.0.

## What the app does

| Function | Description |
| --- | --- |
| Two ways to play | A new game takes the whole game on one phone, or only your own nations. |
| Who is who | Screens of the Allies are blue and screens of the Axis are red. Flags mark the nations. |
| Pick the jobs | Tick what the app takes over in a game: orders and movement, losses and morale, or income and buying units. It shows only those screens. |
| Cover screen | It hides orders from the other side when the phone changes hands. Switch it off if you play both sides yourself. |
| Digital orders | You type orders on a key pad in the app. It accepts only regions that are on the map and warns you when a command has two orders. Two windows ask before planning ends. Then a red screen tells everyone that the orders are final. |
| Scenarios | Global War, War in Europe, War in the Pacific, North Africa and Eastern Front. The app filters nations and unit limits for the scenario. |
| Rules | The app applies the order limits, the morale zones, the turn order and the build limits of each nation. |
| Territories | See who holds which territory. Capture one or mark it embattled, and the app works out income, stress and medals. Search by name or number. Undo takes back a wrong change. |
| Battle chances | Enter both forces. The app simulates 5000 battles and shows the chances, the average losses and what they cost. It can also look for better stances for your side. |
| Raids | Chances and dice for strategic bombing raids and convoy raids. |
| Share a battle | Send a battle to a friend as a line of text. They copy it and press Load. |
| Dice table | Throw the 12-sided combat dice with your finger. Fight a whole battle batch by batch, or roll a few dice. |
| Production calculator | The app calculates build costs in Oil, Iron and OSR, also without a game. It blocks illegal builds, for example units with oil costs for China. In a game you also enter what you pay for repairs. |
| Game management | A phase timer (0 to 60 minutes) and a history of past rounds. |
| Languages | English, German, Spanish, French, Italian, Simplified Chinese and Japanese. The app follows your phone, or you pick with the Language button. Territory names stay in English. |
| Standalone calculator | A separate tool for quick resource calculations. |

## How a game works with the app

1. Create a new game. Enter a name, choose the scenario, take the whole game or your own nations and tick what the app should help with. Set the timer per phase. The app leaves out the steps below that you did not tick.
2. Start a round. The income comes from the territory list. Check resources and morale if you want the app to track them.
3. Plan the movement. Each nation types its orders and its oil bid. Confirm twice to finish. The orders are final then.
4. Resolve the movement in turn order and mark each order. The app shows the turn order only when all nations are on the phone.
5. Enter the losses. The app works out stress and zone.
6. Run the production. Enter repairs, trade if needed and add units with + and -.
7. Start the next round. The history keeps all past rounds.

## Installation

1. Download `WRHelper.apk` from the [latest release](../../releases/latest).
2. Open the file on your Android device (Android 7.0 or newer).
3. If Android asks, allow the installation of apps from unknown sources.

## Frequently asked questions

### Is there a companion app for War Room (2nd Edition)?

Yes, this one. It's free, made by a fan, and works offline on Android.

### Is it official?

No. The project has no connection to Nightingale Games. See the disclaimer below.

### Does it need an account, internet access or permissions?

No. The app declares no Android permissions and contains no ads or analytics code.

### Are the translations correct?

No native speaker has checked the Spanish, French, Italian, Chinese and Japanese texts yet. Please report wrong words.

### Is it on the Google Play Store?

Not yet. Install the APK from the releases page.

### Does it work on iPhone?

No. It runs on Android only.

## Build from source

The repository holds the full Android Studio project. Open the folder in Android Studio, or build on the command line:

```
gradlew assembleRelease
```

To work on the code, start with `docs/HANDOFF.md`.

## Disclaimer

This fan project has no connection to Nightingale Games. It helps gaming groups play faster, and the author shares it with the community for free. Feedback and bug reports are welcome.

## License

The source code of the app is under the [MIT License](LICENSE). War Room is a trademark of Nightingale Games. The app contains no rules text or artwork of the game.

<sub>Keywords: War Room companion app, War Room 2nd Edition helper, War Room board game app, Nightingale Games fan app, Larry Harris War Room, board game production calculator, movement orders planner, Android APK, tabletop game helper.</sub>
