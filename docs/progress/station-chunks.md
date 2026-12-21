## 2026-12-21: A Station Core keeps its station loaded (`station-chunks`)

The owner's answer of 2026-12-21 (`n1221b-away-loading`): "A Station Core keeps its chunk and its drones' collect points loaded", with a config cap. This is the first part: the core's own chunk and ship.

- `station/StationChunks`: a NeoForge `TicketController` (`void_reclaimer:station`, registered on the mod bus). Every 100 ticks (spread by the core's place) a Station Core forces the world chunk it stands in, ticking, owned by its station id; aboard a ship it also holds the ship with Sable's ticket (`ShipTickets.hold`), which Sable saves. A station that moves takes its chunk ticket with it.
- New config `station.loadedChunks` (9; 0 = none, the old behaviour). This PR keeps one chunk at any number above 0, and the comment says so; the collect points, which the cap is for, come next.
- Let go: breaking the core releases its tickets at once (`StationCoreBlock.onRemove`). NeoForge saves the tickets, so a station is loaded again after a restart; a held station id that no loaded Station Core has for three checks in a row (300 ticks) is let go too, counted per level, so a station that crossed to Earth (its old ship removed with no `onRemove`) lets its deep-space chunk go.
- A core carried to another ship without its old ship being told (a split taking the heart's piece, a Docking Clamp letting a visitor go, a contraption) left Sable's hold on the old ship for good: each core's look now lets go of every hold its id has on a ship but its own (`ShipTickets.releaseElsewhere`), and the sweep and a break let go of all of them. Found by the review.
- `debug stations` adds "keeps N chunks loaded" to a core's row.
- Docs: `docs/design/ships-and-stations.md` (the Station Core), `docs/debug-commands.md`.
- Tests: GameTests `StationChunksGameTests.aStationCoreKeepsItsChunkLoadedUntilItIsBroken` (the core's own tick holds the chunk, still after the sweep), `aHeldStationWithNoCoreIsLetGo`; aero `StationChunksShipGameTests.aCoreAboardHoldsItsOwnShipAndLetsGoOfOneItLeft`.
- Review ideas for the owner: a read-only `debug tickets` command listing every saved `void_reclaimer:station` chunk ticket and every Sable hold with its holder, and whether a loaded core, relay or seat still owns it (on the page as `n1221f-idea-debug-tickets`). Not built: two cores with one id in a level (an old copy) take turns holding, one stays loaded; nothing leaks.

Not seen in a client: no new text a player reads but the debug line.

## Decisions pending (for the owner)
- `n1221f-station-chunks-cap` (a question, a config number): `station.loadedChunks` 9 by default; today any number above 0 keeps one chunk, so only 0 or not matters until the collect points are held.
- `n1221f-station-chunks-anchor` (decided alone): the Station Anchor keeps nothing loaded; only the Station Core, as the answer named it.
