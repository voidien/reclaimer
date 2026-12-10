## Debug: bad rock_dust data is said at start-up (2026-12-10, `rockdust-startup-log`)
- `registry/DatapackChecks.problems` gains a line for each `rock_dust` entry whose `kind` names no registered dust kind ("rock_dust entry for block X names the dust kind Y in "kind", which does not exist"), so `debug datapack` counts it too.
- New `DatapackChecks.rockDustGaps()`, warned at start-up beside the dangling ids: each block in `#void_reclaimer:asteroid_blocks` (the ores and rich rock with it) that has no `rock_dust` entry, so grinding it gives no dust. Not in `debug datapack`'s count, which stays "ids that name nothing". `docs/design/extension-points.md` says both.
- GameTests (`ExtensionGameTests`): the dangling-id test and `debugDatapackSaysTheIdsTheStartUpCheckFinds` now expect the test pack's five ids (its `honeycomb_block` entry with `void_reclaimer_test:no_such_dust`); new `onlyTheTestPacksGroundBlocksWithNoRockDustAreFound`: the gaps are exactly the test pack's `packed_mud` and `mud_bricks`, none of ours.
- Fault check (in the ship's hold, `--faults`): the entry's kind read as known, the gap check never true, the gaps read from `#rich_rock` alone.
- Closes: n1201d-rockdust-startup-log
- Not seen in a client: a server log line and a chat count.

## Decisions pending (for the owner)
- (Decided alone: tools.) "Blocks that need a drill but have no entry" is read as the blocks that are ground to dust (`#void_reclaimer:asteroid_blocks`), not all of `#needs_drill`: the Dense Core needs a drill but breaks whole, so it needs no entry and would be a false warning.
- (Decided alone: tools.) The gap lines are logged at start-up but kept out of `debug datapack`'s count, whose header says "ids that name nothing".
