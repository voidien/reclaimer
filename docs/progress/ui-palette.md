## UI redo, step 1: one palette, the HUD's too (2026-12-02)
From row(s): n1202k-ui-palette (the owner's answer on the "UI Redo Calls" page: Kit's palette everywhere, the HUD included); the plan: `docs/design/ui.md`, "Redo (2026-12)", step 1
- **What changed:** the HUD drops its own colours for `Kit`'s, so screens and HUD are one palette, and a colour from data gets a contrast floor.
  - 19 HUD layers (`client/hud`): the HUD's own cyan `9FE8FF`, red `FF5050`/`FF5555`, amber `FFB040`/`FFAA40`/`FFAA33`, grey `6F8A99` and five near-whites become `Kit`'s: readouts `Kit.TEXT` (white), marks, lit bars and the boot lines `Kit.CYAN`, the boot name `Kit.ACCENT`, greyed parts `Kit.DIM`, warnings `Kit.CAUTION` and `Kit.CRITICAL` (one red). Each was a named constant, so only the constants changed; one that had no alpha keeps none (`Kit.X & 0xFFFFFF`), as text drawn with no alpha is drawn solid.
  - `client/screen/Contrast` (new, plain arithmetic): WCAG's ratio, moved out of `KitColoursTest`, and `readable(colour, ground)`, which mixes a colour toward `Kit.TEXT` in 1/32 steps until it reads at 4.5:1, keeping its alpha.
  - `Kit.HUD_GROUND` (`#101820`, the redo's space iron): the ground the floor is checked on, and the plates' fill when they come (step 9).
  - `WeatherLayer`: a space weather's line is drawn through `Contrast.readable`, so the ion storm's purple (2.9:1) is lifted to a lighter purple that reads. A datapack's dark weather colour gets the same.
  - `docs/design/ui.md`, "Style guide": the colour table rewritten to match the code (it listed a panel, inset, rim and cyan the code does not use) and a paragraph on the one palette.
- **Tests:** `ContrastTest` (new, 4): a readable colour kept as it is; the ion storm's purple lifted to 4.5:1 and still purple; alpha kept; every space weather in our data and the GameTest pack reads once lifted. `KitColoursTest` (5, two new): every text colour reads on `HUD_GROUND` too; no HUD layer writes one of the HUD's old colours; the retired purple is checked in `client/hud` as well. All 148 client unit test classes pass.
- **Faults: 5 of 5 caught** (`tools/fault.py`, each failure read): `readable` keeping every colour (the ion storm test and the data test failed); the lift dropping alpha; the lift going toward the outline colour instead of `TEXT` (no longer purple); `FlightHudLayer`'s red back to `0xFF5050` and `BootLayer`'s name back to `0xC8F2FF` (`noHudLayerKeepsTheHudsOldColours` named each). Not covered by a test: that `WeatherLayer` calls the floor (seen in the client instead).
- **Client look:** a full Mech in flight with an ion storm warning, GUI scale 3 (`quick.sh shot palette-flight`): readouts white, the objective's title cyan, "No dust detected" dim, the storm line a lighter purple that reads on space. The health bar keeps its own red fill (a bar, not text).

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1202k-da-hud-palette-roles) **Which of Kit's colours each HUD colour took: readouts `TEXT` (white), marks and lit bars `CYAN`, the pilot's horizon line `TEXT`, and the health bar keeps its own red fill.** I decided this alone (screen look, the decide-and-log trial). Why: the owner's answer says white text and a cyan accent, and Kit's own rule gives `CYAN` to bars, rims and marks; a health bar's red is the bar, not a warning in text.
