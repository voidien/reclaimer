## Tool: `tools/fault.py --full` prints each failure line whole (2026-12-01)
- From row(s): n1201d-fault-full-line (the owner's go in chat, 2026-12-01: build the Later tools)
- Closes: n1201d-fault-full-line
- **What changed:** every failure line `tools/fault.py` prints (a GameTest's, a unit test's, a tool's, a red baseline's, a failed `runData`'s last lines) went through a cut to its first 200 characters, so two faults whose messages differ only near their end looked the same. They now all go through one `cut()`, and `--full` as a first argument turns the cut off, so each line prints whole. Without the flag the output is what it was. It changes only what is printed, never a verdict or an exit status. `--warm`, `--no-baseline` and `--full` may come in any order (`options()` now returns the three flags and the rest).
- **Docs:** the module's docstring (its usage text) and the `tools/fault.py` row of `docs/debug-commands.md` name the flag; the `tools/test_fault.py` row says what it now tests.
- **Tests:** `tools/test_fault.py`: the flag comes off the front in any order with the others and counts only at the front; a line longer than the cut is cut by default and kept whole under `--full`, by `cut()`, by a tool run's verdict and in what a GameTest fault's run prints (`one()`, its run stood in for), with the verdict "caught" either way. `python3 tools/test_fault.py` passes.
- **Faults (`tools/fault.py`, 4 of 4 caught, each by its own assertion):**
  - `cut()` always cutting: "--full keeps the whole line".
  - `--full` left out of the flags `options()` takes: "--full comes off".
  - A tool run's failure lines cut past `cut()`: "--full keeps a tool line whole".
  - A GameTest run's failure lines cut past `cut()`: "--full prints the GameTest line whole: void_reclaimer:a_test failed at 1,2,3: the ship moved xxx...".
  - A first run had the new tests at the file's end: three of the four were then "caught" by an earlier test that runs `fault.py` itself (`fault.py runs its tests as scratch runs`, exit 2, "A fault from an earlier run may still be in"), which fails whenever an outer fault run's backup is in the root, so the new tests were never reached. They now stand before those tests, and the rerun above read each failure as its own.
- Not covered by a test: `main()` handing the parsed flag to `FULL` (one line; `main()` itself is not run by the tests, as its backup is the repository's own).
- Not seen in a client: a tool's output only, no player text.

## Decisions pending (for the owner)
- (n1201g-da-fault-full-flag) **The flag is `--full`, a first argument like `--warm`, and it removes the 200-character cut only.** Decided alone (tools). The excerpt's other trimming stays under `--full` (a GameTest line still loses its log prefix up to the logger's `: `, so the line starts at the test's name), because that prefix is the time and thread, the same on every line, and the idea was about the end of the message. Undo: keep the whole raw log line too, or name it otherwise.

## Ideas for the owner
- (n1201g-fault-full-on-differ) **Print the whole line on its own when two caught faults' cut lines are the same.** A chain whose faults print identical excerpts is the case the flag is for; the chain could notice that and show those lines whole without being asked, so nobody has to rerun a several-minute chain with `--full`.
- (n1201g-fault-self-test-backup) **Let `tools/test_fault.py`'s runs of `fault.py` itself use their own backup file.** Under an outer `tools/fault.py` run of that test, the repository's `.fault-backup.json` is in, so the test `fault.py runs its tests as scratch runs` (and any after it that start `fault.py`) fails on that alone and every fault of `fault.py` checked against `test_fault.py` reads as caught, whatever it broke, unless the failing assertion comes earlier in the file. This PR met it (three of four faults first "caught" by it). A backup path from an environment variable, set by the test, would make those faults honest.
