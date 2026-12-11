## UI redo: the prograde marks on the marker base (2026-12-11, marker-prograde)

- UI redo: the prograde and retrograde marks move onto the one marker base (`docs/design/ui.md`, "Marker layers"). `client/hud/ProgradeLayer` is now a `MarkSource` drawn by a `MarkLayer`, as the black hole marks are. Its layer id `void_reclaimer:prograde` (so its frame-cost probe and `hud.hiddenLayers` entry), its registration over the crosshair and `way()` (the pilot rows' too) are unchanged; it had no key and no `ClientResets` entry.
- The base learned three things the prograde mark needs, each a default that leaves every other layer as it was: `MarkSource.frame` (a mark's look this frame, seen from the eyes: prograde turns to retrograde at the opposite point while the way is behind the camera, from the ship's pose at this frame's partial tick), `Mark.edgeColour` (dim cyan while pinned at the screen's edge; a mark's own colour by default) and `MarkSource.apart` (false: drawn where it points, kept out of the HUD's pieces by `HudKeepOut.clear` only, not moved off other marks, no spot taken, nothing handed to the label placer, as before).
- `MarkerShape` takes shapes of any odd size: `PROGRADE` and `RETROGRADE` (11 px, `FLIGHT_SIZE`) moved there from `ProgradeLayer`, and the docking target (`DockingLayer.TARGET`) is a `MarkerShape` too, drawn by `MarkerShape.draw` instead of `ProgradeLayer.draw` (gone). Neither is in `MarkerShape.KINDS`, the 5 px marks of things.
- No change a player should see: same shapes, colours, margins and keep-out. Two edge cases differ by a frame or a tick: the base hides the layer with no player camera entity (before: no local player), and the mark's presence is worked out once a tick (its way and flip still every frame).
- Tests: `ProgradeLayerTest` (5 tests: shapes, the way and flip, colours on screen and at the edge, when it shows, not apart); `DockingLayerTest`'s target test reads the shape's rows.
- Seen to fail (`tools/fault.py`, through `tools/light.sh`): 6 of 6 caught: no flip to retrograde, no opposite point, no dimming at the edge, the debug screen and the 0.1 b/s floor ignored, the mark moved apart.
- Client look: (2026-12-11, w79, `scene ship`, `debug sit`, W held 3 s, 6.9 b/s) the prograde mark drawn by the base over the crosshair, the cyan ring with its dot and three fins, 11 px, as before; the pilot rows beside it unchanged. The retrograde mark and the dim mark at the screen's edge were not reached in this run (S and a mouse turn did not turn the way behind the camera); `ProgradeLayerTest` holds both.
- Known issues: none.
- Ref: `marker-prograde`.

## Decisions pending (for the owner)
- None.
