## Black holes Phase 5: the orbit catch-up's hooks (2026-11-29)
- **What changed:** the hooks the catch-up's wake will call, with no change to live play. Nothing calls them yet but the tests.
  - **`BlackHoleShips.takeNow(ship, hole)`:** takes a vessel into a black hole now, as a live crossing does. An addon is asked first (`ShipCrossedBlackHoleEvent`, through `ShipEvents.ask`, so a listener that throws counts as no answer and cannot stop the catch-up for the vessels after it), and a spared vessel is left as it is. It returns whether the vessel was taken. The event's javadoc and `extension-points.md` now say a vessel that crossed while unloaded is asked as it wakes, away from the edge.
  - **`BlackHoleShips.moved(id, to)`:** a vessel moved on purpose (by the catch-up or a jump) has its last place set to where it was put. The edge's next look draws its path from there, so a deliberate move across a chord of the edge is not a crossing. It must be called in the tick of the move, after the move shows in the pose, and before the edge's look at `ServerTickEvent.Post` HIGH.
  - **`ShipCrash.forget(id)`:** the crash check forgets a vessel's last motion, so a speed set on purpose is not read as a hit. It reads the vessel again from the next tick. It must be called in the tick the change shows, before the check's look at `ServerTickEvent.Post`.
  - **`BlackHoleTides.tear` split in three:**
    - `line(level, ship, hole, pose)` gives the vessel's blocks in the band, were it posed at `pose`, nearest first;
    - `spend(..., drop)` breaks what the band owes them;
    - `tearOne(..., drop)` asks addons and breaks one block.
    
    The live look calls `line` at the vessel's own pose and `spend` with drops, as before. The catch-up will tear with no drops (n1129k-wake-loot: torn loot is lost to the black hole, ghosts left). **Known limit, for the wake PR:** with no drops the block itself drops nothing, but a chest's contents still spill as its removal empties it, and blocks standing on it (a torch) still pop off as items. The javadoc says so; the wake must stop those too.
  - `ShipG.reset`'s doc now covers deliberate moves.
  - The test listener spares every test vessel whose name starts `vr_test_edge_spared`, not only that one name.
- **Tests (GameTests):**
  - `takeNowTakesAVesselAsACrossingDoes`: three edges out, `takeNow` takes the vessel, a body and a pig held aboard, the diamonds in its chest (none fall) and its Backup Core's list entry, and the event is posted.
  - `takeNowLeavesAVesselAnAddonSpares`: a cancelled crossing keeps the vessel and its held body.
  - `aVesselMovedOnPurposeAcrossTheEdgeIsNotTaken`: a 30-block chord as deep inside the edge as the skipping test's, above the middle and seven blocks to +z of it, with `moved()`; the skipping test is its control. (Its first version lay below the middle, on the loose-thing test's chord; the review found it.)
  - `aLookAtAnotherPoseTearsWhereThatPoseWouldAndCanDropNothing`: `line` at a pose inside the band lines up the beam's -x blocks first, though the beam itself is far out; `spend` with no drops breaks the two nearest that 2.5 tears pay for, leaves 0.5 owed and drops nothing.
  - `aSpeedSetOnPurposeIsNotReadAsAHit`: two decks set going at 30 in one tick; the crash check traces the change for the one it was not told of, and not for the one it forgot.
  - The tides, edge and crash classes stay green: `BlackHoleShipGameTests`, `BlackHoleTidesGameTests` and the new crash test, 14 of 14. The crash test also measured that a speed set by `ShipSpeed.set` shows in the crash check in the same tick, so `forget()` in that tick is enough.
- **Fault checks (`tools/fault.py`):** 5 of 5 caught, each by a readable failure:
  - `takeNow` with no event: "takeNow took a vessel an addon spared", and "no event told of the vessel takeNow took";
  - `line` at the live pose: "only 0 of the beam's blocks are in the band at the pose";
  - `moved` doing nothing: "a vessel moved on purpose across a chord of the edge was taken";
  - `forget` doing nothing: "the crash check read a speed set on purpose as a change: [0:30.0]";
  - `spend` dropping whatever it is told: "a tear with no drops dropped the torn blocks".
- **Review (reviewer agent):** the live look is unchanged, step by step. Fixed from the review: the moved test's spot, the drop wording, the event contracts, the timing rules for `moved()` and `forget()`, the takeNow test's cleanup of its vessel and pig on a failure, the crash test's window (ticks before the set no longer count), and `takeNow`'s guarded event with the level from the ship.
- **Pose timing:** measured by `PoseTimingGameTests` (bh5-pose-timing-test): a teleport shows in `logicalPose` in the same tick, so `moved()` is called right after the move.

## Decisions pending (for the owner)
- None: hooks only, no rule of play changes.
