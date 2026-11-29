# bh5-resume-mismatch-count: a ship that wakes away from its row is counted (black holes Phase 5, PR 12)

Black holes Phase 5 (`docs/design/plans.md`, "Phase 5 plan"), a no-answer PR: a tuning and tracing aid, nothing new saved.

- `ship/motion/ShipSpeeds`: `missed(ship, distance)` counts a ship that came back further than `SAME_PLACE` (0.5 blocks) from where its speeds were taken, and keeps the last `RECENT_MISSES` (5) ships, the latest first and each once; `misses()`, `recentMisses()`, and `distance(speeds, x, y, z)`. The count lives while the level is loaded and is never saved (`save()` is unchanged).
- `ship/motion/ShipResume.arrive`: such a ship keeps Sable's 90% as before, and now is counted and logged once ("Ship ... woke N blocks from where its speeds were taken, so it keeps the speed Sable woke it with"). `wakesAway(level)` and `lastWakesAway(level)` read it.
- `debug orbit` (`debug/OrbitReadout.wakesAway`): a last line, "Wakes away from their rows since this level loaded: none", or the count and the last five ships (by name, or the start of the id) with how far off each woke.
- Known issues: `ship-resume-wake-away` (the silent 90% at such a wake, now traced but not fixed) and `ship-resume-row-cap` (a long-unloaded station's row evicted by the 4,096-row cap, and then waking at 90% with no trace). `docs/known-issues.md` rebuilt.
- `docs/debug-commands.md`: the `debug orbit` row.

## Tests

- Unit: `ShipSpeedsTest.wakesAwayAreCountedAndTheLastFewKept` (counted once a wake; the last five kept, latest first; a ship that misses again moves to the front and is listed once; not saved; the distance).
- GameTest: `BlackHoleGameTests.debugOrbitReadsTheRealBlackHoleNearest` now also asserts the wake-away line is `debug orbit`'s last.
- A GameTest of a real wake away (the plan's "a ship moved 2 blocks while unloaded counts once") is not built: moving an unloaded ship needs a hook into the level's saved rows that no test has, and adding one for a test was not worth it here (decided alone: tools and tests). The count's rule is the unit test's; the wiring in `arrive` is one call.
- Faults (`tools/fault.py`), 4 of 4 caught: the count not raised (`misses++` gone: "a wake away was not counted once"); a ship that misses again not taken out first ("a ship that missed twice is listed twice"); the oldest kept and the latest dropped past five (`removeLast` to `removeFirst`: "the latest is not first"); the readout's line left out (`debugOrbitReadsTheRealBlackHoleNearest`: "no line for wakes away from their rows").
- Not seen in a client: a debug line only.

## Decisions pending (for the owner)

- None.
