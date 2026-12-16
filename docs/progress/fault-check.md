## Tools: `tools/fault.py --check` reads a faults file before the hold (fault-check)
- `tools/fault.py --check [--file FAULTS.txt | FAULTS...]` runs nothing and takes no lock. It says whether each fault can go in (its file there, its old text once, its target known; exit 2 naming every one that cannot) and, in a file, whether a `--` stands before each fault line (exit 1 naming each line with none). It is the stretch's audit-folder lint (`fault-lint.py`, 2026-12-15) moved into the repo: a missing `--` among several cost a landing that day.
- `tools/ship.sh --faults` runs it before committing: a fault that cannot go in now stops the ship at once, with nothing committed, not after fastTest in the heavy hold; a missing `--` is a warning naming each line. That replaces the old warning, which fired only when the file had no `--` at all.
- Tests: `tools/test_fault.py` (a good file, a missing `--` under a `same-test:` head and between faults that name their tests, every fault that cannot go in named, nothing written, a command line); `tools/test_ship.sh` (its stand-in `fault.py` answers `--check`: exit 1 warns and ships, exit 2 refuses and commits nothing). 5 of 5 faults caught (`tools/light.sh tools/fault.py --file`).
- Not seen in a client: a tool only.

## Decisions pending (for the owner)
- Decided alone, yours to undo (n1215m-da-fault-check): a missing `--` stays a warning in `ship.sh` (one fault may span lines on purpose, the 2026-12-10 reason), while `--check` itself exits 1 for it; a fault that cannot go in is now refused before the commit.
