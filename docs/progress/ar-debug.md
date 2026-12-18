## Debug: `/vrclient ar` and `ar pick`, and a display GameTest rig (2026-12-17, ar-debug)

The display scene API's planned debug PR (`docs/design/ui.md`, "Display scene API" and the Mk II AR plan: "`ar-debug` (`/vrclient ar` and a GameTest helper)").

- `/vrclient ar` (`client/debug/ArCheck`, text from `marks/display/DisplayReadout`, pure): what this client holds of the `world` display, a line a computer (layers, objects and triangles against `cc.arGroups`, `cc.arShapes`, `cc.arTriangles`, ticks since its last change) and a line a layer (frame, place, shown, objects by kind, how many `interact`); then the `hud` display's panels against `cc.hudLines` and `cc.hudGauges`. `ArClientScenes` now keeps each computer's last change's game time.
- `/vrclient ar pick`: the nearest world object on the look, interactive or not and behind a block or not (`ArPicker.probe`, the picker's own scan with its filters off), whether it takes look and click events or why not; then what the picker looks at and last sent. A check of display events no longer needs a logging CC program.
- `gametest/cc/DisplayRigs`: one call sets up a player in deep space whose core carries a Link (Mk II by default) with its display changes recorded; `Rig.assertClientHolds(helper, computer)` rebuilds the client's copy from what was sent and fails, printing both readouts, when it differs from the server's scene; `Rig.end()` tidies up. Used by three `CCDisplayGameTests` (the first world test, the look-and-click test, the keepWorld test), which now also check the client's copy.
- Tests: `DisplayReadoutTest` (6 faults, all caught); the rig's check faulted twice in `ArMirror` (a layer change keeping the old frame, a clear the client ignores).
- Docs: `docs/debug-commands.md` (the new row).

Client look: in the test client at `scene perf_display`, `/vrclient ar` gave "world: 1 computer, 1 layer, 52 objects", "#-1215: layers 1/64, objects 52/256, triangles 8184/8192, changed 136 ticks ago", the layer line "(box 10, sphere 42), 0 interact" and "hud: nothing held"; `/vrclient ar pick` named the sphere looked at ("perf/s24 (sphere) at 9.49 blocks, interact no") and "no events: it was put without interact = true"; the chat lines wrap and read cleanly over the scene.

## Decisions pending (for the owner)
- (n1217m-da-ar-debug-limits) Decided alone: the readout's limits are this game's config (the server's in singleplayer, the client's own file on a server), not sent by the server: no payload change for a debug readout.
- (n1217m-da-ar-debug-scope) Decided alone: the readout covers the `world` and `hud` displays the client holds; projectors (their scene is in the block's update) and monitors (Lua only) are left out.
- (n1217m-da-ar-debug-rig) Decided alone: the GameTest helper is a rig of the shared set-up plus a client-copy check, not a rewrite of every display test: three tests use it now, others can move as they are touched.
