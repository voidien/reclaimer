## UI redo, step 4 goes on: the Fabricator on the machine standard (2026-12-03)

- **What changed:** the Fabricator's screen on the machine standard (row n1202k-ui-machine-standard), after the other machines.
  - `FabricatorScreen`: Kit 3's thin panel (was the thick frame), 236 tall (was 224; a 720p window at GUI scale 3 is 240). The view toggle and the search box in the title row. The status strip under it says what the Fabricator is doing, with the front job's progress as its bar and percent: ▲ "Pack full: the output waits", a dim ■ "Idle", ▲ "Done, but the output is full" (its bar amber), or ✓ "Working" (cyan). The status that wrapped to three lines under the queue went into it; the powered line ("4x faster") stands where it stood (`POWERED_Y`; `poweredY` and the status line constants are gone). A word cut in another language is read whole under the mouse.
    - Three panes: the view's on the left round the list (or the Grid, Storage, Patterns or Orders) and its two switches; the queue's on the right under a "QUEUE 3/9" header (`PaneHeader`, its bar) in place of the "Queue 3/9" label; OUTPUT round the nine output slots under a header counting the filled ones, in place of the "Output" label. The "Inventory" label is gone, as on the other machines on the standard.
  - `FabricatorMenu`: the inventory and output 12 px down (`INVENTORY_Y` 156, `HOTBAR_Y` 214), the slots in the same order, so a shift-click goes where it did.
  - Lang (runData): `screen.void_reclaimer.fabricator.strip.working` "Working" (the strip shows the percent beside its bar) in place of `screen.void_reclaimer.fabricator.working` "Working: %s%%"; `screen.void_reclaimer.pane.queue` "Queue" (the panes' headers).
  - `DebugScreens` and `docs/debug-commands.md`: the `fabricator` looks' words name the strip.
  - Docs: `docs/design/ui.md` (the Fabricator's status bullet, the plan order).
- **Tests:** `FabricatorStatusLayoutTest` (rewritten, 6): the strip between the title row and the panes, the view's pane round the list and above the inventory, the queue's header over its cells and the powered line inside its pane, OUTPUT's header over its slots and the pane short of the hotbar, the panel within 236 with the hotbar inside it, each state's mark and word in the old order; the pack-full test kept. `DebugScreensTest` still green.
- **Faults:** 7 of 7 caught (`tools/fault.py` on the light lane, each failure read): idle marked ✓; the strip up into the toggle; the hotbar past the panel's foot; the powered line up into the queue; the queue's cells up into its header; the output's slots into its header; the view's pane into the right column.
- **Client look:** LOOK_LINE
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-fabricator-strip) **The Fabricator's status in the standard's strip under the title row: "Pack full: the output waits" and "Done, but the output is full" ▲, "Idle" a dim ■, "Working" ✓ with the front job's progress as the bar; the toggle and search box in the title row; three panes (the view, QUEUE and OUTPUT with counting headers), the "Inventory" label gone; the panel 236 tall.** I decided this alone (screen layout and wording). Why: the standard's strip says what a machine is doing and why it is not; the status wrapped to three lines in the queue's narrow column, and "Working" needs no percent beside the strip's own.
