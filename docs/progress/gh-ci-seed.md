## Tooling: the GitHub mirror's main GameTest suite runs in a shuffled order, with a seed (2026-12-09, gh-ci-seed)

- The owner moved the full CI to the GitHub mirror's Actions (2026-12-09). `tools/ci-local.sh` runs the main GameTest suite in a new shuffled batch order each run (the owner, 2026-11-27); the workflow ran it in a fixed order. Now its GameTests step shuffles too (`-PgametestShuffle`): with the seed a run started by hand was given (`gh workflow run build.yml -f seed=N`, the new `seed` input), else the first 8 hex digits of its commit read as a number, so a push run's seed is known from its hash without its log. The step prints `batch order: ... seed N (this order again: VR_CI_SEED=N tools/ci-local.sh HASH)`, the same line as `tools/ci-local.sh`.
- A run started by hand with a seed is named `Build on main, seed N` (`run-name`), so the seed is read from the run's title; other runs keep their usual names.
- The input reaches the shell only through an environment variable, and anything but digits fails the step.
- Checked: the step's shell with no input (seed from the hash), a seed (kept) and `1;id` (refused); the file's indentation. A run on GitHub shows it working; no runner here.
- Not seen in a client: a CI change.

## Decisions pending (for the owner)

- None.
