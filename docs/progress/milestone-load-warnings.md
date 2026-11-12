## Milestones: a warning at server start for a `milestone_reached` that cannot work (idea i075, second half, 2026-11-12)

The owner's yes to idea i075. A datapack's `milestone_reached` naming a milestone that does not exist (a typo) could never be
met, so the milestone behind it and every recipe it gates stayed locked with nothing said. `replicator.MilestoneChecks` now reads
every milestone as the server starts and warns once in the log for each `milestone_reached` that names an unknown milestone,
its own milestone, or one ordered after the milestone asking. It only logs: nothing is refused or changed, and saves load as before.

Tests: `ReplicatorLogicTest.aMilestoneThatWaitsForAnUnknownOrLaterOneIsReported` and `theBuiltInMilestonesWaitOnlyForEarlierOnes`
(unit; they boot the game, so `./gradlew test`, not `fastTest`). Fault check, caught: an unknown milestone read as the first one ("24 tests completed, 1 failed", the unknown-or-later test).

Not seen in a running server's log with a broken datapack: the listener itself (`ServerStartedEvent`) is two lines and has no test.

Riding along (idea i014, docs only): the `gametest` skill now says that a test for what Create carries uses a real pipe or funnel.
It went into the skill, not `CLAUDE.md`, by the "Where text goes" rule (how-to lives in a skill).

## Ideas for the owner
- **`MilestoneChecks` is a start on idea i104** (a datapack check at server start): the same listener could resolve the other ids a
  datapack entry points to (a recipe's milestone and category, a chassis's size class, a relic's schematic) and warn the same way.
- **A failing fold of two branches onto one test class:** `ReplicatorLogicTest` is the catch-all for milestone unit tests and boots
  the game; a small `MilestoneChecksTest` beside it would need the same `fastTest` exclusion. Left in the one class for now.
