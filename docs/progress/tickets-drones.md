## 2026-12-21: `debug tickets` names the drones a Station Core leaves out (`tickets-drones`)
- Under each station with helper drones, `debug tickets` now says how many its core keeps working and which did not fit under the cap at the core's last look: "keeps 4 of 8 drones working, cap 9 (station.loadedChunks); left out: 573df20d (needs 2 chunks), ...". The ids are the ones `debug drones` prints.
- Why: in the endgame farm of 2026-12-21, 8 drones at 8 separate points brought under half of what the same 8 brought from one point, and only reading the chunks by hand showed that 4 had been left out.
- `StationChunks.leftOut(level, station)` holds the last look's answer. Read only: which drones are kept, and the chunks held, are as before.
- Tests: `StationDronesGameTests.aCoreKeepsItsTankDronesMinersAndFerriesFromCoredStationsNearestFirstWithinItsCap` reads the line with every drone kept and with two left out. Faults: no drone ever named as left out, every working drone named as left out; caught (2 of 2, in the ship that merged this).
- Not seen in a client: a debug line, read by the GameTest word for word.

## Decisions pending (for the owner)
- (n1221j-da-tickets-drones) Decided alone: `debug tickets` says how many drones each Station Core keeps working and names the ones left out.
