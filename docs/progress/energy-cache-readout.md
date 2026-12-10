## Debug: debug energycache reads a power block's neighbour energy cache (energy-cache-readout)

2026-12-10, a read-only debug command under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1202a-energy-cache-readout

## What was built
- `/void_reclaimer debug energycache <pos>` (`debug/EnergyCacheReadout`): a Solar Panel's, Wired Plate's or Hull Battery's `energy/NeighbourEnergy`: built or not (at which tick, for this level or another), the tick it is next built afresh, each side it holds a cache for with the handle the cache gives beside the one the level gives now ("the same", or the level's marked STALE: what a mod that forgets to invalidate leaves until the five-second rebuild), then the sides looked up straight or never asked. Any other block says it keeps no cache.
- `NeighbourEnergy` gains read accessors (`builtAt`, `builtFor`, `cachedSides`) and an `Owner` interface the three block entities now implement (their `neighbourEnergy()` was already there), so the readout finds the cache without naming blocks. Reading a side's cache asks it as the owner would; nothing else changes. No gameplay, save or network change.
- Row in `docs/debug-commands.md`; the backlog line is gone.

## Tests
- `EnergyCacheReadoutGameTests.debugEnergyCacheShowsTheEastHandleAndMarksASilentSwapStale` (main suite): a Solar Panel beside a Charging Pad reads as built, with its next rebuild, the east side holding the pad's handle "the same" as the level's and east not among the uncached sides; a pad swapped into the chunk with nobody told (as `NeighbourEnergyGameTests` does) reads STALE; the caches dropped read "not built"; the block above, air, keeps no cache.
- Faults (`tools/fault.py`, run by `tools/ship.sh --faults` in its hold, which stops the ship on one not caught), 3 of 3 caught: no cached side read, the level's handle never compared (a silent swap not marked stale), the next rebuild read from the build tick.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the readout finds its block through a small `NeighbourEnergy.Owner` interface rather than naming the three block entities, and a handle of the same class but another object is marked STALE with a note that a block making its handle anew at each ask reads so too.

Not seen in a client: chat lines of a debug command only, read by the GameTest.
