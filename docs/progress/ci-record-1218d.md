## Docs: ci-record-1218d, the full CI's green run on f57a53ee7 recorded (2026-12-18, ci-record-1218d)

- `python3 tools/ci_gh.py --record --run 50354334547`: the GitHub Actions run on f57a53ee7 (aero-leftover-ships) was green in 1178 s, seed 4118434798; it covers 6ec8535e8 (homebreak-helper, which changed a restart test, so a run was due). The run before it, on e25ab833a, was red on `BlackHoleCatchUpGameTests.aDeckWhoseParkedHelmHasNothingToPushWithCatchesUp` (its landing never loaded, NOT_READY; seed 3797596211); its root cause is a lane of its own (fix-catchup-not-ready).

Tests: none (docs only).
Not seen in a client: docs only.
Left: nothing.

## Decisions pending (for the owner)
- None.
