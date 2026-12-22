## 2026-12-21: A Repair Bay says when the vessel inside is too fast to hold (`bay-too-fast-line`)

Found by reading the code in the known-issues sweep.

- A Repair Bay takes hold of a vessel only at 7 blocks a second or slower (`repairBay.captureSpeed`). With a faster one wholly inside, its screen said "Ready: none inside", and its line for a spectator only that the bay is formed. Only `debug bay` and a computer's `start()` told of the speed.
- The screen now says "Too fast to hold" in amber, and in its VESSEL pane "One inside, too fast to hold" and "Slow it down to be held". The line says "The vessel inside is too fast to hold: slow it to 7 b/s or less.", with the config's number.
- What the bay holds, and what a computer's `getStatus` answers (`formed`), are as before.
- Tests: `RepairBayScreenTest.aVesselInsideTooFastToHoldIsSaid`, `BayHoldRulesTest`, and `BayHoldGameTests.aDeckTooFastIsNotTakenUntilItSlows`, which reads the line and what the screen is sent.
- A made-up screen for a picture: `/vrphoto screen repair_bay too_fast`.
- Docs: `docs/design/ships-and-stations.md`, `docs/design/ui.md`, `docs/debug-commands.md`.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-bay-too-fast-line`.

Not seen in a client: a unit test measures each line against its room, beside the bay's other lines.
