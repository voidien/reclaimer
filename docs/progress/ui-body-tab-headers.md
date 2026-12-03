## UI redo, step 5 goes on: the Body tab's details titles on the standard (2026-12-03)

- **What changed:** the Replicator's Body tab, and the assembly view that shares its panel, both after the body's inventory (`docs/design/ui.md`, the plan order).
  - `BodyPanel`: "Stats" over the body's numbers and the chosen socket's name over its section are pane headers (`PaneHeader.title`, dim capitals over a rule), as on the machines, in place of cyan labels; the lines under them start 14 px under the title's top (`TITLE_STEP`; it was 12 under Stats and 11 under a socket). A socket name too long for the details is cut with "..." (`cutTitle`); the tree beside it shows it whole.
  - `AssemblyScreen`: Kit 3's thin panel round the whole screen (was the thick frame, the last of the Body tab's screens on it), the tree, the details and the change box in panes (were kit 2's insets), the 3D view edged in andesite.
  - Docs: `docs/design/ui.md` (a bullet beside the fitted section's name).
- **Tests:** `BodyPanelTitleTest` (new, 3): the lines start under the title's rule; a title that fits is whole; a long name is cut to its room with "...", keeping as much as fits.
- **Faults:** 4 of 4 caught (`tools/fault.py` on the light lane, each failure read): the lines 11 px under the title; a long name never cut; the cut not counting the "..."; the cut keeping half the name.
- **Client look:** in the test client at GUI scale 3 (`/vrphoto screen body`, a socket chosen, and `/vrphoto screen assembly`; `quick.sh gui` found no overlaps in any): "BODY" over the stats and "TORSO" over its section in dim capitals over the rule, the lines and the section's row clear of it; the assembly view on the thin panel with the tree and details in panes and the 3D view edged in andesite. Seen on both, and older than this change on the Body tab: the HUD's bottom-left cluster shows faintly through the see-through panel behind the tree's summary line (an idea below).
- **Placeholder art:** none.

## Ideas for the owner
- (n1203c-idea-hud-under-panels) **The HUD under a see-through screen.** At the default screen opacity (80%) the bottom-left cluster's dust rows show faintly through the Body tab's and the assembly view's tree pane, behind its summary line. Hiding the HUD's clusters while an AI screen covers them, or a darker pane there, would keep the text clean. Later, since the HUD mode key (plan step 8) may settle what shows under a screen.

## Decisions pending (for the owner)
- (n1203c-da-body-tab-titles) **The Body tab's details titles ("STATS", the chosen socket's name) as pane headers, dim capitals over a rule, in place of cyan labels; a socket name too long for the details cut with "..."; the assembly view on the thin panel with panes.** Decided alone (screen layout, the trial to 12-04), on the Running page as row `n1203c-da-body-tab-titles`: Keep, or Undo it.
