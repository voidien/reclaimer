## UI redo, step 4 goes on: the Fabricator's status strip (2026-12-03)

- **What changed:** the Fabricator's screen takes the machine standard's first parts (row n1202k-ui-machine-standard), after the other machines (stacked on `ui-artificial-mass`, for `StatusStrip.OFF`). Its panes come in the next PR.
  - `FabricatorScreen`: Kit 3's thin panel (was the thick frame), 236 tall (was 224; a 720p window at GUI scale 3 is 240). The view toggle and the search box in the title row. The status strip under it says what the Fabricator is doing, with the front job's progress as its bar and percent: ▲ "Pack full: the output waits", a dim ■ "Idle", ▲ "Done, but the output is full" (its bar amber), or ✓ "Working" (cyan). The status that wrapped to three lines under the queue went into it; the powered line ("4x faster") stands where it stood (`POWERED_Y`; `poweredY` and the status line constants are gone). A word cut in another language is read whole under the mouse.
  - `FabricatorMenu`: the inventory and output 12 px down (`INVENTORY_Y` 156, `HOTBAR_Y` 214), the slots in the same order, so a shift-click goes where it did.
  - Lang (runData): `screen.void_reclaimer.fabricator.strip.working` "Working" (the strip shows the percent beside its bar) in place of `screen.void_reclaimer.fabricator.working` "Working: %s%%".
  - `DebugScreens` and `docs/debug-commands.md`: the `fabricator` looks' words name the strip.
  - Docs: `docs/design/ui.md` (the Fabricator's status bullet, the plan order).
- **Tests:** `FabricatorStatusLayoutTest` (rewritten, 5): the strip between the title row and the list and queue, the powered line under the queue and above the Output label, the panel within 236 with the hotbar inside it, each state's mark and word in the old order; the pack-full test kept. `DebugScreensTest` still green.
- **Faults:** 4 of 4 caught (`tools/fault.py` on the light lane, each failure read): idle marked ✓; the strip up into the toggle; the hotbar past the panel's foot; the powered line up into the queue.
- **Client look:** LOOK_LINE
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-fabricator-strip) **The Fabricator's status in the standard's strip under the title row: "Pack full: the output waits" and "Done, but the output is full" ▲, "Idle" a dim ■, "Working" ✓ with the front job's progress as the bar; the toggle and search box in the title row; the panel 236 tall.** I decided this alone (screen layout and wording). Why: the standard's strip says what a machine is doing and why it is not; the status wrapped to three lines in the queue's narrow column, and "Working" needs no percent beside the strip's own.
