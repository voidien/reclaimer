## 2026-12-21: The Tractor Beam says when it has no power (`tractor-no-power`)

Found by reading the code in the known-issues sweep.

- A use of the Tractor Beam on a vessel with the body out of power did nothing and said nothing. The Repair Arm and the Nanite Swarm say so.
- It now says "Tractor Beam: no power." on the action bar when a vessel is ahead. What it tugs, and what a tug costs, are unchanged.
- Test: `AeronauticsGameTests.aTractorBeamTugsASmallShip` tugs with no power first and reads the line.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-tractor-no-power`.

Not seen in a client: the test reads the line; it shows where every other action bar line does.
