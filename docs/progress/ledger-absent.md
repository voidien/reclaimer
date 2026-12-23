## 2026-12-23: `debug ledger` reads the ledger of a player who is away (`ledger-absent`)
- The approved idea `n1222z-idea-ledger-absent`: `/void_reclaimer debug ledger` shows what the world keeps for a player while they are gone, but it took only players who were here, whose lines had just been read and dropped.
- `debug ledger away <name>` takes a name the server has seen, or an id, and its first line says the player is away. The writers (`anchor_missed`, `cores_gone`, `crew_away`) still take only players who are here.
- Read-only; nothing of the game changes.
- Tests: `LedgerDebugGameTests.debugLedgerAnchorMissedTellsAsLoginDoesAndTheRealLoginTellsItAgain` reads a line written for a player after they left, by id: the GameTest server keeps no names, so finding a player by name is not tested.
- Seen to fail: 2 of 2 faults (nothing read for a player who is away; "who is away" said of one who is here). The second got through at first: the header always holds those words, so the test reads the whole phrase now.
- Not seen in a client: a command's chat only.
- Known issues: none.
- Closes: n1222z-idea-ledger-absent
