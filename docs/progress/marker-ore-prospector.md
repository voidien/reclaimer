## UI: the Ore Prospector's marks onto the marker base (2026-12-11, marker-ore-prospector)

- UI plan step 8, the fourth remaining marker layer on the base. `client/hud/OreProspectorLayer` is now a `MarkSource` drawn by its own `MarkLayer`, still registered under `ore_prospector`. Its hiding is the base's per-frame `shown`, which reads the same `showing` its ping and its "following" line use: a prospector fitted, marks heard within 60 ticks, and no ion storm. Its marks come from `MarkLayer.nearestFirst` (`marksOf`). The ping, the key that picks an ore, the top-centre line and its tick probe are unchanged.
- No change a player sees: the same square in each ore's paled map colour, at each block's centre, and the nearest 8 labelled with the ore's name and distance.
- Docs: `docs/design/ui.md`, "Marker layers, one base": the Ore Prospector is on the base.
- Tests: none new. An ore mark needs a real `Block` for its colour and name, so a unit test needs the game bootstrapped, and those tests are kept out of `fastTest`. The order, labelled count, shape and colour all go through `MarkLayer.nearestFirst`, which `MarkLayerTest` covers. `OreProspectorLayerTest` (the ore key) passes unchanged. `HiddenLayersTest` still finds `ore_prospector` as a marker layer.
- Not seen in a client: no change is meant to be seen. A look is planned in this task's batch, with the other layers.
- Known issues: none.
- Ref: `marker-ore-prospector`, after `marker-relic-scanner` (9c6828679).
