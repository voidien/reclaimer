## UI: the world marks' cycle, Alt+F6 (2026-12-11, world-marks-key)

- The rest of the owner's HUD modes answer (`n1202k-ui-hud-modes`: "with Alt it cycles the world marks (names, pins, off)"), built once the marker layers were on the base. `ModKeyMappings.WORLD_MARKS` (Alt+F6, "Cycle World Marks") steps the new client config `hud.worldMarks` (`client/hud/WorldMarks`: NAMES, PINS, OFF; default NAMES; saved at each press) and says the step on the action bar ("World marks: pins only").
- Every mark's label is written by `MarkLabels`, so PINS hides that layer (`mark_labels`) alone and the marks stay; OFF hides it and every marker layer (`HiddenLayers.MARKS`). The signal map's dots are a map, not the world's, and stay. `HiddenLayers.hides` adds the step to `hud.hiddenLayers` and the HUD mode.
- The HUD screen (`HudSettingsScreen`) has a "World marks" row under the mode's, its button stepping Names, Pins and Off; a marker layer it hides says "Mode hides".
- `WorldMarks` is listed under "Fixed sets" in `docs/design/extension-points.md`; ui.md's HUD modes text says it is built.
- Tests: `WorldMarksTest` (5 cases): the order; names hides nothing; pins hides only the labels; off hides every mark and its label and no other piece; the action bar key. `tools/fault.py`: 3 of 3 faults caught (pins hiding the marks, off keeping the labels, off hiding every layer of ours).
- Client look: see below.
- Known issues: none.
- Ref: `world-marks-key`.

## Decisions pending (for the owner)
- (n1211i-q-world-marks-config) A new client config option, `hud.worldMarks` (NAMES, PINS or OFF; NAMES by default, as before), keeps the world marks' step between sessions, as `hud.mode` keeps the HUD mode. Config ids are yours: keep this one, or name it otherwise?
- (n1211i-da-world-marks-pins) "Pins" hides every world mark's label and keeps the marks; "off" hides every marker layer (rocks, wrecks, black holes, gravimeter, relics, ores, the death mark, the way home, stations, pinned blocks, the Dust Sensor's cloud marks and `/vrphoto markers`' fakes) and the labels. The signal map's dots stay: they are a map, not marks in the world.
- (n1211i-da-world-marks-words) The words: the key "Cycle World Marks"; the action bar "World marks: names", "World marks: pins only", "World marks: off"; the HUD screen's row "World marks" with Names, Pins and Off, and "Mode hides" on a marker row it hides, with a tooltip naming the key.
- (n1211i-da-world-marks-alt) Alt+F6 by default, as the owner's answer says. Some Linux desktops keep Alt+F6 for the window manager, so the game never sees it there: ui.md says so, and the key is rebound in Controls or the HUD screen's row used.
