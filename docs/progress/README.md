# Progress entries
Each PR adds one file here, `docs/progress/<slug>.md`, instead of editing `PROGRESS.md`: new files never conflict.

A file is one or more `## ` sections. `## Ideas for the owner` and `## Decisions pending (for the owner)` add bullets to those lists at the top of `PROGRESS.md` (a bare `- None.` is left out); any other heading is a new entry, in the style of the existing ones. `python3 tools/progress_fold.py` folds them all into `PROGRESS.md` and deletes them: in a docs-only PR at the end of a session, or in a phase's last code PR with `SHIP_FOLD=1 tools/ship.sh ...` (owner, 2026-11-11), which folds after merging `main`, as its own commit, so the fold cannot conflict. Only that last PR folds: a PR in the middle of a phase still just adds its file.
