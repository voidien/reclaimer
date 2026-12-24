## 2026-12-23: cargo moved onto a ship outlives a crash (`ship-cargo-writes`)
- **A server crash lost up to 5 minutes of what pipes, funnels and drones had loaded onto a ship**, and doubled what they had unloaded. Shown by a test on the code before: 8 diamonds put aboard after the last save came back as 0 aboard and 0 in the world.
- Now every ship is written each 30 seconds too (`ShipWrites.ROLL`), with the players' files, so at most that much is at stake. A write took about 40 ms with 4 ships loaded and up to 180 ms with 12 more of 512 chests each.
- Existing worlds load as they are: only when things are written changed, not what.
- Tests: `ShipCrashSaveGameTests.cargoPutAboardOutlivesACrash`, a restart pair that crashes the server. Known issues: `ship-cargo-writes`, what is still at stake.
- Not seen in a client: nothing to see; no screen or text changed.
