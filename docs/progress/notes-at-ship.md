## `tools/ship.sh` reads a branch's progress notes as the fold will (2026-11-19)

The approved idea `n1119o-notes-at-ship` (the owner, 2026-11-19, the ideas page): the fold's guard stopped a bad heading (a list under `###`, text before the first `## `) hours or days after the note was written, at the fold.

- `python3 tools/progress_fold.py --check NOTE...` reads each note named as the fold will (`sections()`) and folds nothing: 1 naming each note it would refuse, 2 for no note or one that isn't there, else 0. With no arguments the fold folds, as before; any other argument is still refused.
- `tools/ship.sh` runs it on the notes the branch adds or changes (`docs/progress/*.md` but the README), after the commit and before anything is merged, and stops on a note the fold would refuse, saying how to fix it.
- Tests: `tools/test_progress_fold.py` (`--check` passes a good note and names a bad one, touching nothing; refuses no note and a missing one); `tools/test_ship.sh` (a ship with a list under `###` stops naming the note, and lands once the heading is fixed; the harness now carries the real fold, and the stand-in fold of the `SHIP_FOLD` cases reads no note).
- Seen to fail: 4 of 4 faults caught, by hand (`tools/fault.py` runs only GameTests and unit tests; each file was copied aside, broken, tested and put back): the ship's check cut, `--check` passing a bad note, `--check` passing a missing note, the ship carrying on after a refused note. A fifth, the ship's pathspec widened to `docs/*.md`, changed nothing (git's `*` crosses `/`), so it was dropped. The first ship stopped in verify: `test_progress_fold` read `--check` on a missing note as 0, from a fault's `.pyc` (`return 0` for `return 2`, the same size, put back in the same second, so Python's whole-second mtime and size check kept the fault's bytecode); the four were run again with the module's bytecode dropped before and after each, all caught, and the tests pass.
- Not seen in a client: a tool, no game change.
- Docs: `docs/progress/README.md`, the head of `tools/ship.sh`; `docs/approved-ideas.md` drops the row.

## Ideas for the owner

- (n1119t-fault-tools) **`tools/fault.py` for tool tests too**: it runs GameTests and unit tests only, so a tool's faults are run by hand, and a hand fault in a Python module can be put back in the same second at the same size, when Python keeps the fault's `.pyc` (notes-at-ship's first ship ran one). A "tool CMD..." kind that drops `__pycache__` before and after each fault would make the tool faults one command with the same restore guarantees.
