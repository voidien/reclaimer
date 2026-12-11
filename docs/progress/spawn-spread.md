## Multiplayer: players arriving at the spawn stand apart (2026-12-11, spawn-spread)

- The owner's answer `n1211w-q-mp-spawn-spread` ("Spread them a few body widths apart"): a player who arrives at the deep space spawn (a first login, a switch to survival in a locked dimension, a respawn with no Backup Core) takes the spawn itself when no other player stands within the spread of it, else the first free place on square rings round it, the spread apart on the spawn's height (`space/SpawnSpread`, pure; `SpawnHandler.spawnPositionFor`). 8 rings (288 places); a crowd past that goes back to the spawn. Config `spawn.spread`, 4 blocks; 0 puts everyone on the spawn, as before.
- `docs/design/world-and-dust.md` gains the rule.
- Tests: `SpawnSpreadTest` (5: the first takes the spawn, the next one spread off on the same height, 30 arrivals all the spread apart, the rings' places each once, a spread of 0); GameTest `SpaceGameTests.twoPlayersArrivingAtTheSpawnStandApart`; the spawn tests' check (`assertAtDeepSpaceSpawn`) now takes a place on the rings, as another test's player may stand on the spawn.
- Seen to fail (`tools/fault.py`, 3 of 3 caught): the ring check never finding a place taken (2 unit failures), the rings not spread by the spacing (2), and `SpawnHandler` back on the bare spawn (the GameTest: "the two arrivals stand 0.0 blocks apart").
- Not seen in a client: where a player appears has nothing new to see (the multiplayer check of `mp-smoke` saw two players start inside each other before).
- Known issues: only other players count, not an empty body (`BodyHost`) or a ship left at the spawn. A Backup Core respawn is not spread (the core's own place).
- Ref: `spawn-spread`.

## Decisions pending (for the owner)
- n1211w-q-spawn-spread-config: the spread is a config number, `spawn.spread` (4 blocks, 0 to 64; 0 turns it off), in the spawn section beside `x`, `y` and `z`. (A config id and a number: the default taken, yours to change.)
