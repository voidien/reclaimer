## Bench: three costs that grow with what a world holds (2026-12-01)
- Answers n1201a-g-low-tick-costs, its bench half (the sunlight half is `sunlight-cache`, the branch under this one): the audit named tick costs that grow with loose things, Relays and ghosts rather than with ships, and the bench had no case for any of them.
- **What changed:** three new cases in `gametest/ShipCostBench`, each in its own batch, each logging the usual `BENCH <case>:` lines (the tick, Sable's physics and the ship layer over 200 ticks) and taking away what it made:
  - `manyLooseThingsBench`: 300 loose items, two blocks apart so none merge, and 50 still debris rocks topped up each second (a rock lasts ten seconds). Every entity tick pays its field and black-hole lookups in `space/ZeroGravity`.
  - `twoHundredRelaysBench`: 200 lit Relay rows on the level's list round a body linked from a seat and wearing a Signal Mapper, so the Mapper's map, the link's signal graph and the jump visits all walk 200 Relays. The rows' blocks are far off and never loaded, so the level's sweep of gone Relays leaves them be; the rows come off the list when the case ends. `LinkSignalGameTests.linked` is now package-visible for it.
  - `twentyGhostedShipsBench`: 20 still decks of iron, 12 x 12 and two blocks thick, each with every other block of its top layer broken off aboard as on a chess board: 72 ghosts a deck, 1,440 in all, for the ghost sync. It fails if the decks were left any other count. A one-layer deck with rows broken out of it (a comb) was split by Sable into about 50 ships on later ticks, though every block left still touched the rest; on the chess board each block left stands on the full layer under it, and the 20 ships stay 20.
- **Docs:** `docs/debug-commands.md`, the `tools/gametest.sh main bench` row, names the three cases.
- **Tests:**
  - `fastTest` passed. The four cases (`quietSpaceBench` with the three) passed together, with no ship left loaded after any batch.
  - The numbers on the Omen (main 522994021 with `sunlight-cache` merged in), the tick's mean and worst over 200 ticks: `quiet` 0.32 ms and 1.31 ms; `loose 300 items 50 rocks` 2.14 ms and 15.38 ms, with Sable at 0.10 ms, so nearly all of it is the entities; `relays 200` 0.98 ms and 3.84 ms, with no ship; `ghosts 20` 1.43 ms and 4.01 ms, of which Sable takes 0.31 ms and the ship layer 0.25 ms for the 20 ships themselves. So the loose things cost the most, about 1.8 ms over a quiet tick, and the 200 Relays about 0.7 ms. `debug tickcost` can now split those between our handlers.
  - `tools/fault.py`, 1 of 1 caught: the chess board stepping three blocks, not two, failed `twentyGhostedShipsBench` with "the decks were left 960 ghosts, not 1440".

## Ideas for the owner
- (n1201d-loose-things-tickcost) **Run `debug tickcost` over the loose-things bench case**, the costliest (about 1.8 ms over a quiet tick), to see how much is `ZeroGravity`'s per-entity field and black-hole lookups; its 15 ms worst tick is probably the first after the spawn. (The helper of bench-tick-cases.)
- (n1201d-gametest-log-prev) **`tools/gametest.sh` keeps the previous log as `build/gametest-main.log.prev`**, so bench numbers survive a fault run in the same heavy ticket (a fault run overwrote them once here). (The same helper.)
- (n1201d-sable-split-flat-deck) **Check whether real ships with broken-out rows split as Sable split a one-layer ghosted deck**: a one-layer comb of broken rows became about 50 ships on later ticks though every block left touched the rest. Worth a known-issue check in play. (The same helper.)

## Decisions pending (for the owner)
- None.
