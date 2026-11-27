## shuffled-batch-order: a tool that runs the GameTests in a seeded, shuffled batch order (2026-11-27)

The owner's answer on row `n1127e-shuffled-batch-order` of the Running Decisions page ("Build it: a seeded shuffle, run by hand"). Vanilla keeps a run's batches in a hash map, so their order depends only on their names; a test that leaves something behind for a later batch shows only when a new batch name happens to reorder the suite, as one did on 2026-11-27 (the turtle test's spilt dust).

- `tools/gametest.sh --shuffle SEED main|aero [filter]` (`--shuffle new` picks a seed; `VR_SHUFFLE`; `-PgametestShuffle=SEED` on both Gradle tasks). The seed is printed with the result and logged (`VR_SHUFFLE seed N: ... first [...]`).
- `gametest/GameTestShuffle` (pure: sorted by name, then shuffled by the seed, so the same seed gives the same order while the set of batches is the same) and `mixin/GameTestShuffleMixin` (the return of vanilla's `GameTestBatchFactory.fromTestFunction`, checked against the 1.21.1 jar with `javap`). Without the property nothing changes.
- Run by hand, as the owner chose: no branch check and not the full CI.
- Tests: `GameTestShuffleTest` (three).
- Docs: `docs/debug-commands.md`, the `gametest` skill.

Faults caught: 2 of 2 (the sort by name dropped: "the same seed gave another order for the same batches"; the seed ignored: "expected: not equal but was: <[batch_39:0, batch_31:0, ..." in `anotherSeedGivesAnotherOrderAndNeitherIsTheSortedOne`). The mixin itself is held by no test: it was seen run.

Seen run: `tools/gametest.sh --shuffle 7 main Jump` twice logged "VR_SHUFFLE seed 7: 9 batches, first [mag_boots:0, held_jump_nudge:0, held_knock:0, defaultBatch:0, black_hole_pull:0]" both times, and the runner's "Running test batch" lines came in that order; seed 8 gave "first [held_walk:0, jump_check:0, held_knock:0, black_hole_pull:0, held_jump_nudge:0]". All 25 tests passed each time; a run without the option logged no `VR_SHUFFLE` line. The line is logged twice a run (vanilla makes its batches twice), with the same order.

Known issues: none new.
