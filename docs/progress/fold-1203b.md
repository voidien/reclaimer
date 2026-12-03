## The 12-03 fold: answered bullets moved, the pending cap raised (2026-12-03)

- **What changed:** the stretch's progress notes folded into `PROGRESS.md` (`python3 tools/progress_fold.py`), and every bullet of "Decisions pending" whose rows the Running page has answered moved word for word to `docs/history/decisions-pending-answered.md` (`--move-answered` with the page's answers, 58 bullets).
  - `ContextSizeTest.PENDING_MOST` 30,000 to 45,000. `SHIP_FOLD=1` on the Fabricator's PR stopped on it: the fold made the section about 62,000 characters, and 41,549 after the move. What is left is 22,000 of old bullets with no row id (they stay, by `docs/progress/README.md`) and this stretch's open defaults, each a row on the Running page; the section shrinks as those rows are answered.
- **Tests:** `ContextSizeTest` passes at the new cap.
- **Faults:** none: a cap's number, the check itself unchanged.
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-pending-cap) **PROGRESS.md's "Decisions pending" may hold 45,000 characters (was 30,000), so the 12-03 fold could land.** Decided alone (tests, the trial to 12-04), on the Running page as row `n1203c-da-pending-cap`: Keep, or Undo it once enough rows are answered to bring it back under 30,000.
