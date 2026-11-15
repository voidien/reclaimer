## Test: a docked vessel is not the script's (2026-11-15)
CC item 2's PR B left one test owed (`docs/design/ships-and-stations.md`): a docked vessel under a script. `AeronauticsGameTests.aDockedVesselIsNotTheScripts` builds `helmShip`'s ship at 373,000 and a small station east of its keel (core, stone, a Docking Clamp facing the keel across one block of air), brings the ship up to the clamp's face and docks it. A second later, when the Helm has looked for its clamp, a test computer sets full surge and asks `faceDirection`: neither is kept, `hasControl` says false and the stern engine, now on the station, stays shut. Then the clamp lets go, and a second later the same input flies the released ship, its engine open past 0.85.

Fault, 1 of 1 caught (`tools/fault.py`, the aero test): `HelmBlockEntity.scriptCanFly()` without its `!docked` (the docked vessel's script then flew, its input kept at full surge). It passed on its first cold run, in 87 ticks.

Also in this PR: `HANDOFF.md`'s Full CI line names the run on `2748dcc37` (green in 957 s on the Omen, 36 restart tests in 2 lanes, straight after helm-restart's restart test), and the counter reads 1 for the T14's `6c1ed9b57` (the Wired plate and Conduit waterloggable), which merged after it.

Tests only: no game code changed, so it does not count toward the full CI.
