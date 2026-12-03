## UI redo, step 4 goes on: the Station Core on the machine standard (2026-12-03)

- **What changed:** the Station Core's screen on the machine standard (row n1202k-ui-machine-standard), after the Station Anchor's (stacked on `ui-station-anchor` for `ChestPane`).
  - `StationCoreScreen`: Kit 3's thin panel (was the thick frame), 175 tall (was 182). The station's name in the title row, which it now has whole (cut with "..." past 160 px and whole under the mouse; before, the page buttons took 30 px of it past one page). The chest in its own pane, the Anchor's (`ChestPane`): "CHEST" or "CHEST, PAGE 19/19" with the page's filled and open slots and a bar, the page buttons at the header's right past one page, the old line ("512 slots, page 19 of 19") under the mouse on the header. The "Inventory" label is gone, as on the other machines on the standard. No status strip: the Core has no power and no process to tell of.
  - `StationCoreMenu`: the chest's rows under the pane's header (`CHEST_Y` 34), the inventory at 95 and the hotbar at 153, the slots in the same order, so a shift-click goes where it did.
  - Docs: `docs/design/ui.md` (the Core's bullet), `docs/design/ships-and-stations.md` (the chest's screen since the redo).
- **Tests:** `StationCoreLayoutTest` (new, 3): the chest's pane under the title round the menu's rows, the inventory under it and the hotbar inside the panel, the name with the whole title row and the page buttons out of it. `StationCoreScreenTest` and `ChestPaneTest` still green.
- **Faults:** 3 of 3 caught (`tools/fault.py` on the light lane, each failure read): the chest back at its old row, over the header; the hotbar back at 158; the name's room short of the old page buttons.
- **Client look:** seen in the test client (GUI 2): `/vrphoto screen station_core` shows the long name cut at the title row's end, "CHEST, PAGE 19/19" with 14/26 (the last page's 26 open slots; the gold in the closed 27th counts in neither) and its bar, the page buttons beside the header, the rows inside the pane and the inventory under it. Nothing overlaps (`quick.sh gui`).
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-core-standard-no-strip) **The Station Core's screen on the standard: thin panel, the name with the whole title row, the chest in the Anchor's chest pane with the page buttons by its header; no status strip.** I decided this alone (screen layout). Why: the Core has no power or process to tell of, so a strip would be empty; one later (the station's size, say) would need a menu change.
