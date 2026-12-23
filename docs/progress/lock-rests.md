## 2026-12-23: the RCS lock brings a ship to a full rest (`lock-rests`)
- With the RCS lock on, a ship no longer goes on turning very slowly after a turn, a roll or a strafe. In a play run at the Helm it kept rolling at 0.3 degrees a second, about 18 degrees of tilt a minute.
- The cause: a spin that slow asks the jets for under 5% of their throttle, and the allocator keeps a jet shut below that. What is left is now taken off outright, as the dampener already does with a slow drift, and only what the ship's own jets or gyroscopes could stop. With the lock off a slow spin still goes on.
- A long ship whose jets sit at its corners leaves them shut up to a higher share, so the limit follows the readiest jet: twice what opens it, and never more than the jets could give in a tick. In aim steering, or with a script's command turning the nose, the roll alone comes to rest.
- No numbers, saves or networking changed.
- Tests: `AimControllerTest` (4 new, one through the allocator on hulls up to 17 blocks long), `AeronauticsGameTests.theRcsLockStopsASpinTooSlowForTheJets` and `aSlowSpinGoesOnWithTheRcsLockOff`.
- Reviewer: found the long ship and the aim steering, both fixed here.
- Client look: seen, 2026-12-23 (play run 4). After a roll, a yaw, a pitch and a swing of the mouse at the scene ship's Helm, `debug helm` read a spin of 0.0 on all three axes.
