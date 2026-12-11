## Black holes: the Orbital Computer's burn mark (2026-12-11, orbit-burn)

- The Orbital Computer, PR (5) (docs/design/plans.md, "The Orbital Computer"; the owner's answer `n1211b-orb-help`, "a hint, a mark where to point and the burn time"): a new marker layer, `void_reclaimer:orbit_burn` (`client/hud/OrbitBurnLayer`, on the marker base `MarkLayer`), puts a cyan mark on the screen, or at its edge, the way to point the thrust to make the orbit a circle (`OrbitPlot.Burn.change`), labelled "BURN 2.1 b/s, 3 s": the speed to add and how long a burn at the body's thrust takes, rounded up ("BURN 2.1 b/s" with no thrust to time it). Shown while the Orbital Computer reads an orbit (`ClientOrbit`) that is not a circle already (under 0.05 b/s to add, no mark). Its shape is new, `MarkerShape.BURN`, a hollow diamond round a dot.
- HUD Settings lists it, "Burn mark" (`HudPieces`); the marks' hiding on the death screen covers it (`HiddenLayers.MARKS`); `hud.hiddenLayers`'s comment names `orbit_burn`.
- Body only: a ship's burn hint (the speed to add and the mark, no time, `n1211b-orbq-ship-burn`) waits on PR (2)'s server word.
- Tests: `OrbitBurnLayerTest` (new, 2); `MarkerShapeTest`, `HiddenLayersTest` and `HudPiecesTest` cover the new shape and layer.
- Seen to fail: `tools/fault.py`, 3 of 3 caught: a mark on an orbit that is a circle already, the burn's seconds rounded rather than up, a time given with no thrust to time it.
- Client look: the test client at 1280 x 720, round the orbit scene's small hole with the upgraded Gravimeter: a cyan diamond with "BURN 10.6 b/s, 2 s" across the line to the hole while held still, and "BURN 1.7 b/s, 1 s" at the screen's right edge, away from the hole, on an orbit whose burn is OUT, clamped to the edge as the other marks are; its seconds match the panel's row (the panel's rule, `OrbitalComputerLines.burnSeconds`, after the client showed "3 s" beside "4 s").
- Known issues: none new.
- Ref: `orbit-burn`.

## Decisions pending (for the owner)
- n1211w-da-orbit-burn-mark: the burn hint is a cyan hollow diamond round a dot, on the screen or at its edge the way to point, labelled "BURN 2.1 b/s, 3 s" (the time rounded up), listed in HUD Settings as "Burn mark". (Decided alone: wording and screen layout.)
