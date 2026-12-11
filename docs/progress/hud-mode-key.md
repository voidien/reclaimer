## UI: the HUD mode key (2026-12-11, hud-mode-key)

- The UI redo's HUD modes (the owner's answer `n1202k-ui-hud-modes`), first PR: `ModKeyMappings.HUD_MODE` ("Cycle HUD Mode", F6, free in vanilla; `GuiDebug`'s F6 only acts with a screen open) steps the new client config `hud.mode` through `client/hud/HudMode` (FULL, NO_HINTS, MINIMAL, HIDDEN). It saves at each press and says the mode on the action bar ("HUD: minimal"). `client/hud/HudModes` handles the key, timed as `hud/HudModes tick`. `HiddenLayers.hides` asks the mode as well as `hud.hiddenLayers`, so a piece drawn inside another layer follows it too.
- What each mode hides:
  - no hints: the hint cards;
  - minimal: also the pinned objective, toggle icons, signal bars and map, swarm status and boot lines;
  - hidden: every layer of ours except the G-force edge and the link's static. Vanilla's layers stay.
- `HudMode` is listed under "Fixed sets" in `docs/design/extension-points.md`, and `docs/design/ui.md` marks the four modes built.
- Left: the Alt cycle of the world marks (names, pins, off), in its own PR.
- Tests: `HudModeTest` (6 cases: the key's order, and what each mode hides and keeps). `tools/fault.py` caught 3 of 3: minimal without its extras, hidden without its effects exception, and the key skipping a mode.
- Client look: in the test client (`vrtest`, survival, a full Mech) I pressed F6 four times, shooting each mode.
  - minimal dropped the objective and the toggle icons and kept the body's cluster, the bars and the marks;
  - hidden dropped every layer of ours, and the chat moved down into the freed room. The health and energy bars stayed: they draw in vanilla's own layer slots;
  - each press showed its line ("HUD: hidden (press F6 for the full HUD)");
  - `run/config/void_reclaimer-client.toml` read `mode = "HIDDEN"`, then `"FULL"` after the fourth press.
- Known issues: none.
- Ref: `hud-mode-key`.

## Decisions pending (for the owner)
- (n1211e-q-hud-mode-config) The mode is saved in a new client config value, `hud.mode` (FULL, NO_HINTS, MINIMAL, HIDDEN; default FULL). Config ids are yours, so it is a question row with this as the default.
- (n1211e-da-hud-minimal-keeps) Decided alone (screen layout): "minimal" keeps the body's cluster, the bars, the vessel's lines, the top-centre warnings, the pilot's rows and the world marks. It drops the pinned objective, toggle icons, signal bars and map, swarm status, boot lines and hint cards. Minimal means what you fly by.
- (n1211e-da-hud-hidden-effects) Decided alone (screen layout): "hidden" keeps the G-force edge and the link's static, because they are effects on the view rather than readings. It leaves vanilla's hotbar and bars to F1.
- (n1211e-da-hud-mode-words) Decided alone (wording): the key is "Cycle HUD Mode" and the lines read "HUD: full", "HUD: no hints", "HUD: minimal" and "HUD: hidden (press F6 for the full HUD)", the key named live.
