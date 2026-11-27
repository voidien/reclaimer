## worn-station-set-down: test only: a worn block set down with its station keeps its wear (2026-11-27)

From the known-issues sweep of 2026-11-27. Test only. Wear lives in a block's state, and tests held it from the world into a vessel (`aVesselBuiltFromAWornBlockKeepsItsWear`) and over a restart (`aWornVesselOutlivesARestart`); the way back out of a vessel was not tested. Now it is: a damaged gondola hull built into a station is damaged aboard and still damaged in the world once the station is set down. It passed first time, so there was no bug to fix.

- Test: `StationGameTests.aWornBlockSetDownWithItsStationKeepsItsWear` (aero, spot 284_000).
- Docs: the known-issues line is deleted (both halves are tested now).

Faults caught: 1 of 1 (the hull set whole, so the test reads the stage it claims to: "aboard, the damaged hull is [0]"). The set-down itself is Simulated's call, so there is no code of ours to fault there.

Not seen in a client: test only.

Known issues: none.
