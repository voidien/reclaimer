## Debug: debug itemsleep, item sleep's census (2026-12-16, item-sleep-census)
- **Why:** item sleep's plan, PR 2 of 2 (the census count), and the review's idea: the `perf_items` bench removes every ship before it measures, so its gain is for items in open space, while an item within a block of any ship's box neither rests nor sleeps. This counts where a real base's items stand.
- **What changed:** `debug/ItemSleepReadout` and `/void_reclaimer debug itemsleep` (read only): the loose items loaded in the caller's level by state (asleep, still inside the wait, moving, held in a frame, about to sleep) and, for the still ones past the wait that are awake, by what keeps them (near a ship, the tag, not zero-G). `ItemSleep.keptAwakeBy` names the first of the slower facts that keeps an item awake, in the order the sleep reads them; the sleep's own `canSleep` is now `keptAwakeBy(item) == null`, so the readout and the rule cannot drift apart. Listed in `docs/debug-commands.md`.
- Tests: `ItemSleepReadoutTest` (the lines: the total, the states, the kept-awake sum). `ItemSleepReadoutGameTests.eachLooseItemIsCountedByWhereItStandsInItsSleep` (five items: still, waiting then asleep; drifting, moving; held in a frame; a nautilus shell, kept by the tag; weightless in the Overworld, not zero-G; and the counts over the five).
- The GameTest first read each item's state again after letting the held item go and discarding all five, so the held one read wrong and the ship's baseline run failed; it now reads the five states once, before that.
- Seen to fail: faults run by `tools/ship.sh --faults` (the held check dropped, the wait check dropped, the tag reason dropped from `keptAwakeBy`).
- Perf numbers: in PR 1's note (`item-sleep`): the item row 1.0–1.2 ms to 0.41 ms in `perf_items`.
- Not seen in a client: chat lines from a debug command.

## Decisions pending (for the owner)
- (n1216f-da-sleep-census) Decided alone: item sleep's census is a read-only `debug itemsleep` over the caller's level, as the review's idea had it, not a line in `debug tickcost` or a perf scene: it is to be run on a real base, where ships are, and a tool, so decided alone.
