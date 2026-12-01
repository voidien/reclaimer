## Extension point: the block data map rock_dust, so a pack's ore gives dust when it is ground (2026-12-01)
- Answers n1201a-x-pack-ore-dust ("Add the rock_dust data map", as recommended).
- **What changed:** what a block grinds to is now data, the block data map `void_reclaimer:rock_dust` (`api.dust.RockDust`). Each entry has a `kind` (a dust kind id) and a `yield` (a share of `drill.dustYield`, 1 when left out).
  - `Drilling` reads the entry in place of the `AsteroidBlock` class. A block with no entry gives no dust, as a pack's ore did before.
  - A pack's ore or rock with an entry now gives its dust to the drill, the laser and the Harvester.
  - A pack's block in `#void_reclaimer:rich_rock` with an entry now gets the rich multiplier too. Before, a block that was not one of our rocks lost it.
- **Nothing changes in play:** datagen writes an entry for every `AsteroidBlock` from the kind its constructor names, at yield 1.
- **Docs:** `docs/design/extension-points.md` has a new row for the map. The `asteroid_ores` row now says that a pack's ore with no entry grinds to nothing.
- **Tests:**
  - `AsteroidGameTests.aPacksOreGrindsToTheDustItsEntryNames` replaces `aPacksOreDoesNotDropForAHarvester`. The GameTest pack gives its dried-kelp ore carbon at yield 2. The Harvester grinds that ore and the player gains twice the drill's dust yield in carbon.
  - `AsteroidGameTests.everyAsteroidBlockGrindsToItsOwnKind` (new) checks that every asteroid block has an entry of its own kind at yield 1.
- **Faults (`tools/fault.py`, all 3 caught):**
  - `Drilling` reading `AsteroidBlock.dustKind()` in place of the map fails `aPacksOreGrindsToTheDustItsEntryNames` (0 carbon, not 2).
  - Dropping the entry's `yield` fails it too (1 carbon, not 2).
  - Bauxite's generated entry set to silicate fails `everyAsteroidBlockGrindsToItsOwnKind`.
  - Checked with the other two branches merged in on top of main 522994021: fastTest green, and the asteroid, mining-laser and cable GameTest classes passed (34 tests).

## Decisions pending (for the owner)
- I took one default alone. The map is the only place a dust kind is read from: there is no fall-back to the block's own kind when an entry is missing. A pack can therefore remove an entry to make one of our rocks give no dust, which a fall-back would have undone. Datagen writes every rock's entry, and `everyAsteroidBlockGrindsToItsOwnKind` fails if one is missing. To undo it, `Drilling` would read `AsteroidBlock.dustKind()` when a block has no entry.
