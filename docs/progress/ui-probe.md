## UI redo, step 4 begins: the Probe Launcher on the machine standard (2026-12-03)

- **What changed:** the Probe Launcher's screen on the machine standard (row n1202k-ui-machine-standard), as the Matter Extractor's is.
  - `ProbeScreen`: Kit 3's thin panel (was the thick frame), 232 tall. A status strip under the title: ✓ "Ready: N s away" or ■ and why it can't fire (the line that sat beside Fire), with the drive's power bar. INPUT at the left round the payload, the casing and the coils; Map, Aim and Fire in a column right of it; the range and drive lines over the X, Y and Z boxes in the aim pane under both; Blind in the title row at the right.
  - `SlotGhost` (new): an empty slot shows a veiled ghost of what it takes, the tag's items in turn, a second each, from the tags the launcher already checks (`probe_payloads`, `probe_casings`, `launcher_coils`), so a datapack's payload or coil shows too. Hovering it names the item and says "What this slot takes" (lang, runData). Drawn under a carried item.
  - `StatusStrip.draw`: in a narrow panel the word comes first. The percent beside the bar gives way when the word needs its room, and a longer word is cut with "..." (it returns whether it cut, and the Probe shows the whole word under the mouse). The Matter Extractor's strip is unchanged: its words fit.
  - `ProbeMenu`: the slots moved down under the strip (`PAYLOAD_Y` 34, `COILS_Y` 52, the inventory at 152) in the same order, so a shift-click goes where it did (`ProbeLauncherGameTests` checks it); `COIL_ROWS` and `COIL_COLUMNS` are public for the screen's panes; `STATUS_Y` is gone.
- **Tests:** `ProbeLabelsTest` (+3, one rewritten): every slot, button, line and box inside its pane, the strip clear of the title and panes, the panel no taller than 236; every reason and the longest ready line whole in the strip; each slot's group. `StatusStripTest` (new, 2), `SlotGhostTest` (new, 2). `MatterExtractorScreenTest` still green.
- **Faults: 4 of 4 caught** (`tools/fault.py` on the light lane, each failure read): the casing slot given the payload's group; the strip's percent shown with no gap; the ghosts turning ten times a second (first missed: the test's times happened to give the same turns mod 3; the test now checks half and one and a half seconds in); the payload back at its old height, over the strip.
- **Placeholder art:** none (the ghosts are the items' own models, veiled).

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-probe-standard-layout) **The Probe's screen on the standard: strip on top, INPUT at the left, Map/Aim/Fire beside it, the stats and boxes under both, Blind in the title row.** I decided this alone (screen layout). Why: the boxes need the whole row (L146), so the aim sits under INPUT rather than in a middle column; Blind is a switch, not an order, so it leaves the button column.
- (n1203c-da-probe-ready-in-strip) **"Ready: N s away" and the reasons it can't fire move from beside Fire into the strip; the percent beside the strip's bar gives way to a long reason.** I decided this alone (screen layout). Why: the standard's strip says why a machine isn't running; one place for it.
- (n1203c-da-slot-ghosts) **An empty slot shows a veiled ghost of what it takes, the tag's items a second each, with "What this slot takes" under the mouse.** I decided this alone (screen layout and wording). Why: the standard asks for it; cycling the tag shows a datapack's items too, with no new tags.
