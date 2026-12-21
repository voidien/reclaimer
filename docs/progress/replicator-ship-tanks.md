## 2026-12-21: The Replicator pays from Dust Tanks aboard ships (`replicator-ship-tanks`)

The owner's Build it of 2026-12-21 on `n1221f-idea-replicator-ship-tanks`: tanks aboard a ship the body stands on (or any ship nearby) pay too. Built on `replicator-tanks`.

- Closes: n1221f-idea-replicator-ship-tanks
- `replicator/NearbyDust.around` also asks Sable for the ships whose bounds reach within `replicator.tankRange` of the body, and reads each one's loaded plot chunks near where the body is in the ship's own coordinates. A store there counts by where its middle is in the world now (through the ship's pose), so a turned or moving ship's tanks are judged by the same 8 blocks; all stores, in the world and aboard, are taken nearest first.
- `NearbyDust.Store` gains `world`, the store's place in the world (its block position stays the plot's for a ship).
- Both sides: the server pays from them and the screen counts them, from the client's copy of the ship.
- Docs: `docs/design/replicator-and-tools.md`.
- Tests: unit `NearbyDustTest` (3: which plot chunks are looked in); GameTest `ReplicatorTankGameTests.aTankAboardAShipPaysByWhereItIsInTheWorld` (a deck turned a quarter round, the near tank pays, the one 10 blocks off does not).
- Faults (`tools/fault.py`): 4 of 4 caught: ships never read (the GameTest), a store aboard judged by its plot position (the far tank paid), no range check aboard (the far tank paid), the nearest point of a plot chunk taken as its middle (`NearbyDustTest`, 2 failed).

Not seen in a client: no new text or layout; the screen counts more tanks.

## Decisions pending (for the owner)
- `n1221i-replicator-any-ship` (question, built as recommended): any ship's tanks within range pay, not only the ship the body stands on, as a tank in the world pays whoever's it is.
