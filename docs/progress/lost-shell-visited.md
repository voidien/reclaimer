## A shell lost on Earth ends its item job and keeps the way home visited (2026-11-15, tests only)
- Closes the known issue left by "Fix: losing a shell no longer writes over what its wake wrote": "No GameTest drives a lost shell's wake across two dimensions with an item-paid job queued; the existing lost-shell tests cover that the jobs still end."
- `LinkSwapGameTests.aShellLostOnEarthEndsItsItemJobAndKeepsTheWayHomeVisited` (main suite, at 82,100 / 0; its shell on Ruined Earth at 8.5, 220, 8.5): a player links to a Drone shell on Earth, with only Earth on the Replicator's visited list, and queues a job paid for in items (the test pack's `items_too`: 3 iron, a plank and 5 metallic). The shell is killed. The mind wakes home in deep space, the job has ended, its 3 iron are in the shell's wreck (or its outbox), and the visited list holds both deep space and Earth: the dimension the wake moved into was not written over by the data from before the move.
- **Seen to fail** (`tools/fault.py`, 2 of 2 caught): the job's end reading the visited list from before the wake (`ReplicatorLogic.endJobs` with `then.dimensionsVisited()`): "the visited list after the wake is [void_reclaimer:ruined_earth]"; the wake not settling the queue (`Links.wake` without `Replicator.settle(player, queued)`): "the lost shell's item job is still queued".
- The test counts the job's iron in the wreck's own items only: `ItemCensus.of(BodySnapshot.of(wreck))` counted 6 of the 3, as a wreck keeps its body's parts and pending items as its look and `Wrecks.make` copies them into its items too. No dupe: the items are counted twice, not made twice.
- HANDOFF.md: the full CI on fda601a58 (green in 1024 s, straight after helm-restart-hold, a restart-test change), and the count after it set back to 1 (cc-the-count).
- Docs: `docs/design/plans.md`, "Main body destroyed", "What stays", names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- `ItemCensus` counts a wreck's items twice: a wreck keeps its body's parts and pending items as its look, and `Wrecks.make` copies them into its items as well, so a census of `BodySnapshot.of(wreck)` sees each of them twice. A count of a wreck's items (a debug readout, a future check) would read high; worth a look before anything relies on it.
