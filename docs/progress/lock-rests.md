## 2026-12-23: the RCS lock brings a ship to a full rest (`lock-rests`)
- With the RCS lock on, a ship no longer goes on turning very slowly after a turn, a roll or a strafe. In a play run at the Helm it kept rolling at 0.3 degrees a second, about 18 degrees of tilt a minute.
- The cause: a spin that slow asks the jets for under 5% of their throttle, and the allocator keeps a jet shut below that. What is left is now taken off outright, as the dampener already does with a slow drift, and only what the ship's own jets or gyroscopes could stop. With the lock off a slow spin still goes on.
- No numbers, saves or networking changed.
- Tests: `AimControllerTest` (2 new), `AeronauticsGameTests.theRcsLockStopsASpinTooSlowForTheJets` and `aSlowSpinGoesOnWithTheRcsLockOff`.
