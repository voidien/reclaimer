## CI's main GameTest suite gets 1500 seconds, not 900 (2026-11-23, `ci-gametests-bound`)
The full CI on `de04badf2` (the T14, 2026-11-23, started 20:24) was red on one step only: `gametests` ended at 901 s, cut by `tools/timed.sh 900`, with no test failed (no failure line in `build/ci-gametests.log`) and the server in its last batches (`cc_real_computer`, 344 batches started by then, 1,711 tests). The suite has grown with the tests: 442 to 471 s in the oldest runs with a log in the scratch folder, 770 s on `e2bf`, 812 s on `e0ae16584` (2026-11-23), more than 900 s on `de04badf2`. It was a bound that a growing suite met, not a hang.
- `tools/ci-local.sh` and `.github/workflows/build.yml` give the main suite `tools/timed.sh 1500` (25 minutes; Aeronautics keeps 900, which it uses 260 s of). The workflow's `build` job's `timeout-minutes` goes from 30 to 40 so the job outlives its longest step. `docs/testing.md` says so beside the watchdog's text.
- A hang still stops the run: the bound ends it after a thread dump, as before, only later. The watchdog (`-PgametestMaxSeconds`, 1800) is above it.
- The full CI is run again on main after this lands (the step cannot be called green from the cut run).

Seen to fail: not a test. The red is the step's own log line, `FAIL  gametests 901s` in `~/Projects/reclaimer-scratch/ci-t14-2.log` (T14), the time `timed.sh` allows and the log's last batch lines. The new bound is seen working in the full CI run that follows (its line says `ok gametests N s`).

Not seen in a client: a CI script and a workflow bound.
