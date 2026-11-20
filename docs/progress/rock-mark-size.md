## A bigger debris rock mark on the HUD (2026-11-19)

The approved idea `n1119j-rock-mark-size` (the owner, 2026-11-19, the ideas page): the Storm Scanner's and the watch drone's rock mark was a three-pixel dot in light orange, hard to find at GUI scale 2 on the screen's edge among the stars.

- `client/hud/MarkerShape`: a new shape, `BLOB` (the full five pixels, corners cut), is now `ROCK`, and `drawOutlined` draws a shape inside a one-pixel ring (the shape a pixel off each way in `OUTLINE`, an opaque near-black, then the shape). Every kind still has a shape of its own.
- `RockMarkerLayer` and `DebugMarkers` (so `/vrphoto markers` shows the real look) draw the rock mark outlined.
- Test: `MarkerShapeTest.aRockMarkIsTheFullFivePixels` (the middle row and column five pixels, the outline opaque).
- Seen to fail: 2 of 2 faults caught, by hand through the `fastTest` filter: the rock mark back to the dot, the outline see-through.
- Client look: `quick.sh hud rockmark markers` (the debug markers at all eight GUI sizes), on main a94b0168b plus this branch: each rock mark is 21 orange pixels at GUI scale 1 (the 5 x 5 blob less its corners) and 84 at 2, a round mark with a dark ring that reads at once against black space and against the station deck, in view and pinned to the edge.
- Docs: `docs/design/ui.md` ("Marker shapes"); `docs/approved-ideas.md` drops the row.
