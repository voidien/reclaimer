## Tools: fault.py --file reads a faults file as ship.sh --faults does (2026-12-12, fault-reads-faults-file)
- The owner's "Build it" on `n1212c-idea-fault-reads-faults-file`.
- `tools/fault.py --file FAULTS.txt` (after any flags) reads the faults from a file written as `tools/ship.sh --faults` takes it: shell quoting over any number of lines, `#` comments, and a first line `same-test: TARGET` for `--same-test`. A builder checks its faults with the exact list the ship will run, with no `eval` of the file's lines. `--lane` reads it too, so `tools/light.sh` sends a file's faults to the right lane.
- A missing, empty or half-quoted file, `--file` with no file, or anything after the file stops with status 2.
- Tests: `tools/test_fault.py` reads both files `tools/test_ship.sh` writes, a flag before `--file`, and each refusal. Seen to fail: `tools/fault.py --file` itself, 3 of 3 faults caught (no same-test line, `--file` not seen, an empty file taken), in `~/Projects/reclaimer-audit/solo-1212c/fault-reads-faults-file/faults.txt`.
- `docs/debug-commands.md`'s `fault.py` and `test_fault.py` rows say so.
- Left: `tools/ship.sh` keeps its own copy of the reading (its test swaps in a stand-in `fault.py`, so it cannot call this one); a comment in each asks to keep the two the same.
