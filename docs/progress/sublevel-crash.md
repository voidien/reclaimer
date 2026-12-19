## Ships: rocks and other sub-levels hitting a vessel

- Closes: n1218k-idea-sublevel-crash
- The check found no bug: `ShipCrash` looks at every sub-level, not only vessels, so a drifting rock whose speed changes in a hit breaks what it met on a vessel, and the broken blocks go into the vessel's own crash report. The crew's shake goes by the vessel's own change of speed: a heavy rock that knocks the vessel hard shakes its pilot, a light one does not. A hit breaks by the mass of the body whose speed it stopped (`CrashRules.hardness`), a rock's as a vessel's: a one-block rock at 12 blocks a second is too light to break glass, at 20 it breaks it.
- Tests, kept as the check (`ShipCrashGameTests`, batch `ship_crash_fast`): `aHeavyRockDriftingIntoAVesselBreaksReportsAndShakes` (a 5 x 5 rock at 12 into a 3 x 3 vessel with a seated pilot: glass broken, a report, a shake) and `aSmallRockDriftingIntoAVesselBreaksAndReports` (a one-block rock at 20: glass broken, a report, no shake).
- Not seen in a client: no text changed.

## Decisions pending (for the owner)
- None.
