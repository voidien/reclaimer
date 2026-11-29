## Black holes Phase 5: a measurement for the catch-up's wake, a teleport shows in a vessel's pose at once (2026-11-29)
- **What changed:** test only. The catch-up's second design left one thing unknown that its wake depends on: when the wake teleports a vessel during the server tick, after the levels have ticked, does the vessel's `logicalPose` show the new place at once, or only from the next tick? The edge's chord check (`BlackHoleShips`) and the crash's last places (`ShipCrash`) read that pose, so the wake's hooks (`moved`, `forget`) are written one way or the other.
- **Measured:** at once. "teleported 8 b: 0.000 b off the new place at once (the pose shows it in the same tick), 0.000 b off a tick later" (`PoseTimingGameTests.aTeleportedDecksPoseShowsItsNewPlaceAtOnce`, main, batch `pose_timing`). The test asserts both, so an update of Sable that changes it fails there.
- **Fault check (`tools/fault.py`):** the teleport taken out: "a tick after a teleport, the deck's pose is not at its new place: teleported 8 b: 8.000 b off".

## Decisions pending (for the owner)
- None.
