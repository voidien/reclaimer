## Tools: verify.sh catches a progress note's known issue with no docs/known-issues file (2026-12-03, verify-ki-file-check)
- Page row: n1203s-i-ki-file-check-in-verify, asked for in chat 2026-12-03.
- **Why:** a note naming a known issue with no file in `docs/known-issues/` (`CLAUDE.md`, workflow rule 6) was said only by `progress_fold.py --check` while `tools/ship.sh` was already landing the branch (seen 12-03 on escape-veto-high), too late to add the file.
- **What changed:**
  - `tools/verify.sh`: a new step after the progress tests reads the branch's own notes (`docs/progress/*.md` it changed, less `README.md` and notes the branch deleted, as a fold does) with `python3 tools/progress_fold.py --check`, the same check `tools/ship.sh` runs (reused, not copied), and prints what it says as `warn  notes: ...` lines: the known-issue warning names the note and the file `docs/known-issues/<slug>.md` it needs. A note the fold would refuse is said too, with a line that `tools/ship.sh` will stop on it. It never fails the run.
  - `tools/verify.sh`: the progress tests now also run when `tools/verify.sh` itself changes, as they hold its new step.
  - `docs/debug-commands.md`: the `tools/verify.sh` row says what the step prints.
- **Tests:** `tools/test_progress_fold.py`, `VerifyReadsTheNotes` (3 new): the step, cut out of `verify.sh` and run by bash in a scratch checkout, warns naming the note and the missing file and skips `README.md`; says nothing for a note whose issue is listed, one with "Known issues: none." or one the branch deleted, nor for a branch with no note; and says a note the fold would refuse with ship.sh's line, exiting 0 every time.
- **Seen to fail:** 4 of 4 faults caught (`tools/fault.py`, run in /home/void/Projects/reclaimer-w19, baseline green, each failure read): the warning not printed (2 tests fail, "not found in ''"); a deleted note checked (the "gone" case says "no such note"); `README.md` not left out (its sample issue is said); the refusal line added on every run (the clean cases print it).
- **Tried on main's own notes:** the step names `escape-veto-high.md` (1 known issue, no file), the case that asked for it; that file is left to its own lane.
- Known issues: none.

## Decisions pending (for the owner)
- (n1203s-da-verify-ki-file-check-warn) Decided alone (tool): the step warns and never fails `tools/verify.sh`, since rule 6's count can't tell an issue filed in other words from one forgotten (`progress_fold.unread`'s own reason), and a note the fold would refuse is still stopped by `tools/ship.sh`'s `--check` as before; a new check that refuses could stop other lanes' landings by surprise.
- (n1203s-da-verify-ki-file-check-every-run) Decided alone (tool): the step runs on every `tools/verify.sh` with a changed note, not only when tools or docs change, since it takes well under a second and the notes are what it reads.
