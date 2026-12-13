## Tests: a fake vessel for testing CC demo programs (2026-12-13, lua-fake-vessel)
The owner's Build it on `n1213a-idea-lua-fake-vessel` (from the patrol builder: each demo program's test rebuilt about 20 lines of stand-ins).
- `LuaRun.VESSEL` (tests): a prelude with a fake Helm (`holdPosition` moves at once and prints "fly x y z"), a Vessel Sensor (`scan` hands out `__scans`; no rangefinder), files in `__files` (read, write, append), redstone inputs in `__input`, numbered timers, `sleep`, `shell.run`, `rednet`, `peripheral.find` from `fake.peripherals`, `peripheral.getName` from `fake.sides`, and `os.pullEvent`/`pullEventRaw` running `fake.events` until "no more events".
- `BaseSceneProgramTest`'s patrol, door and dockmaster runs now start from it with only their own overrides (same outputs, about 40 lines fewer).
- Tests: `LuaRunVesselTest` (the fake's helm, sensor, files, sides, timers and event end). Faults: see the PR.

## Decisions pending (for the owner)
- None (built on the owner's Build it; tests only).
