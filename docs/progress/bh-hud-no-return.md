## A flying body's black hole row marks its own point of no return (2026-11-14)
Black holes Phase 2, PR 8 (client only): in deep space within a black hole's reach, and not at a Helm, the stack right of the hotbar shows a flying body's own black hole row over the flight readout (`client/hud/BlackHoleHudLine`). Amber "BLACK HOLE: EDGE 340 b, NO RETURN IN 220 b": the distance to the edge and to this body's point of no return, where the pull is as strong as its thrust, sqrt(GM / thrust) (`space/OrbitMath.noReturn`, kept between the edge and the reach). Red past it, "PAST NO RETURN: EDGE 40 b". Where the room is short: "NO RETURN IN 220 b" / "NO RETURN: EDGE 40 b" (from GUI 480), and "HOLE 340 b" on the smallest GUI. Before this a body flying alone had no black hole warning at all; only the pilot's row did.

Seen in the client (`/vrphoto blackhole <out> 24` with `debug still on`): a starter Drone 124 blocks from the middle read "BLACK HOLE: EDGE 100 b, NO RETURN IN 52 b", so its point is 72 blocks, three edge radii: the starting numbers' 12 blocks a second squared is the real starter's thrust. At 69 blocks it read red "PAST NO RETURN: EDGE 45 b"; out of the reach nothing showed.

Tests: `BlackHoleHudLineTest` (the point for a Drone and for twice its thrust, red at the point, never inside the edge nor past the reach, nothing out of the reach or with none near), `OrbitMathTest.aBodyWithTwiceADronesThrustCanGoInToAboutTwoAndATenthEdgeRadii`, `HudShortFormsTest` (both short forms fit 62 px, the middle forms fit from GUI 480), `HudSlotsTest` (one more row in the flying stack still clears everything at GUI 320 x 240). Faults, 6 of 6 caught: the point without its square root, the point allowed inside the edge, red only strictly inside the point, the none-near guard (missed at first: the test gave a reach of 0 too, so it now gives a real reach), a short form too wide, a middle form too wide.

## Known issues
- Not looked at in a client: the smallest GUI's short form (measured by `HudShortFormsTest` only) and the row hiding at a Helm (the same `ClientPilotController.isPiloting` check the pilot's rows use).

## Decisions pending (for the owner)
- **The pilot's row still marks three edge radii for every vessel** (a starter Drone's point), not the vessel's own: the Helm's readout has no thrust over mass, and adding it is a networking change. Default: leave it for its own PR. Alternative: send the vessel's acceleration in the readout and mark its own point.
- **A body's point uses its forward thrust** as its stats give it now (wear and the mass it carries included, the side thrusters left out), from the middle of its box. Default: as built.
- **On the smallest GUI the row shows only the edge distance**, amber or red; the distance to the point shows from GUI 480. Default: as built.

## Ideas for the owner
- `tools/ci_due.py` should match only codec calls (`\.(optional)?[Ff]ieldOf\("`): a method named `fieldOf` made PR 7's merge say a full CI was due (a false positive).
