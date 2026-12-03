## UI redo, step 9: dim plates behind the HUD's stacks (2026-12-02)
From row(s): n1202k-ui-hud-opacity (a dim plate behind each cluster at 50% by default; bars, icons and text always solid; the slider sets the plates only); the plan: `docs/design/ui.md`, "Redo (2026-12)", step 8 (the first look's HUD step)
- **What changed:** the HUD's two stacks of readings now sit on dim plates of the HUD's dark ground, so they stay legible over anything bright behind them.
  - `client/hud/HudPlate` (new): a plate 2 px wider than what it holds, as solid as the slider says, none at 0. Right of the hotbar (the flight readout, the Helm's rows, the tool, the tether, the G-force and the rest) it is the slot's width, as some rows sit against its right edge; at the top centre (the Dust Sensor's lines, the Ore Prospector, the weather) it is the widest line's, centred.
  - Client config: `hud.plateOpacityPercent` (new, 0 to 100, 50 by default, "HUD plate opacity") replaces `hud.backgroundOpacityPercent` (100 by default). A new key because every install has the old default of 100, which would have drawn solid plates; a value set before is not carried over. It still sets the box behind the signal map, the planetary grid's backdrop and the boot's lines (`HudBackground`).
  - Bar tracks are solid: the dust meter's, the health bar's, the Dust Sensor's, the G-force bar's and the pinned objective's empty tracks no longer fade with the slider.
  - `docs/design/ui.md`: the config paragraph and the redo's plan say so.
- **Tests:** `HudPlateTest` (new, 2): a plate is the HUD's ground at the slider's share (half at 50, solid at 100); none at 0, and its pad is small. Client unit tests and `ConfigNamesTest` pass.
- **Faults: 2 of 2 caught** (`tools/fault.py`, each failure read): the plate in the outline's colour; a plate drawn at 0. Not covered by a test: where each layer draws its plate (seen in the client).
- **Client look:** a full Mech in flight with an ion storm warning, GUI scale 3 (`quick.sh shot plates-flight`, `plates-flight2`): a plate behind the drill, speed and dampener lines right of the hotbar; at the top centre a plate just the width of "Ion storm in 26 s: take cover", behind it and "No dust detected". A first look had the top-centre plate across the whole band between the corners (now the widest line's).

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1202k-plate-opacity-key) **The plates' slider is a new client config key, `hud.plateOpacityPercent` (50 by default), in place of `hud.backgroundOpacityPercent` (100).** A default I took (config, so a question, not decided alone): every install has the old key at 100, which would draw solid black plates; a new key gives everyone the owner's 50. A value a player set on the old key is not carried over. Recommended: keep.
- (n1202k-da-plate-widths) **Right of the hotbar the plate is the slot's whole width; at the top centre it is the widest line's, centred.** I decided this alone (screen layout). Why: rows of the Helm sit against the slot's right edge, so a plate sized to the longest line would miss them; the top centre's lines are all centred.
