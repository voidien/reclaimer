## Tool: `tools/fault.py --full` prints each failure line whole (2026-12-01)
- From row(s): n1201d-fault-full-line (the owner's go in chat, 2026-12-01: build the Later tools)
- Closes: n1201d-fault-full-line
- **What changed:** every failure line `tools/fault.py` prints (a GameTest's, a unit test's, a tool's, a red baseline's, a failed `runData`'s last lines) went through a cut to its first 200 characters, so two faults whose messages differ only near their end looked the same. They now all go through one `cut()`, and `--full` as a first argument turns the cut off, so each line prints whole. Without the flag the output is what it was. It changes only what is printed, never a verdict or an exit status. `--warm`, `--no-baseline` and `--full` may come in any order (`options()` now returns the three flags and the rest).
- **Docs:** the module's docstring (its usage text) and the `tools/fault.py` row of `docs/debug-commands.md` name the flag; the `tools/test_fault.py` row says what it now tests.
- **Tests:** `tools/test_fault.py`: the flag comes off the front in any order with the others and counts only at the front; a line longer than the cut is cut by default and kept whole under `--full`, by `cut()`, by a tool run's verdict and in what a GameTest fault's run prints (`one()`, its run stood in for), with the verdict "caught" either way. `python3 tools/test_fault.py` passes.
- **Faults (`tools/fault.py`):** FAULTS_RESULT
- Not seen in a client: a tool's output only, no player text.

## Decisions pending (for the owner)
- (n1201g-da-fault-full-flag) **The flag is `--full`, a first argument like `--warm`, and it removes the 200-character cut only.** Decided alone (tools). The excerpt's other trimming stays under `--full` (a GameTest line still loses its log prefix up to the logger's `: `, so the line starts at the test's name), because that prefix is the time and thread, the same on every line, and the idea was about the end of the message. Undo: keep the whole raw log line too, or name it otherwise.

## Ideas for the owner
- (n1201g-fault-full-on-differ) **Print the whole line on its own when two caught faults' cut lines are the same.** A chain whose faults print identical excerpts is the case the flag is for; the chain could notice that and show those lines whole without being asked, so nobody has to rerun a several-minute chain with `--full`.
