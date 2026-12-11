## UI: the HUD Settings screen sets the corners' size (2026-12-11, hud-corner-size)

- UI plan, the HUD screen's scales (`n1202k-ui-hud-editor`): the HUD Settings screen (Shift+F6) gets a third row under the world marks', "Corner size". Its button steps the client config's `hud.hudScale` as the config file sets it: Auto (following the GUI scale), then 1 to 6, then Auto, saved at once; the top corners (the dust meter and pinned objective, the signal bars and map) draw at it from the next frame, as big as their quarter of the screen allows (`HudScale.fitted`, unchanged). Its tooltip says so.
- `HudScale.next` (pure) is the step; `HudSettingsScreen` has the row, the list starting one line lower.
- Each cluster's own scale is not built: the clusters beside the hotbar have no config for a size, and a new config id is the owner's (row `n1211b-q-cluster-scale`).
- Docs: `docs/design/ui.md` (the HUD screen bullet).
- Tests: `HudScaleTest.theCornerSizeStepsFromAutoThroughEverySizeAndBack` (new).
- Seen to fail: `tools/fault.py`, 2 of 2 caught: the step going past 6, and Auto stepping to Auto.
- Client look: the test client at 1280 x 720, GUI 2: Shift+F6 shows "HUD mode: Full", "World marks: Names", "Corner size: Auto" in one column of rows (`cs-screen-c`); three presses gave "3" and `hudScale = 3` in the config, and the pinned objective drew half again as big at the top left (`cs-before-c`, `cs-after-c`); four more gave 4, 5, 6, Auto, and `hudScale = 0`.
- Known issues: none new.
- Ref: `hud-corner-size`.

## Decisions pending (for the owner)
- n1211b-da-hud-corner-size: the HUD Settings screen's third row, "Corner size", steps `hud.hudScale` Auto, 1 to 6, Auto. (Decided alone: screen layout on a config that exists.)
- n1211b-q-cluster-scale: each cluster's own scale needs a new client config (the default taken: not built until it has a name).
