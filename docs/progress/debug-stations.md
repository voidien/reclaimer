## Debug: `debug stations` lists every station of a level (2026-11-12)
The owner's yes to idea i124 (`docs/approved-ideas.md`, "Debug tools"); struck there.
- `/void_reclaimer debug stations` (`debug/StationsReadout`): nearest first, each station's name, its heart's block id (a Station Core, a Station Anchor or an addon's heart), its blocks against the most it assembles (or "not assembled"), its Replicator speed, how many of its chest's slots are open, how far it is and whether the asker is in its reach (`station.range`). A station whose chunk has unloaded is given as the level's list last saw it.
- `Stations.hearts(level)`: the loaded hearts of a level, read-only, for the readout.
- Listed in `docs/debug-commands.md`.
- Test: `CoreChestGameTests.theCoresChestGrowsWithItsStation` reads the readout for a Core in the world and for the same Core assembled (50 blocks, from 5,000 blocks away).
