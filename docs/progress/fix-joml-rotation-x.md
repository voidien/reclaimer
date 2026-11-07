## Fix: two box tests built their tilted stick with JOML's broken rotationX (2026-11-07)
- In JOML 1.10.5 (Minecraft's), `Quaterniond.rotationX` sets z where it should set w: a half turn about a tilted axis, not a turn about X (checked in jshell: `rotationX(-45°)` gives x -0.383, y 0, z 0.924, w 0). `BodyBoxesTest.aGapOnlyACrossOfTwoEdgesShows` and its twin in `BodyBoxesResolveTest` used it for a stick "tilted 45°", so they checked a different stick from the one they described. Both now use `rotateX`, which is right, and still pass: the gap really is along the cross of the two sticks, as the comment says.
- New `QuaterniondRotationXTest`: one test fails once Minecraft's JOML is fixed (then the guard can go), the other fails if any code under `src/` builds a `new Quaterniond()` with `.rotationX(`. The main code never used it.
- The known issue in `docs/progress/ui-prograde.md` is marked fixed.
- Fault caught: the guard test with one box test put back to `rotationX`.
