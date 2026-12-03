## UI redo, step 5 begins: the body's inventory on the standard (2026-12-03)

- **What changed:** the body's inventory (the terminal's Inventory tab) on the machine standard, after the Fabricator (`docs/design/ui.md`, the plan order).
  - `BodyInventoryScreen`: Kit 3's thin panel (was the thick frame, while the Replicator's tabs beside it were already thin). The slots, the hotbar and Break down in a PACK pane under a header (`PaneHeader`) counting the open slots that hold something over the open slots: a locked slot is in neither, give-only or empty, since it is no room to put anything (`BodyInventoryScreen.pack`). The body in its own pane, and the dust rows under a "DUST RESERVES" header (`PaneHeader.title`, the old cyan label gone) in the pane under it, now as wide as the body's.
  - `BodyInventoryMenu`: `GRID_Y` 24 to 37, under the header; the slots in the same order, so a shift-click goes where it did.
  - Lang (runData): `screen.void_reclaimer.pane.pack` "Pack" (the word "Pack full" already uses).
  - Docs: `docs/design/ui.md` (a bullet beside the give-only slots, the plan order); the `client-test` skill: how to move the mouse off a `/vrphoto screen` shot's panel, found on the Fabricator's look).
- **Tests:** `BodyInventoryLayoutTest` (new, 4): the slots under the PACK header, above Break down and inside the pane; the header's room for "36/36"; the reserves' rows under their header with room for five kinds; the count leaves locked slots out, a give-only one's items too.
- **Faults:** 5 of 5 caught (`tools/fault.py` on the light lane, each failure read): the grid back at 24 (into the header); the rows up into DUST RESERVES; locked slots counted as open; a locked slot's items counted as used; the pane 6 px narrower (the last column out of it). A sixth, `filled || locked` inside the open branch, changed nothing (locked is false there) and was dropped.
- **Client look:** in the test client at GUI scale 3 (`/vrphoto screen body_inventory`; `quick.sh gui` found no overlaps): the thin panel under the tab strip, "PACK 2/36" with its cyan bar over the slots, the hotbar and Break Down inside the pane, the body in its own pane, and "DUST RESERVES" over the four built-in kinds' rows with room under them. The look's body had no locked slot, so the count's rule for locked slots rests on the unit test.
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-inventory-panes) **The body's inventory on the standard: the thin panel; a PACK pane round the slots with a header counting the open slots that hold something over the open slots (locked slots in neither); the body's pane; the dust rows under a "DUST RESERVES" header; the grid 13 px lower.** Decided alone (screen layout, the trial to 12-04), on the Running page as row `n1203c-da-inventory-panes`: Keep, or Undo it.
