# Zonepip: Google Play store listing (draft)

Draft text for Claude/maintainers to paste into Play Console. Review before publishing.
Always "Zonepip" (singular). Original rules and art only. The only data message is
"Your data is stored on your device."

## Title (max 30)
Zonepip

## Short description (max 80)
A calm logic puzzle: one marker per row, column and region.

## Full description (max 4000)
Zonepip is a quiet, original logic puzzle. Each board is split into coloured regions. Your job is
to place markers so that every row, every column and every region has exactly one marker, and no
two markers touch, not even diagonally.

HOW IT WORKS
- A short interactive tutorial walks you through your first boards. Replay it any time from Settings.
- Tap a cell to cycle: a cross (not here), a marker, then clear.
- Long-press to place or clear a marker directly.
- Clashing markers are outlined in red so you can spot mistakes.
- Undo, Restart and Hint are always one tap away.

DAILY, STATS AND ACHIEVEMENTS
- A new Daily puzzle every day. Clear it on consecutive days to build a streak.
- Stats show your cleared levels, your streaks and how you play.
- Unlock achievements as you go.

MADE TO BE FAIR
- Every level can be solved by pure deduction. No guessing.
- Choose how regions are told apart: colours, colours with patterns, or patterns only. The board stays readable without relying on colour.
- Your progress is saved automatically. Pick up with Continue.

YOUR DATA
- Your data is stored on your device.
- Back up your progress to a file and restore it any time.

ZONEPIP PRO
- One-time purchase. No subscription.
- Removes all ads.
- Unlocks the Pro board themes and the Large and Expert level packs.
- Restore purchases from Settings.

Settings include sound and haptics switches, assist switches (auto-cross ruled-out cells, highlight mistakes, show timer), light and dark themes, the board style, and a How to play guide.

## Category and tags
- Category: Games > Puzzle
- Tags: logic puzzle, brain teaser, deduction, grid puzzle. Make no connectivity claims anywhere.

## Graphics (committed in `docs/store/`)
Regenerate all of them with `./gradlew testDebugUnitTest --tests '*StoreAssetsTest' -PstoreAssetsDir=docs/store`
(see `docs/SCREENSHOTS.md`). They are rendered from the real launcher icon and the real composables with demo data.
- `icon-512.png`, 512x512: the launcher icon (teal #0F766E square, white tile, teal disc, pale-yellow centre).
- `feature-graphic-1024x500.png`, 1024x500: teal background, the launcher icon motif, the word "Zonepip",
  the line "One marker per row, column and region." and a real board.
- `screenshots/`, 1080x1920 phone screenshots, in upload order: `1-levels` (Levels grid with Daily on top),
  `2-game` (a board in play), `3-game-hint`, `4-level-cleared` (Daily cleared with the streak), `5-stats`
  (stats and achievements), `6-settings`, `7-how-to-play`.
  Not yet covered: the interactive tutorial and the Pro board themes / Large and Expert packs.

## Content and compliance notes
- Ads: test ad unit IDs only in this build. Declare ads in Play Console once real units are added.
- Advertising ID: stays ON (Google Ads). Declare it under Data safety / App content.
- Data safety: copy the answers from `docs/DATA_SAFETY.md` (analytics and crash diagnostics via Firebase; no accounts; no data sold).
- Character counts: check the title (30) and short description (80) by hand before pasting, as no test enforces them.
  Current: title 7, short description 59.
- Content rating: puzzle, no violence, no user-generated content.
- Privacy policy URL: https://pocket-ledger-postpole.web.app/zonepip/privacy (also `privacy_policy_url` in
  `res/values/app_config.xml`). The page source is `docs/store/privacy/index.html`; the maintainer uploads it
  to Firebase Hosting. Support email: admin@postpole.com.
