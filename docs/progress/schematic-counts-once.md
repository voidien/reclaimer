## 2026-12-21: A block the Swarm prints or puts back counts once (`schematic-counts-once`)

Found by reading the code in the known-issues sweep.

- Each block the Nanite Swarm printed from a deployed Create schematic counted as two blocks placed, toward the milestones that ask for blocks placed: once by the place event the print fires, and once more by the print itself. It counts once now, as a block placed by hand or by the Swarm's other ways does.
- A block the Swarm put back in a ghost aboard a vessel (`blockwear/SwarmRefill`) counted twice in the same way, and counts once now.
- A block an addon's listener stops is still not printed or paid for.
- Test: `SchematicPrintGameTests.theSwarmPrintsADeployedBlueprintFromTheBottomUp` reads the count after the first use, and `BlockWearGameTests.theSwarmPutsTwoGhostsInReachBackAUse` after the first block put back.
- A bug fix, so no row.

Not seen in a client: nothing drawn or said changes.
