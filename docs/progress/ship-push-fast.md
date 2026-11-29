## ship-push-fast: test only: a ship just under a tick's push still pushes a body held in the world aside (2026-11-29)
The known-issues sweep (the owner, 2026-11-28), test only, decided alone (row `n1129c-da-ship-push-fast`). Known issue L42 said a ship moving into a body held in the world's frame was tested at 2 blocks a second only, and that faster than a tick's push (`BodyBoxes.MOST_PUSH`, 0.25 a tick, 5 blocks a second) it was not tested.

- **Test.** `HeldWorldGameTests.aShipNearlyAtTheMostPushStillPushesABodyHeldInTheWorldAside`: the scene of `aShipThatMovesIntoABodyHeldInTheWorldPushesItAside` (a pig held on a stone wall's face in the world's frame, a one-block ship moving along the wall into it) with the ship at 4.5 blocks a second for 11 ticks, at (494_000, 230, 15_000) in batch `held_world_ship`. Both tests now share one helper, `shipMovesIntoTheHeldPig(helper, pos, speed, ticks)`; the 2 blocks a second test is unchanged.
- **Measured, not kept.** Two probes of the same scene ran once: at 8 blocks a second the pig was pushed aside too; at 12 (0.6 a tick) the ship ended 0.47 of a block into the pig and the pig 0.24 into the wall it began on. With the push cut to 0.15 a tick (the second fault below) the 4.5 test did the same, the pig 0.38 into the wall. So a ship moving further in a tick than one push makes up can still go into a held body and push it into the world's blocks; what moves the pig into the wall is not found (`pushFromWorld` refuses a push deeper into the frame's own blocks). L42 says so now, and stays open.
- Nothing the game does changed.

Faults caught: 2 of 2: `Holds.worldNear` giving no ships for the world's frame (the ship went into the pig, which stayed where it began); `BodyBoxes.MOST_PUSH` 0.25 cut to 0.15 (the ship went into the pig, the pig into the wall). The second is one the 2 blocks a second test can't see: 0.1 a tick is under either cap.

## Decisions pending (for the owner)
- None.
