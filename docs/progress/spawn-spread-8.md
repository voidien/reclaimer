## Multiplayer: players arriving at the spawn stand 8 blocks apart (2026-12-11, spawn-spread-8)

- The owner's answer to `n1211w-q-spawn-spread-config` ("Wider (8)"): config `spawn.spread` defaults to 8 blocks (was 4). A world whose `void_reclaimer-common.toml` was already written keeps the number in it (the dev run folders say 4.0), and the log warns of it (`ConfigStale.changed` gains the old 4.0); a new server gets 8. The config screen's tooltip says `Default: 8.0` (edited in `src/generated` as `runData` writes it).
- Tests: `SpaceGameTests.twoPlayersArrivingAtTheSpawnStandApart` checks the default is 8 and that two arrivals stand at least the spread apart. Seen to fail: the default put back to 4 is caught (`tools/fault.py`).
- Not seen in a client: a config default; the arrival places are read by the GameTest.

## Decisions pending (for the owner)
- None.
