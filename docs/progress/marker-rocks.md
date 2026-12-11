## UI: the debris rocks' marks onto the marker base (2026-12-11, marker-rocks)

- UI plan step 8, the first of the remaining marker layers moved onto the base (`marker-base`). `client/hud/RockMarkerLayer` is now a `MarkSource` drawn by its own `MarkLayer`, still registered under `rock_markers`, so its frame-cost probe and its hiding keep their name.
- The base grew two small things, both needed for the rocks and later layers:
  - `MarkSource.Mark` takes an outline colour (`outline`, or `NO_OUTLINE`; the old five-argument constructor stays). `MarkLayer` draws a mark that has one with `MarkerShape.drawOutlined`, as the rock layer did.
  - `MarkSource.shown(mc, player)`, true by default. `MarkLayer` asks it every frame, after its own checks (GUI, level, player camera) and before the marks. The rocks hide in an ion storm (`WeatherScramble`), as before. It is checked every frame, not once a tick, so the hiding is as quick as before.
- No change a player sees: the same outlined blob in the same colour, no label, every rock the scanner or a watch drone finds, and still handed to `MarkLabels` with no label.
- Docs: `docs/design/ui.md`, "Marker layers, one base": the outline, `shown`, and the rocks on the base.
- Tests: `RockMarkerLayerTest` (unit; new): every rock becomes an outlined `ROCK` mark in its colour, with no label, in order; a mark made without an outline has none; no rocks means no marks. `HiddenLayersTest` still finds `rock_markers` as a marker layer (`new MarkLayer(`). `MarkLayerTest` passes unchanged.
- Seen to fail: `tools/fault.py`, 2 of 2 caught. The rock mark built without its outline was caught by `eachRockIsAnOutlinedBlobWithNoLabel`. `outlined()` always true was caught by `aMarkMadeWithoutAnOutlineHasNone`.
- Not seen in a client: no change is meant to be seen. A look at the rock marks before and after is planned in this task's batch, with the next layers.
- Known issues: none.
- Ref: `marker-rocks`, after `marker-base`.

## Decisions pending (for the owner)
- (n1211f-da-mark-outline-and-shown) The marker base takes two additions instead of the rock layer keeping its own drawer. The first is a per-mark outline colour (a sixth record field; the five-argument constructor means none). The second is a per-frame `shown` hook on `MarkSource`, so a layer hides at once in a storm, as it did before. Reason: these are the smallest additions that let the rocks, the wreck finder, the relic scanner and the ore prospector use the base with no visible change.
