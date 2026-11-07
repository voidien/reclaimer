## UI 2.4b: short forms right of the hotbar (2026-11-07)
- A row in the stack right of the hotbar that is wider than the room there now shows a short form instead of being cut with "...", and one still too wide wraps onto up to three rows (`HudPiece.fitted`, the forms longest first; `HudPiece.MAX_ROWS`). On the smallest GUI (320 wide) the room is 62 px.
- Short forms: "DMP ON" / "DMP OFF" (the dampener while flying, 64 and 70 px in full), "THR OFFLINE", "FALLING: DMP OFF" (wraps onto two rows), "BURN 80%" and "COOL 45%" (the afterburner), and for the pilot "PWR 19%" and "FUEL 19%" (the share left instead of the amounts, `PilotHudLayer.percent`: rounded down, never 0 while any is left nor 100 until full), "NO SHIP" and "NO THR". "TOO HEAVY: SINKING" and the speed to a ship wrap.
- The pilot's two holds become one row, "RCS DMP", each word lit while its hold is on, where "RCS lock OFF" and "Dampener OFF" don't both fit.
- A low supply keeps its LOW mark while it fits ("LOW PWR 24%"); where it doesn't ("LOW FUEL 24%" is 68 px), it shows the share alone in amber.
- `docs/design/ui.md`: "HUD slots" describes the short forms, the wrapping and the joined row; the plan line marks 2.4 done.
- Tests: new `HudShortFormsTest` (3): every short form fits the 62 px with its widest numbers (measured with the game font's widths for capitals, digits and %, failing on any other character), low energy keeps its mark, the falling warning breaks into two rows that fit, and a row shows its first form that fits. `PilotHudLayerTest` checks the share. `HudSlotsTest` now allows for a flight warning on two rows and the speed on three.
- **Seen in the client** (world vrui1, `quick.sh hud` sweeps at eight GUI sizes): flying, the smallest GUI shows "0.0 b/s" over "DMP ON" and every wider one "Dampener ON"; at a Helm (`scene ship`, `debug sit`) the smallest GUI shows "RCS DMP", "FUEL 99%" and "PWR 83%" where 427 x 240 shows "Dampener ON", "RCS lock ON", "FUEL 4.0k/4.0k mB" and "ENERGY 13k/16k FE". Nothing in the stack is cut there any more but the tool module's name ("Mechani...").
- **In-game checklist:** at GUI scale 4 on a 1280 x 720 window, fly with the dampener on and off ("DMP ON", "DMP OFF"), heat the afterburner ("BURN", then "COOL"), and sit at a Helm: one "RCS DMP" row whose words dim as each hold goes off.

## Known issues
- **The tool module's name right of the hotbar is still cut** on the smallest GUI ("Mechani..."): it has an icon and no short form.

## Decisions pending (for the owner)
- **The short energy form is "PWR 19%", not the plan's "ENERGY 19%"** (my call): "ENERGY 100%" is 64 px, 2 more than the room on the smallest GUI. "PWR" matches the pilot rows' other three-letter labels (THR, HDG, PIT, ROL) and leaves room for "LOW PWR 24%".
- **A row too wide for its room wraps rather than being cut** (my call), up to three rows, after any short form: a warning keeps its meaning ("FALLING:" over "DMP OFF") at the cost of a row. Lines in other slots are still cut.
- **The joined "RCS DMP" row shows only where the two rows don't fit** (your default for the stretch said one joined row at GUI 320): wider screens keep the two worded rows.
