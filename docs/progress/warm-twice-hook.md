## Warm GameTest server: `--twice`, and a reset hook for tests' own statics (2026-11-11)
Two ideas the owner said yes to on the running decisions page (`i1111-warm-twice`, `i1111-warm-hook`).

- `tools/gametest-warm.sh run [main|aero] [FILTER] --twice` runs the same tests two times over on the one server and then lists which passed once and failed the second time (they lean on what their own first run left), which failed once only, and which failed both times.
- `WarmRuns.onBegin(reset)`: a test class registers a reset for its own statics from its static initializer; every reset runs as each warm run begins (`WarmRuns.resetTests`, one that throws is logged and the rest run). The two "once per run" flags (`EARLIER_RUNS_CLEARED` in `AeronauticsGameTests` and `RuinedEarthShipGameTests`) use it. Unit test `aTestsOwnResetRunsAsEachWarmRunBegins`.
- `docs/debug-commands.md` and the `gametest` skill say so.
