## Ships: a client's asks for blueprint files are limited (2026-12-12, blueprint-file-limit)
Fixes known issue `blueprint-file-ask-unlimited`, found by payload-gate-lint: every `BlueprintFilePayload` that passed its checks read the schematic from disk again and sent up to 1 MB back, so a LAN guest's client sending it every tick made the server read and send up to 20 MB a second.

- `network/BlueprintFilePayload.ask`: at most one file sent to a player in any `ANSWER_TICKS` (10) ticks, through an `AskLimit` as `AskBlockNamePayload` has. A client asks for each file only once, so an ask inside the window is not dropped (as the name ask drops it) but waits in the player's queue, answered in turn as windows end; a repeat of one already waiting is not sent twice, and past 32 different files waiting an ask is dropped (no honest client has that many blueprints at once). The queue and the limit forget a player at logout, and everyone when the server stops.
- `PayloadGatesTest`: `BlueprintFilePayload` is off `NO_GATE` (the lint now holds it gated). `docs/design/ships-and-stations.md` (showing a blueprint).
- Tests: GameTest `BlueprintGameTests.aClientsAsksForFilesAreAnsweredOneAWindowEachOnce` (four asks in one tick, three of them different: one answered at once, then the others in order, the repeat not twice). Fault (every ask answered at once, the limit ignored): baseline green, caught ("answered at once: 4 of 4 asks").
- The waiting asks are a `PlayerCache` ("blueprint file asks"), forgotten at logout and emptied at the server's stop by the cache itself, as `PlayerCacheGuardTest` asks of every new sender (the first ship stopped on it after merging main); `PlayerCache.players()` (new) gives a copy of the players it holds asks for, which the server tick walks.
- Not seen in a client: a blueprint's hologram arrives as before; a second blueprint's up to half a second later.

## Decisions pending (for the owner)
- `n1212c-da-blueprint-file-limit` (decided alone, an implementation detail no player sees): one file per 10 ticks per player, a queue of at most 32 waiting files, rather than the name ask's 5 ticks and drop-all-but-last, since a client asks for each file once and would never ask again.

Known issues: none.
