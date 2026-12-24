# Zonepip backlog: next 6 ready-to-build specs

Ordered by what is needed for a closed-testing build first (1 to 3), then by impact on retention, installs and Pro conversion (4 to 6).

State of `main` these specs are written against: engine, generator and catalog, game screen, levels and progress, Pro/ads hooks, settings, How to play, gameplay analytics, feedback email, closed-testing checklist, accessibility and colour-blind-safe boards, first-run tutorial, Daily with streak, Stats and achievements, Pro board themes and Large/Expert packs are all merged (issues #2 to #6, #9, #16 to #21). Nothing below repeats them.

Rules and vocabulary come from `app/src/main/kotlin/com/postpole/zonepip/engine/RULES.md`. Always write "Zonepip" (singular). Original rules, art and names only. The only data message is "Your data is stored on your device." Make no connectivity claims in any copy.

Every spec ends with its own Do-not-touch list so one spec can be copied into an issue alone. Where a spec names a file or class, check it still exists on current main before starting.

---

## 1. Crash-safety for stored data (DataStore, autosave, Room)

### Problem
Progress, settings, the autosaved board, Daily streaks and the Pro flag all live in one DataStore file (`PreferenceDataStoreFactory.create` in `di/AppModule.kt`, no corruption handler). If that file is corrupted (full disk, killed write, bad restore), every `dataStore.data` collector throws `CorruptionException` and the app can crash on launch, over and over. The autosaved board (`game_current_board` in `GameRepository`) is parsed on start-up, so a malformed or stale value must not crash it either. A crash loop in closed testing is the worst possible first impression, and Crashlytics would only report it after the fact.

### Exact behaviour
- Create the DataStore with a `ReplaceFileCorruptionHandler` that returns empty preferences and reports the failure through `Analytics.recordNonFatal`. The app then starts like a fresh install (tutorial shows again, progress is empty) instead of crashing.
- Reading the autosaved board: if the stored level id is unknown, or the board string does not match the level (wrong length, bad characters, wrong size), drop the autosave silently, clear the two keys, record a non-fatal, and open the level fresh. Never throw to the UI.
- Reading `game_level_results` and `daily_*` keys: skip entries that do not parse and keep the rest (follow what `DailyRepository` already does with `runCatching`; apply the same to `GameRepository` results and `StatsRepository`).
- Room: when the database cannot be opened (for example a failed migration), do not use `fallbackToDestructiveMigration`. Catch the open failure where the DAO is first used on the Home/Backup path, record a non-fatal and show the existing "something went wrong" style toast. The game, levels and settings screens must not depend on Room.
- No user-visible new strings other than reusing an existing generic error message.

### Acceptance criteria
- A DataStore file containing garbage bytes does not crash the app; it starts with defaults.
- A corrupt autosave opens the level fresh and removes the bad keys.
- One bad entry in results or daily dates does not hide the good ones.
- Handled failures are recorded with `recordNonFatal` exactly once each.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit test (Robolectric, temp file): write garbage into the DataStore file, build the store with the handler, collect settings and progress, assert defaults and one recorded non-fatal (use a fake `Analytics`).
- Unit tests for `GameRepository`: unknown level id, wrong-length board, invalid characters and a valid board each give the expected result and clear the keys only when invalid.
- Unit tests: a results set with one malformed entry still returns the valid ones in `GameRepository` and `StatsRepository`.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- Do not remove or alter the AD_ID permission or Ad ID collection.
- No Room schema, backup-format, billing or permission changes. Do not rename existing DataStore keys.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 2. Store readiness: privacy link, Data safety inputs, listing refresh and screenshot seed

### Problem
`res/values/app_config.xml` still holds the template placeholders (`https://example.com/privacy`, `support@example.com`), so Settings would open a dead page and Send feedback would email nobody. `docs/store-listing.md` was written before Daily, Stats, the tutorial, board themes and the Large/Expert packs existed, and it has no Data safety worksheet. Screenshots need a repeatable, populated state or they will show an empty app.

### Exact behaviour
- Settings: the "Privacy policy" row is hidden when `privacy_policy_url` is blank, mirroring how "Send feedback" is already hidden when `support_email` is blank. Keep the placeholder values in the repo (a maintainer replaces them); do not invent a real URL or address.
- Add a unit test `AppConfigTest` that parses both values and asserts: the URL is `https` with a host, the email is a valid shape, and, as a separate test marked with a clear message, that the values are not the template placeholders. The placeholder test must be `@Ignore`d with the reason "enable before release" so CI stays green today.
- Add `docs/DATA_SAFETY.md`: a worksheet a maintainer can copy into Play Console. Sections: data collected (app interactions and crash logs through Firebase Analytics and Crashlytics; device or other IDs because Ad ID collection stays on for Google Ads), purposes (analytics, app functionality, advertising), not collected (no accounts, no location, no contacts, no files read except the ones the user picks for backup), sharing statement, deletion statement. State "Your data is stored on your device." and nothing about connectivity. Derive each line from `AndroidManifest.xml` permissions and the events listed in `analytics/Analytics.kt`; say so in the doc.
- Refresh `docs/store-listing.md`: mention Daily with streak, Stats and achievements, the interactive tutorial, colour and pattern board styles, Pro themes and Large/Expert packs, keeping Pro described as a one-time purchase. Update the screenshot list to the real screens. Keep the title and short description limits (30 and 80) and add a test-free character-count note.
- Screenshot seed (debug builds only, in `app/src/debug`): a `DemoSeed` that, when the debug build is launched with the string extra `zonepip_demo=screenshots`, marks a fixed set of levels as cleared, sets a 5-day Daily streak and a mid-level autosave, and skips the tutorial. Release builds must not contain the class. Document the adb command in `docs/SCREENSHOTS.md`.

### Acceptance criteria
- With a blank `privacy_policy_url` the row is hidden; with a value it opens the link through `launchSafelyOrToast`.
- `docs/DATA_SAFETY.md` exists and every entry traces to the manifest or an analytics event.
- `store-listing.md` matches the current feature set and limits.
- `DemoSeed` is not in the release variant (check with `./gradlew assembleRelease` output or a unit test on source sets).
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests: `AppConfigTest` as above (one active, one ignored).
- Unit test or Compose test: privacy row hidden when blank, shown otherwise.
- Unit test for `DemoSeed` in `src/testDebug` or equivalent: it produces the expected cleared set, streak and autosave through the repositories.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- Do not remove or alter the AD_ID permission or Ad ID collection; the Data safety doc declares it.
- No real URLs, emails or prices invented in copy. No connectivity claims.
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 3. Navigation and screen smoke tests

### Problem
Unit tests cover the engine, repositories and several screens separately, but nothing walks the whole app: `AppNavHost` (Levels, Game, Settings, Pro, How to play, Stats), the first-run tutorial hand-off, and the bottom bar. A broken route, a missing Hilt binding or a screen that throws on an empty state would only show up on a device.

### Exact behaviour
- Add Robolectric Compose tests that launch `AppNavHost` (with fakes or in-memory repositories, no Firebase, no Play Billing) and assert behaviour. No production behaviour changes, except tiny testability seams if needed (for example a parameter with a default value).
- Cover: start destination is Levels; each bottom-bar item navigates to its screen and back; Levels opens Stats and Pro; Settings opens How to play and Pro; the bottom bar is hidden on Stats, Pro and How to play; `onScreen` is called with each route once per navigation.
- Empty-state smoke tests: Levels, Stats, Settings and Game render with no saved progress and no crash; Game renders with an autosaved board and with a cleared level.
- Extend the existing `CopyRulesTest` (it currently checks banned names and the app name) with a check that scans `res/values*/strings.xml` for connectivity claims (for example "offline", "online", "internet", "cloud", "sync", "server") and for the plural "Zonepips", and fails if any string uses them. Do not duplicate the existing tests.

### Acceptance criteria
- All listed navigation paths and empty states are asserted.
- Tests run on the JVM with `./gradlew testDebugUnitTest` (no emulator) and are not flaky: no real-time sleeps, use the Compose test clock or idling.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- This spec is the tests. Name the new files `AppNavHostTest` and `EmptyStatesTest` under `app/src/test/kotlin/com/postpole/zonepip/ui/`.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No behaviour, string, Room schema, backup-format, billing or permission changes; only additive test seams.
- Do not weaken or delete existing tests.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 4. Backup that covers all progress (backup format v3)

### Problem
Backup v2 (`BackupRepository`) stores only `items` and `completedLevels`. After a restore on a new phone, per-level results (times, hints, undo counts used by Stats and achievements), the Daily cleared dates and streaks, and the settings players care about (board theme, region style, sound, haptics, theme mode) are gone, so Stats shows zero and the streak resets. Losing a long streak is a strong churn trigger, and "back up and restore" is an advertised feature.

### Exact behaviour
- Bump the format to version 3. Add top-level arrays/objects: `levelResults` (the entries now stored in `game_level_results`), `daily` (`clearedDates` as `yyyy-MM-dd` strings, `streak`, `bestStreak`, `lastCleared`), and `settings` (`themeMode`, `regionStyle`, `boardTheme`, `soundEnabled`, `hapticsEnabled`, `dynamicColor`).
- Import stays atomic and validating: parse and validate everything first, then write. Reject files from a newer version with the existing `InvalidBackupException`. v1 and v2 files still import and leave the data they do not carry untouched.
- Merge rules on import: `levelResults` keeps the better (lower time) result per level id; `completedLevels` is a union; Daily cleared dates are a union and the streak is recomputed from the dates with the same logic `DailyRepository` uses, taking the larger best streak. Unknown enum values and unknown level ids are dropped, not fatal.
- A board theme that needs Pro is restored as the default theme when the device is not Pro. Do not store or restore the Pro flag, the autosaved board, the tutorial flag or the achievement-emitted set.
- Size caps: reuse the existing read cap and add caps for the new arrays (for example 10,000 results, 5,000 dates).
- Update the format comment in `BackupRepository` and the Backup paragraph of `README.md`.
- Event `backup_imported` already exists; keep its params unchanged.

### Acceptance criteria
- Export then import into a fresh install reproduces Stats numbers, Daily streaks and the chosen settings (except as listed above).
- v1 and v2 backups from the repo test fixtures still import.
- An invalid or oversized new field fails the whole import and leaves existing data untouched.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Round-trip test (extend `BackupRoundTripTest`): populate results, Daily dates and settings; export; import into empty repositories; assert equality.
- Unit tests: v1 and v2 compatibility, newer version rejected, merge keeps the lower time, streak recomputed from dates, non-Pro device falls back to the default board theme, unknown enum values dropped, oversize arrays rejected.
- Unit test: a failed validation writes nothing (existing data unchanged).

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema, billing or permission changes; keep Android Auto Backup off.
- Do not rename existing DataStore keys or change the v1/v2 reading code paths except to share helpers.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 5. Pro nudges at moments of success

### Problem
Pro is reachable from Settings, the Levels screen and locked themes or packs, but nothing speaks to a player at the moment they are happiest or most engaged. Locked items convert only players who go looking. A light, capped, never-blocking nudge after a win is the cheapest way to lift Pro conversion without annoying anyone.

### Exact behaviour
- Add a `ProNudgePolicy` (pure Kotlin, injected `Clock`) that decides whether to show a nudge on the level-cleared card. Show it only when all hold: the user is not Pro; this is a clear of a normal or Daily level, not a tutorial level; the total cleared count is at least 8; the player has cleared at least 3 levels since the last nudge; at least 7 days have passed since the last nudge; fewer than 4 nudges have ever been shown.
- Nudge content: one line on the cleared card, for example "Enjoying Zonepip? Pro adds board themes and Large and Expert packs", plus a "See Pro" text button that opens the existing Pro screen. Also a "Not now" button. No timers, no full-screen dialog, no interstitial, never while the board is being played. Copy shows no price and no connectivity claims.
- Persist `pro_nudge_last_ms`, `pro_nudge_count`, `pro_nudge_levels_since` in DataStore. Tapping "Not now" counts as shown; do not nudge again for 14 days after "Not now".
- Never show for Pro users, and hide immediately if the entitlement arrives.
- Events: `pro_nudge_shown` and `pro_nudge_tap` (param `action` = `see_pro` or `dismiss`); a `see_pro` tap also leads to the existing `pro_screen_view`.

### Acceptance criteria
- The nudge appears at most once per cleared card and never for Pro users or tutorial levels.
- All frequency caps hold across restarts.
- The cleared card still shows Next level and other existing actions in the same places; at font scale 2.0 nothing is clipped (extend the existing font-scale test).
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests for `ProNudgePolicy` with an injected `Clock`: each rule alone blocks (n-1 passes, n allows), cooldown after "Not now", lifetime cap of 4.
- Unit test: persistence across a new repository instance.
- Compose test (`ProGateTest` pattern): the nudge shows when eligible, "See Pro" navigates to Pro, and Pro users never see it.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No billing, product-id, purchase-flow, Room schema, backup-format or permission changes.
- No new ad placements, no ad shown before or during play.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 6. Assist options: auto-cross, mistake check and timer visibility

### Problem
Players differ widely: beginners want the board to cross out cells that are ruled out, experts want a clean board and no pressure, and some find the running timer stressful. Today these are fixed. A short "Gameplay" section in Settings makes the game friendlier for new players (better first-week retention) and more satisfying for experts, at no running cost.

### Exact behaviour
- Settings > "Gameplay" with three switches stored in DataStore:
  - "Auto-cross ruled-out cells": when on, cells that share a row, column or region with a marker, or touch a marker (diagonals too), are shown as ruled out. Default on for new installs, and off for installs that already finished the tutorial before this version (so existing players see no change). Before building, read `GameViewModel`/`GameScreen` to see what is currently shown as blocked and keep that as the "on" behaviour, so this spec only adds the off state.
  - "Highlight mistakes": when on (default), clashing markers are outlined in red as today; when off, clashes are not outlined, and the level only counts as cleared when the board satisfies all rules, as now.
  - "Show timer": when off, the timer is hidden on the game screen but time is still recorded for Stats.
- The switches only change presentation. Engine rules, the solver, hints and level validity do not change, and the hint action still works with all switches off.
- TalkBack descriptions follow the setting: a ruled-out cell is only announced as blocked when auto-cross is on; the conflict suffix is only announced when highlighting is on.
- Event: `assist_changed` with params `option` (`auto_cross`, `mistakes`, `timer`) and `enabled` (boolean). No other data.
- Add the three rows to the closed-testing checklist in `docs/CLOSED_TESTING.md` and to the Settings line of `docs/store-listing.md`.

### Acceptance criteria
- Each switch changes only its own behaviour, persists across restarts and applies immediately to an open board.
- Autosave and restore keep working with every combination.
- Time is still recorded for Stats when the timer is hidden.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests for `SettingsRepository`: defaults for new installs, the existing-player default for auto-cross, persistence.
- Unit tests for the view-model state mapping: blocked cells and conflicts exposed or hidden per setting, with identical engine state.
- Extend `GameBoardAccessibilityTest`: descriptions with and without blocked and conflict suffixes.
- Unit test: `assist_changed` emitted once per toggle with the right params.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No engine rule, solver, generator, level text or catalog changes (level ids and golden tests stay frozen).
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.
