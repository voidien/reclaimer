## The dead-man timeout on a taken Propulsion thruster (2026-11-16)

The owner's answer of 2026-11-16 (the /solo briefing, i100's follow-up): a taken Create Propulsion thruster goes to input 0 when its Helm has not commanded it for a few ticks. It fixes the runaway i100's restart test found: after a restart on the GameTest server the test vessel's blocks stopped ticking from the 300th tick while Sable still moved it, and the thruster the hold had last opened sped it to 200 b/s.

- **How:** each tick it flies, the Helm stamps every thruster it takes with the game time (`PropulsionThrusters.take`; `giveBack` clears it). A thruster stamped more than `DEAD_MAN_TICKS` (5) ago and still `PERIPHERAL` is `lapsed`: it pushes nothing, and when it ticks itself its input goes to 0. It stays on the Helm's list and in `PERIPHERAL`, so a Helm that ticks again flies it on or gives it back as before.
- **Where:** the stamp is a field on the thruster (`mixin/PropulsionDeadManMixin`, the `PropulsionThrusters.Stamped` interface; volatile, not saved, since a thruster that loads is a new block entity, `NORMAL` and unstamped). The push is stopped in the thruster's `sable$physicsTick`, which Sable runs even while nothing aboard ticks, so cutting the input alone would not have been enough: the thrust is recomputed only in the thruster's own tick. A Propulsion multiblock pushes from `ThrusterBlockEntity`'s own physics tick, so `mixin/PropulsionMultiblockDeadManMixin` hooks that too. The `Taken` record and the saved list did not change.
- **Test:** the aero GameTest `PropulsionHoldGameTests.aTakenThrusterStopsWhenItsHelmStopsTicking`. A pilot's W takes the block vessel's two thrusters and opens one. The test then takes the tickers of the Helm and both thrusters away (`LevelChunkInvoker.removeBlockEntityTicker`, new, test-only) while Sable still moves the vessel, and the vessel must stop gaining speed. When the thrusters tick again they must go to 0 while still taken, and when the Helm ticks again with no pilot it must give them back. Fault-checked with `tools/fault.py`, 4 of 4 caught: no cancel in the physics tick (7.96 b/s at the stall, 25.16 forty ticks later), no input reset, no stamp in `take`, and a timeout of 500 ticks.
- **Docs:** `docs/design/ships-and-stations.md` (i100: a new "dead-man timeout" bullet, and its known issue gone); the gametest skill (how to stall a block entity in a test).

## Known issues
- No test flies a Propulsion multiblock, so `PropulsionMultiblockDeadManMixin` has never been seen to fail. A single ion thruster, which is a `ThrusterBlockEntity` too, goes through the parent's hook, which is tested.
- The stamp's `PERIPHERAL` check is not tested either. It keeps a thruster that a computer's detach set back to `NORMAL` free to push on redstone while its Helm is stalled.

## Decisions pending (for the owner)
- **`n1116s-omen-order`: the order of the Omen's work this stretch.** The owner did not pick one ("after 3 hours I'll check on progress and give more time"). Default taken: the dead-man timeout, then the antenna hop, then the Mag Clamp, then i113 and i150.

## Ideas for the owner
- **The same dead-man for our own thrusters.** Ours keep a `force` that is set in their own server tick and pushed in Sable's physics tick, so a vessel whose blocks stop ticking while Sable still moves it would keep pushing at its last force, as the Propulsion one did. A fix of a few lines: push only a force set within the last few ticks.
