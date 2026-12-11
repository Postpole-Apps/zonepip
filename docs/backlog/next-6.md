# Zonepip backlog: next 6 ready-to-build specs

Ordered by what is needed to reach a closed-testing build first, then by impact on installs, retention and Pro conversion.

These specs start after the V1 issues: #2 (engine, merged), #3 (generator and catalog), #4 (game screen), #5 (levels and progress), #6 (Pro/ads hooks, settings, How to play, store basics) and #9 (crash-safety in `logLaunch`). Nothing below repeats those. Where a spec needs something from them, it says so.

Rules and vocabulary come from `app/src/main/kotlin/com/postpole/zonepip/engine/RULES.md`. Always write "Zonepip" (singular). Original rules, art and names only. The only data message is "Your data is stored on your device."

Every spec ends with its own Do-not-touch list so one spec can be copied into an issue alone.

---

## 1. Gameplay analytics funnel and closed-testing readiness (after #6)

### Problem
The `Analytics` interface only knows the template events (`app_open`, `first_launch`, `screen_view`, purchase and backup events). A closed test cannot show where testers get stuck, which levels are too hard, or whether hints are used.

### Exact behaviour
- Add events through the existing `Analytics` interface (no new SDK, no new permission): `level_start` (level id, size, band), `level_complete` (level id, seconds, hints used, undo count), `level_abandon` (level id, seconds; fired when leaving a level that is not cleared), `hint_used` (level id), `level_restart` (level id).
- Params are numbers and short ids only. No free text, no user identifiers.
- Each event fires once per real action. Restoring an autosaved game does not fire `level_start` again.
- Settings gets a "Send feedback" row that opens an email intent to `support_email` from `res/values/app_config.xml`, prefilled with the app version and current level id. If `support_email` is blank, hide the row.
- Add `docs/CLOSED_TESTING.md`: a short tester checklist (what to try, known limits, how to report a bug). No connectivity claims.

### Acceptance criteria
- All five events are emitted with the params above on the normal play path, and only there.
- The no-op `Analytics` still works when Firebase is absent.
- "Send feedback" is hidden when `support_email` is blank.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests with a fake `Analytics`: start, hint, restart, complete and abandon each emit the expected event and params once.
- Unit test: restoring a saved game does not emit `level_start`.
- Unit test for the feedback intent builder (subject, body, blank-email case).

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- Do not remove or alter the AD_ID permission or Ad ID collection.
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 2. First-run interactive tutorial (after #3, #4, #6)

### Problem
#6 adds a static How to play page, but new players still meet an empty board cold. The rules (one marker per row, column and region; no touching, diagonals included) are easiest to learn by doing, and first-session drop-off is the biggest install-to-retention leak.

### Exact behaviour
- On first launch (DataStore flag `tutorial_done`, default false) open a guided tutorial before the level grid, using the hand-made tutorial levels from #3 (sizes 4 to 5).
- 3 to 4 steps, each a small board with one instruction line and a highlighted target: place a marker; see a row/column/region become satisfied; see touching cells (diagonals too) become blocked; use a "not here" note and undo.
- A step advances only when the player makes the highlighted move. Wrong taps show a short hint line, with no penalty, lives or timer.
- "Skip" is always visible and sets `tutorial_done`; finishing also sets it. Back press asks for one confirmation and then behaves like Skip.
- Settings gets "Replay tutorial". The #6 How to play page is unchanged.
- Events: `tutorial_start`, `tutorial_step` (index), `tutorial_complete`, `tutorial_skip`.

### Acceptance criteria
- A fresh install shows the tutorial once; after finishing or skipping it never shows again unless replayed.
- Every step is completable under the engine rules in `RULES.md`, and moves are checked by `GameBoard`, not hard-coded answers where avoidable.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests for the tutorial state machine: advance on the correct move, ignore wrong moves, skip and finish set the flag.
- Unit test: each step's expected move is legal on its board.
- Compose test (Robolectric, `createComposeRule()`): first launch shows the tutorial; with the flag set it does not.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 3. Accessibility and colour-blind-safe boards (after #4)

### Problem
Regions are told apart mostly by colour. Players with colour-vision deficiency, low vision or TalkBack cannot reliably play, which limits reach and Play ratings. #4 adds colours and patterns but no user control and no screen-reader support.

### Exact behaviour
- Settings > "Board display": region style `Colours`, `Colours + patterns` (default) or `Patterns only` (high contrast, uses only the theme's on-surface colour). Stored in DataStore.
- The default palette must stay distinguishable under deuteranopia and protanopia. Record the colour values and how this was checked in a comment next to the palette.
- Cell touch targets are at least 48dp for boards up to 9x9; larger boards scroll or zoom instead of shrinking cells below 36dp.
- TalkBack: each cell has a description such as "Row 3, column 5, region C, marker", "not-here note", "empty" or "blocked". "Row 2 complete" and "Level cleared" are announced through live regions.
- Respect system font scale and "Remove animations" (skip celebratory animation when animations are off).
- Reuse the haptics toggle from #6; do not add a second one.

### Acceptance criteria
- Each of the three styles renders and persists across restarts.
- Every cell exposes a description; none relies on colour alone.
- Font scale 2.0 does not clip the level-cleared card or Settings rows.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit test: the cell description function covers empty, marker, note, blocked and region letter for N = 4 and N = 26.
- Unit test: the palette has at least N distinct region styles, each with a distinct pattern id, for every supported size.
- Compose test (Robolectric): each style renders and cells carry content descriptions.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 4. Daily Zonepip with streak (after #3, #5)

### Problem
Sequential levels end when the catalog ends, and nothing gives a reason to return tomorrow. A daily puzzle with a streak is the cheapest retention loop and needs no server.

### Exact behaviour
- Home gets a "Daily" card. The puzzle is generated on the device from the local date (`yyyy-MM-dd`, device time zone) as the seed, using the seeded generator from #3, so every player gets the same level on the same date. Size rotates by weekday through a constant table (for example 5 Mon-Tue, 6 Wed-Thu, 7 Fri-Sat, 8 Sun).
- The level is checked with the engine solver (exactly one solution) before it is shown. If the check fails, deterministically advance the seed (`date#n`) until it passes.
- Per-date progress is stored in DataStore: cleared dates, current streak, best streak. A streak counts consecutive local dates cleared; a missed day resets it to 0. A clock moving backwards never lowers a stored streak.
- In-progress daily games autosave like #4.
- The Daily card and the level-cleared card show current and best streak. Events: `daily_start`, `daily_complete` (streak length).
- Reminder notifications are out of scope (they need a permission).

### Acceptance criteria
- The same date always gives the identical level; different dates give different levels.
- Clearing today's level twice does not double-count the streak.
- The streak resets after a skipped day and survives a restart.
- Every daily level passes the single-solution check.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests: date-to-seed determinism, weekday-to-size table, validation fallback advances the seed.
- Unit tests with an injected `Clock`: streak increment, same-day repeat, gap reset, time zone change, clock moving backwards.
- Golden test: three fixed dates produce frozen level text, like the generator golden test in #3.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema change (use DataStore only) and no backup-format change; a follow-up issue can add the streak to backup.
- No billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 5. Stats and achievements screen (after #5)

### Problem
Players clear levels but get no sense of progress or mastery. A local stats page and a few achievements give long-term goals with no backend.

### Exact behaviour
- New "Stats" screen reachable from Home: levels cleared, total play time, average and best time per grid size, hints used, current and best daily streak (shown only once spec 4 exists).
- Stats are derived from the level results saved by #5. Do not change the Room schema; if a field is missing, compute what is possible and hide the rest.
- Achievements are derived, not stored: first level, 10 / 50 / 100 levels cleared, a level cleared with no hints and no undo, first 8x8 clear, 7-day streak. Each shows a name, a one-line description and a locked/unlocked state. Original names and Material icons only.
- Events: `stats_view`, and `achievement_unlocked` (id) the first time an achievement unlocks on this device (emitted ids tracked in DataStore).

### Acceptance criteria
- Numbers match a seeded test dataset.
- The empty state (nothing cleared) shows friendly text with no crash or divide by zero.
- Each achievement unlocks at exactly its threshold.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests for the stats calculator: empty, one result, many results, ties, missing times.
- Unit tests for each achievement threshold (n-1 locked, n unlocked).
- Unit test: `achievement_unlocked` fires once per id.
- Compose test (Robolectric): empty and populated states render.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema, backup-format, billing or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.

---

## 6. Pro value: themes and extra level packs (after #3, #6)

### Problem
#6 wires Pro so it removes ads, but "no ads" alone converts weakly. Pro needs visible extras that cost nothing to run: cosmetic themes and larger puzzle packs generated on the device.

### Exact behaviour
- Reuse the existing Pro entitlement from the template billing code. Do not add products or change the purchase flow.
- Three extra board themes (original colour sets and marker shapes) in Settings > "Board display". Free users see them locked with a Pro badge that opens the existing Pro screen; the default theme stays free.
- Two extra packs on the levels screen: "Large" (9x9 to 12x12) and "Expert" (deepest-deduction levels from the #3 generator bands). Free users see the packs locked, with the first 3 levels of each as a free preview.
- The Pro screen lists the real benefits (no ads, themes, packs). Copy makes no connectivity claims and shows no invented prices; the price comes from Play Billing.
- Events: `pro_feature_tap` (feature id); `pro_screen_view` is reused.
- If the entitlement is revoked (for example a refund), themes and packs re-lock but progress is never deleted.

### Acceptance criteria
- Locked items open the Pro screen and never start a level or apply a theme when not Pro.
- Pro users can apply every theme and open every pack; free users can play the preview levels.
- Every pack level passes the engine single-solution check, and level ids are stable across app versions.
- `./gradlew assembleDebug testDebugUnitTest lint` is green.

### Tests
- Unit tests for the gating logic: free vs Pro for themes, packs and preview levels; revoke re-locks.
- Golden test: the first 3 levels of each new pack are frozen text, valid and unique-solution.
- Compose test (the `ProGateTest` pattern, Robolectric): a locked theme shows the badge and navigates to Pro.

### Do-not-touch
- No versionCode/versionName changes, no .github/workflows edits, no secrets or google-services.json.
- No Room schema, backup-format, billing, product-id or permission changes.
- One PR from up-to-date main, body contains "Closes #N", no stacking.
- Run gradle only as `./gradlew assembleDebug testDebugUnitTest lint` from the repo root.
