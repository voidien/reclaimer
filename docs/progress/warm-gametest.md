## Tooling: a warm GameTest server (2026-11-11)
The owner's ask of 2026-11-11 ("implement your ideas, start with #5"). `tools/gametest-warm.sh start|run|status|stop [main|aero] [filter]` keeps one GameTest server up between runs, for iterating only: `tools/verify.sh`, `tools/ship.sh`, `tools/fault.py` and CI still start a fresh server (the owner's answer).

- `-PgametestWarm` (`build.gradle`, both GameTest run configs) sets `void_reclaimer.gametestWarm` and opens a debug port (5006 main, 5007 aero; the client keeps 5005).
- `GameTestWarmMixin` starts the server idle, takes a request file (`<run dir>/warm/request`, one line: the filter), runs the matching registered tests through the server's own `startTests`, prints the usual summary and goes idle where a normal server halts. `GameTestQuickExitMixin` leaves a warm server alone. Nothing changes without the property.
- `WarmRuns` picks tests by filter (it notes each test's class at registration, as a test function carries none), and between runs removes test players, loaded entities, forced chunks and ships, then waits for the chunk count to hold for 10 ticks. An entity an earlier run left in an unloaded chunk is refused when it loads (each entity is marked with its run's number).
- `run` compiles, swaps changed classes in through `jdb` as `quick.sh swap` does, and says when a change needs a restart (a new or renamed method or field, a mixin).
- Measured on the Omen: start 13 s; `MassPullGameTests` 1.5 s warm, 3 to 5 s with a swap, against about 30 s cold; `StationGameTests` 6 s; the whole main suite 149 s (no gain: use it for a class or a test).
- Checked by hand: the same class twice; a method body broken (`MassRules.impulse`), caught without a restart, restored, green again; a filter matching nothing; both suites. Unit tests: `WarmRunsTest`.

## Known issues: the warm GameTest server
- The mod's static state and saved level data are not reset between warm runs. Run twice, the whole main suite failed 2 of 1082 the second time and `StationGameTests` 1 of 28: `anOutboxLoadsTheChunkItsShellIsIn` (a shell is looked for once a session), `factory_run_assembly` and `aShipsHullShadesABodyFromTheSun` ("no sun in the open"), each time on every later run. The tool says to confirm a failure cold. The last two have no known cause yet.
- `git checkout` is refused in a worktree while its warm server runs (the guard hook): stop it first.

## Ideas for the owner
- **A reset hook for per-session static state** (`WarmRuns.onClean(Runnable)`, or reuse of whatever clears it at server stop): the three tests above would then pass warm, and the same hook would show which statics a real server restart depends on. Small; worth it only if warm false failures become a nuisance.
