## Bench: three costs that grow with what a world holds (2026-12-01)
- Answers n1201a-g-low-tick-costs, its bench half (the sunlight half is `sunlight-cache`, the branch under this one): the audit named tick costs that grow with loose things, Relays and ghosts rather than with ships, and the bench had no case for any of them.
- **What changed:** three new cases in `gametest/ShipCostBench`, each in its own batch, each logging the usual `BENCH <case>:` lines (the tick, Sable's physics and the ship layer over 200 ticks) and taking away what it made:
  - `manyLooseThingsBench`: 300 loose items, two blocks apart so none merge, and 50 still debris rocks topped up each second (a rock lasts ten seconds). Every entity tick pays its field and black-hole lookups in `space/ZeroGravity`.
  - `twoHundredRelaysBench`: 200 lit Relay rows on the level's list round a body linked from a seat and wearing a Signal Mapper, so the Mapper's map, the link's signal graph and the jump visits all walk 200 Relays. The rows' blocks are far off and never loaded, so the level's sweep of gone Relays leaves them be; the rows come off the list when the case ends. `LinkSignalGameTests.linked` is now package-visible for it.
  - `twentyGhostedShipsBench`: 20 still decks of iron, 12 x 12 and two blocks thick, each with every other block of its top layer broken off aboard as on a chess board: 72 ghosts a deck, 1,440 in all, for the ghost sync. It fails if the decks were left any other count. A one-layer deck with rows broken out of it (a comb) was split by Sable into about 50 ships on later ticks, though every block left still touched the rest; on the chess board each block left stands on the full layer under it, and the 20 ships stay 20.
- **Docs:** `docs/debug-commands.md`, the `tools/gametest.sh main bench` row, names the three cases.
- **Tests:**
  - `fastTest` passed. The four cases (`quietSpaceBench` with the three) passed together, with no ship left loaded after any batch.
  - BENCH_NUMBERS
  - `tools/fault.py`, 1 of 1 caught: the chess board stepping three blocks, not two, failed `twentyGhostedShipsBench` with "the decks were left 960 ghosts, not 1440".

## Decisions pending (for the owner)
- None.
