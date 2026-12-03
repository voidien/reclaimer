## UI redo, step 4 goes on: the Artificial Mass on the machine standard (2026-12-03)

- **What changed:** the Artificial Mass block's screen on the machine standard (row n1202k-ui-machine-standard), as the Gravity Generator's (stacked on `ui-gravity-generator` for its strip words).
  - `ArtificialMassScreen`: Kit 3's thin panel (was the thick frame), 93 tall. The status strip under the title with its power bar and the generator's words (✓ "Running", ■ red "Dark: needs FE", a dim ■ "Off by redstone"); the state line went into it. The mass's row and the gravity, power ("98.8M / 100M FE") and use lines in one pane. Client only: the menu already carried its power.
  - Docs: `docs/design/ui.md` (the settings rows' bullet).
- **Tests:** `ArtificialMassLayoutTest` (new): the mass's row and its three lines inside the pane under the strip, the plus button and the lines' room inside it.
- **Faults:** 2 of 2 caught (`tools/fault.py` on the light lane, each failure read): the lines moved up into the mass's row; the row on the pane's edge.
- **Client look:** seen in the test client at GUI 2 (2026-12-03): `/vrphoto screen artificial_mass` ("Running" at 75%, the mass's row, then "Gravity 100%, pulling south", "Energy: 15,000 / 20,000 FE" and "Uses 62 FE/t" whole in the pane) and the real block by `/void_reclaimer debug screen artificial_mass` (red "Dark: needs FE" at 0%). `quick.sh gui`: no overlaps.
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-mass-standard-layout) **The Artificial Mass's screen on the standard, as the Gravity Generator's: the strip with its power bar and the generator's words, the mass's row and its gravity, power and use lines in one pane.** I decided this alone (screen layout). Why: the two gravity blocks read alike; the state line went into the strip.
