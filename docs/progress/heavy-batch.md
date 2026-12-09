## Tooling: tools/heavy.sh --batch runs a lane's steps in one hold (2026-12-09, heavy-batch)

From n1209e-idea-heavy-batch (the owner, 2026-12-09: Build it).

- `tools/heavy.sh --batch FILE` runs FILE's steps, one shell command a line, one after another in one heavy hold, stopping at the first that fails (its exit status, and a line naming the steps not run). A lane's look, fault checks and landings then queue once instead of once each; a branch's landing is a step like `git checkout -q B && tools/ship.sh ...`, still gated on ship's own checks, and a refusal stops the branches after it. The new runner `tools/heavy-batch.sh` reads the file once at the start (`#` comments, blank lines skipped) and `--check FILE` reads it without running anything; heavy.sh checks the file before taking a ticket, refusing one with no steps or a step naming `tools/heavy.sh` (which would wait on its own hold). With two slots the batch is a whole-machine job when any step's text names one (a client look, a restart test). Without `--batch` nothing changes.
- Tests: `tools/test_heavy.sh`: steps run in order inside the hold and a job asking meanwhile waits for the whole batch; one job-log line; a failing step stops it with its status and names the steps not run; a nested heavy.sh step, an empty file and a missing file are refused with no ticket; with two slots a whole-machine step makes the batch whole and a plain one does not.
- Seen to fail: `tools/fault.py`, 3 of 3 caught (no stop at a failed step; no whole-machine export; the nested-step refusal dropped). The first try of the last fault hung, as an un-refused nested heavy.sh waits on its own hold; the test now uses a step that only names it.
- Docs: `docs/debug-commands.md` (a new row), the headers of both scripts.
- Left: `tools/spots-first.sh` is not run for a GameTest step inside a batch (it reads heavy.sh's own command line, here the runner's). The go-file wait between a look and its landing is the next PR (heavy-ship-gate).
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- n1209m-da-heavy-batch-lines (decided alone): a batch file is one shell command a line, each run with `bash -c` in heavy.sh's folder, not a list of branch names; why: the same file then holds a look, faults and landings, and a landing is just `git checkout -q B && tools/ship.sh ...`.
