## Tools: a decision bullet in a note names its Running page row (2026-12-10, pending-bullet-ids)

- The owner's "work on progress folding" (2026-12-10), building the idea left on Later, `n1210n-idea-pending-bullet-ids`. The fold before this (`fold-1210`) was refused at the cap of "Decisions pending" (58,455 of 45,000 characters): 126 bullets in 66 notes named no row, so their answers could not move them out; they were matched to their rows by hand and the fold went through (31,535 after).
- `progress_fold.py --check` (which `tools/ship.sh` runs on a branch's notes) now refuses a "Decisions pending" bullet that names no row id anywhere in it, in a note the branch adds, as it refuses an idea with no short id; in an older note it only says so. "- None." passes. The rule is in `docs/progress/README.md`.
- Tests: three in `tools/test_progress_fold.py` (refused in a new note, said only in an old one, a row anywhere or "None." passes); 129 pass. Faults, 4 of 4 caught: only the bullet's first line read, "- None." not let through, the refusal not counted, the ideas list read in place of the pending one.

Closes: n1210n-idea-pending-bullet-ids

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: a tool, no player text.
