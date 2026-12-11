## UI: the Wreck Finder's marks onto the marker base (2026-12-11, marker-wreck-finder)

- UI plan step 8, the second remaining marker layer on the base. `client/hud/WreckFinderLayer` is now a `MarkSource` drawn by its own `MarkLayer`, still registered under `wreck_finder`. Its hiding is the base's per-frame `shown`: a Wreck Finder fitted, marks heard within 60 ticks, and no ion storm. Its marks come from `MarkLayer.nearestFirst` (`marksOf`).
- No change a player sees: the same triangle, the same three colours (wreck, shell, home body), and the nearest 4 labelled with their kind and distance.
- Docs: `docs/design/ui.md`, "Marker layers, one base": the Wreck Finder is on the base.
- Tests: `WreckFinderLayerTest` (unit; new). Each kind gets its colour and its label key, nearest first, as a triangle with no outline. Only the nearest 4 of 6 are labelled. `HiddenLayersTest` still finds `wreck_finder` as a marker layer.
- Seen to fail: `tools/fault.py`, 2 of 2 caught. A shell drawn in the wreck's colour was caught by `eachKindHasItsColourAndLabel`. Five labelled instead of four was caught by `onlyTheNearestFourAreLabelled`.
- Not seen in a client: no change is meant to be seen. A look is planned in this task's batch, with the other layers.
- Known issues: none.
- Ref: `marker-wreck-finder`, after `marker-rocks` (642a7b701).
