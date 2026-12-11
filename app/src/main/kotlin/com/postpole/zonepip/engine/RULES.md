# Zonepip rules (spec)

The board is an N x N grid divided into exactly N regions. Every cell belongs to
exactly one region, and every region is a single connected group of cells
(edge-adjacent).

Place markers so that:
1. Every row holds exactly one marker.
2. Every column holds exactly one marker.
3. Every region holds exactly one marker.
4. No two markers touch, including diagonally.

A level is playable only if it has exactly one solution.

Player actions on a cell: place a marker, mark it with a "not here" note, or clear it.
Notes never affect solution checking. Undo reverts the last action; restart clears
the board and the history.

## Text level format

```
zonepip 1
size 5
ADDDD
DDBDD
DDDDC
DDDEE
DEEEE
```

Line 1 is the header `zonepip 1`, line 2 is `size N`, then N rows of N region
letters (`A` is region 0, `B` is region 1, and so on; N is at most 26). Blank lines
and lines starting with `#` are ignored.

## Generator and catalog

`LevelGenerator.generate(difficulty, seed)` is deterministic: a random solution is planted, regions
are grown around it, and the map is repaired until the solver finds exactly one solution. Bands
(`Difficulty`) combine grid size with deduction depth from `DeductionRater` (1 single, 2 confinement,
3 pairs, 4 needs a guess): Easy 5-6 (depth 1-2), Medium 7-8 (depth 2-3), Hard 9-10 (depth 3-4).
`Catalog` holds three hand-made tutorials and addresses generated level `n` as `<difficulty>-<n>`
(seed `n`). `GeneratorTest.goldenGeneratedLevels` freezes sample output.
