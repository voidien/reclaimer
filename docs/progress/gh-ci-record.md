## Tooling: read, start and record the full CI on the GitHub mirror (2026-12-09, gh-ci-record)

- The owner moved the full CI off the Omen to the GitHub mirror's Actions (2026-12-09). `tools/ci_gh.py` reads and starts it through `gh`:
  - `--status` (the default) prints main's last finished Build run, green or RED with its commit, seconds, seed, how long ago and its link, and what is running now. It passes over a cancelled or skipped run (a newer push took its place) and exits 3 when the run is red, 0 when green, 2 when gh cannot be read.
  - `--record [--run ID]` writes the newest green run on main (or run ID) into the record through `tools/ci_reset.py`, as "GitHub Actions" with its seed and run number, as a local run was written. `tools/ci_due.py`, the guard's full-CI timer and HANDOFF.md's "Full CI" line keep working as they did: when the full CI is due, the record is written from GitHub's green run rather than from a local run.
  - `--start [--seed N]` runs `gh workflow run build.yml --ref main [-f seed=N]` (the guard's one GitHub write, guard-gh-workflow-run).
- A red main is seen at once: `tools/ship.sh` prints the `--status` line after every landing, and `tools/stretch-status.sh` prints it under its CI line.
- A run's seed is the one it was started with (its title, `Build on main, seed N`, gh-ci-seed), else the first 8 hex digits of its commit as a number, as the workflow's GameTests step takes it.
- Tests: `tools/test_ci_gh.py`, 14, offline from a file of runs (`VR_GH_RUNS`). `tools/verify.sh` runs it when the tool or `ci_reset.py` changes, and the workflow's tool tests run it. Faults caught: a cancelled run counted (2 tests), a started run's seed ignored (1 test). `tools/test_stretch_status.py` still passes with the new line; the ship test's sandbox has no `ci_gh.py`, so it calls no gh. Run on the real mirror: `GitHub: RED (failure) on 26a19d494, 784 s, seed 648125769 ...; running: 6c3936f64 (queued)`.
- Docs: `docs/debug-commands.md` (a task row and the tool's row).
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- None.
