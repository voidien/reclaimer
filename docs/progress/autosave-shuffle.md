## Tests: autosave-shuffle, the shuffle seed moves the GameTest server's first autosave (2026-12-18, autosave-shuffle)

- With `-PgametestShuffle=SEED` (`tools/gametest.sh --shuffle SEED`, the full CI's main suite) the GameTest server's first autosave comes at a server tick from 1 to 6,000 that the seed gives, not at vanilla's 6,000; every later one keeps vanilla's 6,000-tick gap after it, so over runs a save meets every phase of the cycle and a different test is mid-tick when it comes. Speeds finding save-in-tick bugs such as the Sable save gap behind the red CI of 2026-12-01.
- `GameTestShuffle.firstAutosave(seed)` (none with no seed), `mixin/GameTestAutosaveMixin` (on `GameTestServer.initServer`, so only the GameTest server runs it) and `mixin/MinecraftServerAutosaveAccessor` (a setter for `ticksUntilAutosave`). The log says it: `VR_AUTOSAVE seed N: first autosave at server tick T, then every 6000 ticks`.
- Without a seed nothing changes: vanilla's tick 6,000 stays (a branch's own checks, the Aeronautics suite and the restart tests run with none).
- Docs: the `--shuffle` row of `docs/debug-commands.md`, `docs/testing.md` (the shuffled CI paragraph); the backlog line is gone.

Tests: `GameTestShuffleTest` (two new: same tick for the same seed, in 1..6,000, spread over the gap, none with no seed; the earliest and latest over 60,000 seeds are 1 and 6,000). Faults 6 of 6 caught (`tools/fault.py`, unit). Restart batches of both suites run before shipping (a harness change).
Not seen in a client: test-only, no player text.
Old wording: none.
Closes: n1201h-autosave-shuffle

## Decisions pending (for the owner)
- n1218-autosave-range: the first autosave falls on a tick from 1 to 6,000, uniform by the seed (`new Random(seed)`), later ones keep vanilla's gap; the full gap so every phase of the save cycle is reached over runs.
- n1218-autosave-same-seed: the batch-order seed drives the autosave too, no separate flag or seed; one seed replays both the order and the save ticks of a red run.
- n1218-autosave-no-gametest: no GameTest checks the moved tick (the unit test is the check, the `VR_AUTOSAVE` log line shows the mixin applied); a GameTest of the countdown would break under `--tick-rate` and `/vr debug time`, which change the autosave gap.
