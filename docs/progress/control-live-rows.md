## The Control tab keeps its pick and view on the same blocks (control-live-rows)

Control Panel plan PR 63, 2026-12-10. Client only.

## What was built
- `client/screen/ControlLayout.Item` carries the row's block id (`Optional<UUID> id`, from `ControlRowsPayload.Row.id`, control-rows-ids); a five-field constructor gives none.
- `ControlLayout.Anchor` (id and place) and `ControlLayout.findBlock`: a row is found by its id and place together, else by its id alone when exactly one row carries it (a block that went aboard a ship keeps the pick), else by place when the row there carries no other id. Two rows with one id (a `/clone` copies it) are matched only at the place, as `docs/design/ui.md` asks since PR 62's review.
- `ControlLayout.keepScroll`: on a new answer the row nearest the view's top that is still listed (the top line, then one line further each way, below first) stays on the same line of the view; when none is listed the scroll is only held in the list.
- `ControlScreen` keeps its pick as an `Anchor` (taking a row's id once the row gains one, as a rename gives) and its scroll with `keepScroll` on every answer. A picked block no longer listed still drops the pick, as before.
- `docs/design/ui.md`, the Control tab's bullet, says so.

## Tests
- `ControlLayoutTest.aPickFollowsItsBlocksIdElseItsPlace`: by id at a new place, not another block at the old place; another id at the place is no match; no id goes by place; a cloned id is matched at its place only.
- `ControlLayoutTest.theViewStaysOnTheSameBlocksAcrossAnswers`: the same answer keeps the scroll; a row gone or new above the view moves the scroll with it; the top row gone hands its line to the nearest kept row; nothing kept holds the scroll in the list.
- `tools/fault.py` (four faults, `/home/void/Projects/reclaimer-audit/solo-1210/faults-control-live-rows.txt`, run by `tools/ship.sh --faults`): the id-alone match off; the place match ignoring another id; the scroll not following its row; the rows not carrying their id.

## Where the plan differed
- The 2 s re-ask was already on main (`control-tab-live`, 2026-12-06), so this PR is only the keep-by-block part.
- `docs/known-issues/control-tab-2.md` does not exist on main (no file says rows stay lit after a machine leaves reach; the re-ask fixed that), so none is deleted.
- The plan's "a row gone from the answer moves to the nearest kept row" is applied to the view, not the pick (below).

## Decisions pending (for the owner)
- A picked block that leaves the list drops the pick rather than moving it to the nearest kept row, so the name box and Open button never jump to another block mid-use (decided alone: screen layout).
- The view keeps the row nearest its top, the row below first on a tie, on the same line of the view; a picked row that moves out of view is not scrolled back (decided alone: screen layout).

Not seen in a client: no text, drawing or layout changes; what moves is which row a refresh keeps in view and picked, which the unit tests pin, and the 2 s refresh itself was looked at in `control-tab-live`.
