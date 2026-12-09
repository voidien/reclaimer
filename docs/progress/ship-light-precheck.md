## Tooling: tools/ship.sh --precheck checks a branch on the light lock before it queues (2026-12-09, ship-light-precheck)

From n1209e-idea-lane-precheck-light (the owner, 2026-12-09: Build it).

- `tools/ship.sh --precheck "subject" "title" body.md`, run on its own (not through `tools/heavy.sh`), does every step of a ship that needs no heavy lock, then stops with `precheck passed` and pushes nothing: the commit, the branch and note checks, main merged in, `python3 tools/progression.py --check` (a stale `docs/recipes.md`), and `fastTest` through `tools/light.sh` (bare inside a heavy hold, where light.sh would wait on itself). A merge conflict or a stale list then costs a minute, not a place in the heavy queue. A conflict in `en_us.json` needs `runData`, a heavy job: the precheck undoes that merge, says so and checks the branch alone; the ship settles it as before. A ship without `--precheck` is unchanged. Main's newer `ship.sh` taking over keeps the option.
- Tests: `tools/test_ship.sh`: a passing precheck merges main, runs fastTest through light.sh, runs no verify, lands and pushes nothing; inside a heavy hold it runs fastTest bare; a stale recipe list stops it (a plain ship leaves that to verify); an `en_us.json` conflict is undone and the branch still checked.
- Seen to fail: `tools/fault.py`, 4 of 4 caught (the stop after the precheck dropped; fastTest bare; the lang conflict not undone; the recipe check skipped).
- Docs: `docs/debug-commands.md` (the `ship.sh` row), the script's header.
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- n1209m-da-precheck-in-ship (decided alone): the precheck is a mode of `tools/ship.sh` (`--precheck`), not a new script; why: it reuses ship's own checks and merge, so the two cannot drift apart, and its test lives in `tools/test_ship.sh`.
