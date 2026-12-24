## 2026-12-23: cargo moved onto a ship outlives a crash (`ship-cargo-writes`)
- **A server crash lost up to 5 minutes of what pipes, funnels and drones had loaded onto a ship**, and doubled what they had unloaded. Shown by a test on the code before: 8 diamonds put aboard after the last save came back as 0 aboard and 0 in the world.
- Now every ship is written each 30 seconds too (`ShipWrites.ROLL`), also one whose last player just left, with the players' files, every entity of those levels (dropped items, drones, carts) and the level's data (ships' speeds, ghosts). A write took 91 to 107 ms with 22 ships (7,036 blocks) and 130 drones loaded, so about two ticks each 30 seconds; an earlier build of it, without the entities, took about 40 ms with 4 ships.
- Existing worlds load as they are: only when things are written changed, not what.
- Tests: `ShipCrashSaveGameTests.cargoPutAboardOutlivesACrash` and `cargoOnAShipLeftBehindOutlivesACrash`, restart pairs that crash the server. No test covers a disk that refuses, or a chunk that is just being unloaded. Known issues: `ship-cargo-writes`, what is still at stake.
- Not seen in a client: nothing to see; no screen or text changed.
