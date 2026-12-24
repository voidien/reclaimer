## 2026-12-24: a ship whose clamp is broken keeps its name and log (`clamp-break-keeps-log`)
- A Docking Clamp on another vessel, broken while it holds a ship, lets the ship go one tick later. A Helm or Registry Plate that took its once-a-second look in that tick took the host's number, and the ship left with a new number and an empty log: about one break in twenty. Such a block now waits until its ship is its own again.
- Closes the known issue `vessel-clamp-broken-while-docked`.
- Tests: `RegistryPlateGameTests.aVesselWhoseClampIsBrokenKeepsItsNumber`.
- Seen to fail (`tools/fault.py`): 3 faults, the Helm's wait, the plate's, and the end of the wait.
- Not seen in a client: nothing new to see; the ship's name and number stay as they were.
