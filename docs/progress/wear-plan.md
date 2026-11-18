## 2026-11-17: a plan for block wear and repair (build order step 7)
A docs-only PR: `docs/design/plans.md`, "Block wear and repair", nine PRs from the owner's "Wear" answers of 2026-11-05, after a survey of the code. Today nothing wears: a crash, a debris rock or a body breaks a block outright or leaves it whole; the only wear is a body section's.
- The data: a block-state property `void_reclaimer:wear` (whole, worn, damaged, failing) on our hull and ship blocks, since Sable moves a ship's blocks with their states; ghosts for other blocks broken aboard a vessel, kept by vessel; one call and a cancellable event for every cause.
- The order: the stage and its event, crashes, debris and Earth's weather, the cracks, the Swarm's repair, ghosts, a repair drone, CC and the holo-display, then G-force (which needs a per-ship reading with spin first).
- Not seen in a client: docs only.

## Decisions pending (for the owner)
Each is a row on the Running page (`n1117w-*`), with the plan built on the first option:
- Where wear is kept: in the block's state (recommended), a map by position, or a block entity on every hull block.
- Which blocks wear: the hull plating and the other ship blocks (recommended), or the plating alone.
- A blueprint saves blocks whole (recommended), or keeps their wear.
- What a stage costs: a fifth of the block's recipe and one plate (recommended), or the recipe share alone.
- A repair drone's reach: `helper.homeRange` of its pad, 128 blocks (recommended), the pad's 8, or only its own vessel.
- "Stations as well as ships": any block that wears, anywhere, left safe because every cause needs a player near or a moving vessel (recommended), or vessels only.
- G-force wear last, after a per-ship reading that counts spin (recommended), or left out.
- Failing machines on a page of their own later (recommended), or in this plan now.

## Ideas for the owner
- (n1117j-ci-due-payload) **`tools/ci_due.py` reads a network payload's `CompoundTag` as saved data.** On `far-fabricator-view` it said "Full CI: due now" for the S2C update tag a far screen is sent (`network/`, the menu, the debug screen), which is never saved. It also leaves the merge counter alone on a "due now", so a false hit both asks for a CI that isn't owed and undercounts by one. It could skip `network/` and `client/` files for the NBT words, and count a merge whether or not it is due. Worth it because each false "due now" costs a person a check, or a 21-minute CI.
