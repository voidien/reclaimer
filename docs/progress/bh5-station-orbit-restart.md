# bh5-station-orbit-restart: a station's orbit round a real black hole outlasts a crash (black holes Phase 5, PR 11)

Black holes Phase 5 (`docs/design/plans.md`, "Phase 5 plan"), a no-answer PR: a restart test, tests only.

- New `gametest/BlackHoleRestartGameTests` (aero suite, batch `black_hole_station_crash`), the pair `aStationsOrbitOutlastsACrash`: a station (a 3 x 3 iron deck with a Station Core on it) on a circle 6 edge radii out from the black hole nearest spawn, pulled round by `BlackHolePull`, not the test attractor. It is saved, flies on two seconds, and the JVM halts with nothing more saved. After the restart it must wake within 2% of a circle's speed where it woke, and keep its radius within 5 blocks of the circle's for 5 seconds. The chunks along its arc (1.8 radians, two chunks either side) are forced, so they are saved with the level and load with it; the second half unforces them.
- `.github/workflows/build.yml`: the pair is listed after `anOrbitOutlastsACrash`, so `tools/ci-local.sh` runs it.
- It is a restart test: its merge starts the hour's full-CI clock (workflow rule 8).
- After `bh5-orbit-state` lands, a follow-up asserts the station's standing on both sides of the crash (the plan's).

## Tests

- `tools/restart-test.sh aero aStationsOrbitOutlastsACrash` passes: round a medium black hole of edge 24 (its middle at y -761 in this run's world), saved 143.93 blocks out; after the crash it woke 143.89 blocks out going 20.801 b/s, a circle there being 20.792 (0.04% off), and over the next 100 ticks its radius ran from 143.77 to 143.90 of the circle's 144.
- Faults (`tools/fault.py`), 1 of 1 caught: `ShipResume.arrive` giving nothing back (as `ships.resumeSpeeds` off): it woke going 18.783 b/s of a circular 20.820, Sable's 90%, and the second half failed with "after the crash the station goes at the wrong speed".
- Not seen in a client: tests only.

## Decisions pending (for the owner)

- None.
