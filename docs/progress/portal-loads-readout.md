## 2026-12-23: what crossed the portal and still waits for a save (`portal-loads-readout`)
- The owner's "Build it" (n1222k-idea-portal-loads-readout): `debug portal loads` lists what `earth/PortalLoads` has written down, each animal, crate, dropped thing and ownerless wreck that crossed the Atmospheric Portal aboard a ship, with which level's save it still waits for. Read only: no list is made, nothing is loaded.
- Tests: `PortalLoadsReadoutTest` (from the crossing to the last save, ended, after a restart, reading changes nothing), and the command itself in `PortalRiderGameTests.looseThingsAboardCrossOnceWithAllTheyHold`.
- Run on the top of its stack of three branches: 86 main GameTests of these classes and their neighbours and 11 aero ones pass, and fastTest; runData changes nothing. Faults, all caught: the command reading no list, one level's saves shown for the other's, the list's own data handed out.
- Not seen in a client: a debug command, its lines read by the tests.
