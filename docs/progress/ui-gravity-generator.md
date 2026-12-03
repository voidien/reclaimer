## UI redo, step 4 goes on: the Gravity Generator on the machine standard (2026-12-03)

- **What changed:** the Gravity Generator's screen on the machine standard (row n1202k-ui-machine-standard), after the Station Core's (stacked on `ui-station-core` for `StatusStrip.OFF`).
  - `GravityGeneratorScreen`: Kit 3's thin panel (was the thick frame), 164 tall. The status strip under the title, with the generator's power bar: ✓ "Running", ■ red "Dark: needs FE", and a dim ■ "Off by redstone" (the player's choice); the state line that sat under the rows went into it. The rows (mode, shape, a sphere's radius or a box's three sides, strength) in one settings pane, and at its foot "Uses N FE/t" beside the field button.
  - `GravityGeneratorMenu`: two numbers more, what it holds and can hold (two halves each, past 16 bits), so the bar shows on a screen opened from afar too; `GravityGeneratorSettings` gains `storedEnergy()` and `energyCapacity()`, which the block entity already had.
  - Lang (runData): `screen.void_reclaimer.gravity_generator.strip.on` "Running", `.strip.dark` "Dark: needs FE", `.strip.switched_off` "Off by redstone" (the goggles' "Dark: it needs Forge Energy" and "Switched off by redstone" ran past the strip).
  - Docs: `docs/design/ui.md` (the settings rows' bullet).
- **Tests:** `GravityGeneratorLayoutTest` (new, 4): the rows inside the pane under the strip and the field button's row at its foot, the use line left of the field button at five digits, each state's mark, the strip's three words whole. `GravityGameTests.aScreenSetsTheGenerator`: the menu reads what the generator holds and can hold.
- **Faults:** 3 of 3 caught (`tools/fault.py`, each failure read): on the light lane, the dark and switched-off marks swapped; the field button's row moved up into the strength row; in GameTests, the stored energy's low half always 0 ("the menu reads 0 / 20000 FE for a generator holding 20000 / 20000").
- **Client look:** seen in the test client at GUI 2 (2026-12-03): `/vrphoto screen gravity_generator` (box, "Running" with a full bar, the six rows in the pane and "Uses 1644 FE/t" beside the field button) and `gravity_sphere` (the radius row, the box rows left empty); the real block by `/void_reclaimer debug screen gravity_generator`: red "Dark: needs FE" at 0%, then a redstone block on it: the dim "Off by redstone". `quick.sh gui`: no overlaps.
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-generator-standard-layout) **The Gravity Generator's screen on the standard: the strip with its power bar ("Running", "Dark: needs FE" in red, "Off by redstone" dim), the rows in one pane, the use line beside the field button.** I decided this alone (screen layout and wording). Why: the standard's strip says whether it runs and why not; the goggles' words ran past it, so the strip has short ones of its own.
