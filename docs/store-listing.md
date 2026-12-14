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
- Tap a cell to cycle: a cross (not here), a marker, then clear.
- Long-press to place or clear a marker directly.
- Clashing markers are outlined in red so you can spot mistakes.
- Undo, Restart and Hint are always one tap away.

MADE TO BE FAIR
- Every level can be solved by pure deduction. No guessing.
- Regions use patterns as well as colours, so the board is readable without relying on colour.
- Your progress is saved automatically. Pick up with Continue.

YOUR DATA
- Your data is stored on your device.
- Back up your progress to a file and restore it any time.

ZONEPIP PRO
- One purchase removes all ads. No subscription.
- Restore purchases from Settings.

Settings include sound and haptics switches, light and dark themes, and a How to play guide.

## Category and tags
- Category: Games > Puzzle
- Tags: logic puzzle, brain teaser, deduction, grid puzzle. Make no connectivity claims anywhere.

## Graphics checklist
- App icon 512x512 PNG: teal (#0F766E) square with a white tile, a teal disc and a pale-yellow centre.
  The launcher icon (`res/mipmap-anydpi-v26`) uses the same motif; export a 512px PNG from it.
- Feature graphic 1024x500: teal background, the icon motif on the left, the word "Zonepip" and the
  line "One marker per row, column and region."
- Phone screenshots (min 2, up to 8): Levels grid, a board in play, a board with a hint, a cleared
  level, Settings, How to play.

## Content and compliance notes
- Ads: test ad unit IDs only in this build. Declare ads in Play Console once real units are added.
- Advertising ID: stays ON (Google Ads). Declare it under Data safety / App content.
- Data safety: analytics and crash diagnostics via Firebase; no accounts; no data sold.
- Content rating: puzzle, no violence, no user-generated content.
- Privacy policy URL: replace the template value in `res/values/app_config.xml` before release.
