## UI: the way home's mark onto the marker base (2026-12-11, marker-way-home)

- UI plan step 8, the last of this task's marker layers. `client/hud/WayHomeLayer` is now a `MarkSource` drawn by its own `MarkLayer`, still registered under `way_home`. Its hiding off ruined Earth is the base's per-frame `shown`. Its one mark comes from `marksOf`: the return gate's middle, or nothing before the gate stands or within 16 blocks of it.
- No change a player sees: the same gate's two posts in the accent colour, labelled with the distance.
- Docs: `docs/design/ui.md`, "Marker layers, one base": the way home is on the base, and it names the marks that still draw themselves.
- Tests: `WayHomeLayerTest` gains `theGateIsMarkedWithItsDistanceUntilTheBodyArrives` (unit). The gate is marked as bars in the accent colour with its label. At 16 blocks there is no mark, and with no gate there is no mark. The two older tests pass unchanged. `HiddenLayersTest` still finds `way_home` as a marker layer.
- Seen to fail: `tools/fault.py`, 2 of 2 caught, both by the new test. Hiding only inside 16 blocks, not at 16, left a mark at the gate. Drawing the mark as a ring changed the shape.
- Not seen in a client: no change is meant to be seen. A look is planned in this task's batch, with the other layers.
- Known issues: none.
- Ref: `marker-way-home`, after `marker-ore-prospector` (8e7b95724).
