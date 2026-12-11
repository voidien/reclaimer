## UI: the Relic Scanner's marks onto the marker base (2026-12-11, marker-relic-scanner)

- UI plan step 8, the third remaining marker layer on the base. `client/hud/RelicScannerLayer` is now a `MarkSource` drawn by its own `MarkLayer`, still registered under `relic_scanner`. Its hiding is the base's per-frame `shown`, which reads the same `shownMarks` the Signal Mapper reads: a scanner or the Mind's Eye, within the ping's cooldown, and no ion storm. Its marks come from `MarkLayer.nearestFirst` (`marksOf`). The key that sends a ping and its tick probe are unchanged.
- No change a player sees: the same diamond in the same colour, at each block's centre, and every mark labelled with its wreck's size and distance. A size this version doesn't know still reads as the largest.
- Docs: `docs/design/ui.md`, "Marker layers, one base": the Relic Scanner is on the base.
- Tests: `RelicScannerLayerTest` (unit; new). Nearest first, at the block's centre. Every mark is labelled with its size, an unknown size as "huge", as a diamond in the scanner's colour. `HiddenLayersTest` still finds `relic_scanner` as a marker layer.
- Seen to fail: `tools/fault.py`, 2 of 2 caught, both by `everyWreckIsLabelledWithItsSizeNearestFirst`. With only 3 of 5 labelled, the test failed on the missing label. With sizes clamped below "huge", the size list differed.
- Not seen in a client: no change is meant to be seen. A look is planned in this task's batch, with the other layers.
- Known issues: none.
- Ref: `marker-relic-scanner`, after `marker-wreck-finder` (175f85adb).
