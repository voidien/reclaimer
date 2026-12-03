## UI redo, step 4 goes on: the Backup Core on the machine standard (2026-12-03)

- **What changed:** the Backup Core's screen on the machine standard (row n1202k-ui-machine-standard), after the Gravity Generator's and the Artificial Mass's (stacked on `ui-station-anchor` for `StatusStrip`'s colour overload).
  - `BackupCoreScreen`: Kit 3's thin panel (was the thick frame), 125 tall (was 132). The status strip under the title: its bar is the sunlight's way to the next charge, in sunlight yellow, and full while the charges are; its word names sunlight so the bar reads as it: ✓ "Charging in sunlight: 2 of 3", ▲ "No sunlight: 1 of 3" (in the dark short of full, where it gains nothing), ✓ "Full: 3 of 3". The name's box and Rename in one pane; "Charges" with its pips and the two reason lines in the next; Charge and Done under it. The reason lines keep their 10 px each side, so `REASON_ROOM` stays 200 (`CoreChargingTest` counts on it).
  - Lang (runData): new `screen.void_reclaimer.core.strip.charging` "Charging in sunlight: %1$s of %2$s", `.strip.dark` "No sunlight: %1$s of %2$s", `.strip.full` "Full: %1$s of %2$s"; gone: `screen.void_reclaimer.core.sunlight` ("Sunlight", the old bar's label).
  - `DebugScreens`: the `full` look's description says the strip's bar is full (it said the sunlight bar was empty).
  - Docs: `docs/design/ui.md` (the Backup Core's reason lines' bullet).
- **Tests:** `BackupCoreLayoutTest` (new, 3): the strip, the two panes and the buttons stacked without meeting inside a 236-tall panel, the reasons' 10 px margins; the strip warns only in the dark short of full, and each state's word. `CoreChargingTest` still green.
- **Faults:** 3 of 3 caught (`tools/fault.py` on the light lane, each failure read): the strip never warning in the dark; "full" only past the most charges; the reason lines moved up into the charge pips.
- **Client look:** seen in the test client at GUI 2 (2026-12-03): `/vrphoto screen backup_core` (✓ "Charging in sunlight: 2 of 3" with the yellow bar at 60%, the percent giving way to the word; the 24-letter name and Rename in their pane; two of three pips); `dark` (▲ amber "No sunlight: 2 of 3", 60%, "No sunlight: the sky above is blocked." in the charges' pane); `full` (✓ "Full: 3 of 3", the bar full, "All 3 charges are full.", Charge grey); `narrow` (the Needs room line cut with "..." inside the pane). `quick.sh gui`: no overlaps.
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-backup-core-standard-layout) **The Backup Core's screen on the standard: the strip's bar is the sunlight's way to the next charge (full when the charges are), with "Charging in sunlight: 2 of 3", amber "No sunlight: 1 of 3" or "Full: 3 of 3"; the name and Rename in one pane, the pips and the reason lines in the next.** I decided this alone (screen layout and wording). Why: the standard's strip says whether it is charging and why not; the word names sunlight, so the bar reads as sunlight, and the pips stay in the pane.
