# Notes for further development: WR Helper

**Start with `docs/HANDOFF.md`:** state of the project, code map, build, test, release, open points.

Android app in Kotlin (applicationId `com.hokahn.wrhelper`, Kotlin package `com.hokahn.warroom`, minSdk 24). One activity per screen, all screens share `ScreenActivity`. Rules in `Rules.kt`, combat in `Battle.kt`, raids in `Raid.kt`, territory data in `Territories.kt`, dice physics in `Dice.kt`, saved games in `GameData.kt`. Texts are in `res/values` (English) and in `values-de`, `values-es`, `values-fr`, `values-it`, `values-zh-rCN` and `values-ja`. Change all seven, `TranslationTest` checks keys, icon marks and placeholders.

**Read `docs/DECISIONS.md` before you change something, and add your decision there.** Tests: `gradlew testDebugUnitTest`.

## Build and release

The steps are in `docs/HANDOFF.md`. The signing key is not in the repository.

**The app is not on Google Play yet.** Until it is, do not test updates from older versions and do not care about their saved games. Test a fresh install only.

No game rules text or artwork of War Room belongs in this repository.

## Rules for this repository

- It is public (MIT). Publish only under the name Hokahn. Before every push, check files, images and built programs for real names, e-mail addresses and local user paths. Remove image metadata.
- Commit as `Hokahn <101795462+Hokahn@users.noreply.github.com>`.
- README text is plain English: short sentences, active voice, no dashes or semicolons.
- The owner writes in German (Swiss spelling) and likes to see a sketch or picture before a larger change.
