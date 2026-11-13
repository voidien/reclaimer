## The cleared-areas test reads `clearArea` too (the owner's yes of 2026-11-12)
- `GameTestSpotsTest` ("no two GameTests clear the same blocks") scanned only the two `NaniteGameTests` helpers, `inLoadedArea` and `inEntityTickingArea`. The Station and Aeronautics tests, the biggest part of the second suite, clear their ground with `AeronauticsGameTests.clearArea(server, level, pos)`, which empties 10 blocks each way round `pos`, and none of those were looked at. The scan now reads `clearArea` calls as cubes of 10 (the level it names; `space` is deep space, as a call that names none), and skips a helper's own declaration (`static void clearArea(...)`), which it used to count as a call it could not read.
- No clash turned up: the 65 or so `clearArea` spots it can read (one is left out, as before) are all apart. A new fixture test in the file keeps the reading honest (two calls in one test, an `east` step, a test in a batch and a level of its own).
- 5 faults caught: a real clash made between two Station tests of the default batch (`aStationCoreAssemblesItsHullAndNamesIt` moved onto `aStationSetsDownWhereItIsTurned`'s spot), the pattern without `clearArea`, the radius, the level name and the declaration skip. (The first try of the real clash used a pair in different batches, which never run together, and was rightly not caught.)
- `.claude/skills/gametest/SKILL.md` names the three calls.

## Decisions pending (for the owner)
- None.
