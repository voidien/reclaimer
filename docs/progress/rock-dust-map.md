## Extension point: the block data map rock_dust, so a pack's ore gives dust when it is ground (2026-12-01)
- Answers n1201a-x-pack-ore-dust ("Add the rock_dust data map", as recommended).
- **What changed:** the dust a ground block gives is now data, the block data map `void_reclaimer:rock_dust` (`api.dust.RockDust`, its id `RockDust.MAP_ID`). Each entry has a `kind` (a dust kind id) and a `yield` (a share of `asteroids.drillDustYield`, 1 when left out).
  - Whether a block is ground stays with the block tags, as before. That means asteroid rock (`#void_reclaimer:asteroid_blocks`) under the drill or laser, and ore (`#void_reclaimer:asteroid_ores`) and rich rock (`#void_reclaimer:rich_rock`) under any tool that does not take ore whole. An entry never makes a block ground, and removing one never makes a block drop whole.
  - `Drilling` reads only the dust from the entry, in place of the `AsteroidBlock` class. A ground block with no entry gives no dust, as a pack's ore did before (row `n1201d-rock-dust-no-fallback`).
  - A pack's ore needs `#void_reclaimer:asteroid_ores` to be ground, and an entry to give dust. Its rock needs `#void_reclaimer:asteroid_blocks`.
  - A pack's block in `#void_reclaimer:rich_rock` now gets the rich multiplier too. Before, only our own rocks got it.
  - A `kind` that no pack registers (a typo, or a gone mod's kind) is never granted, so it can't count toward a `dust_kinds_held` milestone. The block is ground for no dust, the server warns once for each such kind, and the entry stays as loaded.
- **Nothing changes in play:** datagen writes an entry for every `AsteroidBlock` from the kind its constructor names, at yield 1.
- **Docs:**
  - `docs/design/extension-points.md` has a new row for the map, saying which tags decide grinding. The `asteroid_ores` row says a pack's ore needs that tag to be ground.
  - `docs/design/machines-and-materials.md`, "Mining", says where the dust comes from and which tags grind. It also no longer says the laser costs the drill's energy.
  - The `drillDustYield` config comment now names the entry's yield and kind (lang by `runData`).
- **Tests:**
  - `AsteroidGameTests.aPacksOreGrindsToTheDustItsEntryNames` replaces `aPacksOreDoesNotDropForAHarvester`. The GameTest pack gives its dried-kelp ore carbon at yield 2. The Harvester grinds that ore and the player gains twice the drill's dust yield in carbon.
  - `AsteroidGameTests.everyAsteroidBlockGrindsToItsOwnKind` (new) checks that every asteroid block has an entry of its own kind at yield 1, and is in `#void_reclaimer:asteroid_blocks`.
  - `aDrillGrindsAsteroidRockWithNoEntry` and `aHarvesterGrindsRichRockWithNoEntry` (new). The GameTest pack tags Packed Mud as asteroid rock and Mud Bricks as rich rock, with no entries. Both are ground, for no dust.
  - `aDustKindNoPackRegistersIsNotGranted` (new). The pack's Honeycomb Block names `void_reclaimer_test:no_such_dust`. The drill grinds it, and no kind is granted.
- **Faults (`tools/fault.py`, all caught):**
  - Grinding asteroid rock only when it has an entry fails `aDrillGrindsAsteroidRockWithNoEntry` ("the drill let asteroid rock with no rock_dust entry drop whole").
  - Rich rock only when it has an entry fails `aHarvesterGrindsRichRockWithNoEntry` ("the Harvester let rich rock with no rock_dust entry drop whole").
  - Granting a kind no pack registers fails `aDustKindNoPackRegistersIsNotGranted` ("an unregistered dust kind was granted: {void_reclaimer_test:no_such_dust=1.0}").
  - Before the review: `Drilling` reading `AsteroidBlock.dustKind()` in place of the map, and dropping the entry's `yield`, failed `aPacksOreGrindsToTheDustItsEntryNames`. Bauxite's generated entry set to silicate failed `everyAsteroidBlockGrindsToItsOwnKind`.
  - Checked with link-readers-tag and addon-drill-api merged in on top of main 1aacdbe17: fastTest green, and the asteroid, mining-laser and cable GameTest classes passed (38 tests).

## Decisions pending (for the owner)
- I took one default alone (Running row `n1201d-rock-dust-no-fallback`). The map is the only place a dust kind is read from: there is no fall-back to the block's own kind when an entry is missing. A pack can therefore remove an entry to make one of our rocks give no dust, which a fall-back would have undone. Datagen writes every rock's entry, and `everyAsteroidBlockGrindsToItsOwnKind` fails if one is missing. To undo it, `Drilling` would read `AsteroidBlock.dustKind()` when a block has no entry. Either way the tags, not the map, decide whether a block is ground.

## Ideas for the owner
- (n1201d-debug-rockdust) **A read-only `debug rockdust [block]`.** It would print the block's entry, its rich multiplier and whether the held tool grinds it. A pack maker could then see why a block gives what it gives without drilling it.
- (n1201d-rockdust-startup-log) **Log bad `rock_dust` data at startup.** That means entries that name an unregistered kind, and blocks that need a drill but have no entry. `registry/DatapackChecks` already warns like this for other ids, so a pack's typo would show before anyone drills.
