## UI: the HUD screen, each piece on or off (2026-12-11, hud-settings)

- The UI redo's HUD screen (`n1202k-ui-hud-editor`), its on and off: Shift+F6 (`ModKeyMappings.HUD_SETTINGS`, "Open HUD Settings") opens `client/screen/HudSettingsScreen`, "HUD Settings", in the game with no other screen up. At the top, the HUD mode's row: its button steps `hud.mode` as F6 does. Under it, every piece of the HUD by name (`client/hud/HudPieces`, 32 rows, lang `hud.void_reclaimer.layer.<path>`), ordered by where it sits, the health bar and the energy cells included by the vanilla slots they draw in. Each row has a dim name on the left and a thin button on the right: "Shown" (lit), "Hidden", or "Mode hides" where the mode leaves the piece out.
- A press writes `hud.hiddenLayers` and saves at once (`HudPieces.toggled`): a piece of ours is added by its bare name, every way of writing it is taken out when it is shown again, and the rest of the list stays as written. The HUD changes behind the see-through panel. The list scrolls with the wheel on a short window.
- Each cluster's scale is not built: it waits for the other clusters and their config ids.
- Tests: `HudPiecesTest` (4 cases): the screen and the option's comment name the same layers; hiding adds ours by bare name and vanilla's by full id; showing takes out every way of writing it and keeps the rest; the lang key. `tools/fault.py`: 3 of 3 faults caught (a shown piece left in the list, ours added by full id, a piece missing from the screen).
- Client look: see below.
- Known issues: none.
- Ref: `hud-settings`.

## Decisions pending (for the owner)
- (n1211g-da-hud-screen-key) Shift+F6 opens the HUD screen, "HUD Settings", beside F6's mode key; the Ore Prospector's Shift+K is the precedent. NeoForge looks for the binding with the held modifier first, so Shift+F6 never also steps the mode.
- (n1211g-da-hud-screen-rows) The screen lists 32 rows by where each piece sits (bottom left, bottom right, the middle, the top, the world's marks, the effects, the boot lines), a dim name on the left and a Shown/Hidden button on the right, as a block's settings column; the health bar and the energy cells are listed by the vanilla slots they draw in. A piece the HUD mode hides says "Mode hides".
- (n1211g-da-hud-screen-live) A press writes `hud.hiddenLayers` and saves at once, with no Cancel: the HUD behind the see-through panel shows the change.
- (n1211g-da-hud-screen-names) The pieces' names, such as "Bottom left cluster", "Flight readout", "Rock marks" and "Boot lines", in the lang provider.
