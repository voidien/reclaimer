## Tests, a check keeps new GameTests out of the root folder and refuses two with the same name (2026-12-04, gametest-placement-check)
- Idea 3, the closing PR of the GameTest split and the top of its stack (lane C; the owner's 12-04 change made the twelve PRs one stack, checked once here with every branch below merged in, then landed back to back, then one full CI).
- **New unit test `GameTestPlacementTest` (in `fastTest`):** it walks `gametest/` and refuses
  - a class at the root that is not in its `HARNESS` list (the 23 harness classes: TestPlayers, TestAreas, Rigs and the rest);
  - a class in a folder that is not an area (a section id read from `tools/mission/sections.json`, or `debug`), or two folders down;
  - two classes with one simple name anywhere under `gametest/`, because test names use only the simple class name and the second's tests would clash with the first's.
  Each message names the area folders to use and points at the gametest skill ("Where a new class goes"); a new harness class joins `HARNESS`. Its pure part (`problems`) is tested on made-up file lists: a GameTests or a Bench or a helper at the root, a folder that is no area, a class two deep, a clash of names, and the harness at the root passing.
- **Seen to fail:** six faults through `tools/fault.py` (light lane), each caught: a harness name dropped from `HARNESS` ("TickReporter.java sits at the root of gametest/ ..."); the clash check loosened to three names; the two-deep check removed; the area check removed; the walk cut to the root alone (`Files.walk(dir, 1)`: "the walk found only 23 files"); the section map's ids not read (every area folder refused). And the two the plan names, put in by hand and taken out again, one fastTest run: a `StrayGameTests` class at the root ("StrayGameTests.java sits at the root of gametest/, which keeps only the harness: move it to its area's folder, gametest/<area>/ ...") and a second `DockingGameTests` in `world/` ("two GameTest classes are named DockingGameTests (ships/DockingGameTests.java, world/DockingGameTests.java) ..."), both with the folder hint; the four checks that share `GameTestSources` failed on the clash as well.
- **Stragglers:** none. No root `*GameTests` was added on `main` since the stack was built (main's new merges change tools only).
- **Docs:** the gametest skill's "Where a new class goes" names the check and `perf/` for benches; `docs/design/structure.md` shows the area folders under `gametest/`; `docs/testing.md` gains one line.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204r-da-gametest-placement-check-1: a unit test rather than a ship.sh check, so the IDE, fastTest, verify and CI all hold it.
- Decided alone, yours to undo: n1204r-da-gametest-placement-check-2: duplicate simple names are refused: with subfolders a clash becomes possible, and the two classes' test names would collide.
- Decided alone, yours to undo: n1204r-da-gametest-placement-check-3: the area folders are read from Mission's section map (plus `debug`), so a new section gives a new folder with no change to the test.
