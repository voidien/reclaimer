## Block wear: a torch or door half that falls with its block aboard a vessel leaves a ghost (2026-12-17)

Known issue L170 (its first part): a block that pops off when its support breaks aboard a vessel (a torch, a lamp, a door's other half) left no ghost, so after wear, a crash, a debris rock or a black hole's tides the hull's ghosts and the repair Swarm put back the broken block but not what fell with it.

- `blockwear/Ghosts.breakLeaving`: before the break, the six neighbours of the same vessel that would leave a ghost are noted; after it, each that is now air and could not stand there any more (`canSurvive`) leaves its own ghost, newest after the broken block's. A neighbour gone for another reason (split off to a vessel of its own) leaves none. All five break paths go through here. The ghost format is unchanged.
- GameTest `BlockWearGameTests.aTorchThatFallsWithItsBlockAboardAVesselLeavesItsGhost`: glass with a wall torch on it, broken by a crash, leaves the glass's ghost and the torch's and no other; the fault caught (`tools/ship.sh --faults`).
- Known issue L170 narrowed (`status: narrowing`): the portal, the Sable split and `Ghosts.of`'s reads stay.
- Decided alone: Running page row `n1217n-da-ghost-popped`: the Swarm now also spends items on what fell (a torch, a door half), which is what a ghost is for; more ghosts count toward `blockWear.mostGhosts`.

Tests: `BlockWearGameTests.aTorchThatFallsWithItsBlockAboardAVesselLeavesItsGhost` (new).

Not seen in a client: no player text changed.

## Decisions pending
- None.
