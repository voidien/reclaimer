## Debug: camcheck freelook-rolled (2026-12-13, `camcheck-freelook-rolled`)
A new `/vrclient camcheck` case for known issue L18, from the camera hunt (the owner's "new camcheck cases").

- `freelook-rolled`: rolled on thrusters by the roll key, then Free Look held while the cursor swings the view sideways, then up, first person, then let go and eased back.
- `CamCheckMath.orbitView`, the view the check expects under the orbit camera's offsets, now swings a rolled view about its own axes (the yaw offset about the body's up, the pitch offset about its right, `FlightAttitude.turn`), so a sideways cursor swings it along the screen; an unrolled view is as before, so `orbit` checks what it did. The game itself still swings about the world's up until `freelook-rolled-axes`: on this branch alone the case warns, which is its point.
- Listed in `docs/debug-commands.md`'s camcheck row.
- Tests: unit test `CamCheckMathTest.aRolledFreeLookSwingsAlongTheScreensOwnAxes`. Seen to fail: `tools/fault.py` with `orbitView`'s rolled branch put back to the world-up sum (the swing's forward off by 30°).
- Client look: in the test client on this branch alone (the game unchanged), `freelook-rolled` WARN as a Drone: angle max 87.7°, mean 40.9°, a one-frame turn of 38.8° (log ~/Projects/reclaimer-audit/solo-1213b/camera/run3-w227.txt); with `freelook-rolled-axes` it passes (run1.txt: 0.274° max).
- Left: the fix is `freelook-rolled-axes`.
