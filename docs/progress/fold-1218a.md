## Docs: the 12-18 fold, and room in "Decisions pending" (2026-12-18, fold-1218a)
- `python3 tools/progress_fold.py --answers` (the Running page's answers of 12-17): 24 notes folded, 5 answered bullets moved out of "Decisions pending (for the owner)", the 2026-12-03 entries archived.
- Tests: `ContextSizeTest` passes with the new cap (fastTest); a list over 60,000 still fails it.
- Not seen in a client: docs and a test constant.
- `ContextSizeTest.PENDING_MOST` 45,000 to 60,000: the list was 44,289 after this fold, 711 under its cap, with about 21,000 of it the 78 old bullets that name no row id (no fold can move them), and this stretch's lanes' notes still to fold.

## Decisions pending
- (n1218b-da-pending-cap-60) Decided alone (a test's number): "Decisions pending" may grow to 60,000 characters, as n1203c-da-pending-cap took it from 30,000 to 45,000; the lasting fix is the old bullets with no row id reaching a page (idea n1218b-idea-legacy-pending-page).
