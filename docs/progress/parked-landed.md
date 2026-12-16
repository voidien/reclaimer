## Tools: the parked report marks branches that landed another way (parked-landed)
- `tools/parked_report.py` marks a branch `landed another way` when its note's heading is already in main's notes (`PROGRESS.md`, `docs/progress`, `docs/history`), and lists those last with a count in its first line. Its first run called 16 such leftover copies parked (the `top-1201d-*` stack, `look-*`, `page-answers-1209` and others); 9 really parked branches remain.
- Tests: `tools/test_parked_report.py` (a branch whose heading main's `PROGRESS.md` holds). 4 of 4 faults caught.
- Not seen in a client: a tool only.

## Decisions pending (for the owner)
- Decided alone, yours to undo (n1215m-da-parked-landed): a heading match counts as landed; such a branch is still listed (last), never hidden.
