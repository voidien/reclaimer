## 2026-11-16: asteroid veins grow richer far from spawn
An approved fill-in (the Space Engineers answers, `docs/design/plans.md`, "Ores: veins grow richer the further out"; on the audit's free list of 2026-11-13).

- **The rule:** `AsteroidVeins.richness(distance, from, doubleAt, most)`: a body within `asteroids.veinRicherFrom` (2,000 blocks across from spawn) is as before; further out its veins fill more of the rock, twice their share at `veinRicherDoubleAt` (12,000), in a straight line, and no more than `veinRicherMost` (2) times it. It goes by the body's middle, so a body reads the same from every chunk. `AsteroidChunkGenerator.veinRichness(field, body)` reads the config.
- **A vein's own weight:** the `asteroid_vein` registry gains `richer_far` (0 to 4, default 1; `AsteroidVein.richerFar`, the old six-part constructor kept for addons). `AsteroidVeins.share(vein, richness)` is its share times `1 + (richness - 1) * richer_far`, all the rock at most. The mod's stones, ice and snow have 0 (building blocks, not riches); the ores, rich rock and Void Alloy 1. Only the stones' generated JSON changed (`"richer_far": 0.0`); a pack's vein without the field follows the config.
- **Same noise, lower bar:** a richer body keeps every ore block a poorer one would have and adds more around it. Only rock not yet generated changes; the showcase's made-up rocks stay as near spawn.
- **Tests:** `AsteroidVeinsTest` gains `veinsGrowRicherFromTheirStartToTheirMost`, `aVeinsRicherFarSaysHowMuchRicherItGrows` and `aRicherBodyHasMoreOreWhereThePoorerOneHadIt` (about twice the ore at twice the richness, every poorer ore block kept, a stone unmoved). GameTest `AsteroidGameTests.veinsAreRicherFarOut`: with the config making every rock twice as rich, the generator writes more than 1.5 times the ore into a body's middle chunk, each block as the field says at each richness, the test pack's emerald vein (now `richer_far` 0) unmoved, and the mod's granite reads 0. `veinsAreWhereTheFieldSays` now predicts with the body's richness (its body lies about 2,190 blocks out).
- **Faults seen to fail:** the generator passing richness 1 fails the GameTest on "twice as rich, at BlockPos{x=48, y=-97, z=2192} the field says rich_asteroid_silicate and the chunk has" plain rock; the codec reading `richer_farx` fails it on "the test pack's vein didn't load with richer_far 0"; `share` ignoring `richer_far` fails two unit tests ("a stone moved", "richer_far 0 fills the same everywhere") (`tools/fault.py`, 3 of 3 caught).
- Docs: `docs/design/machines-and-materials.md` ("Richer far out"), `docs/design/extension-points.md` (`asteroid_vein` row), `docs/design/plans.md` (the SE answers and the fill-ins line).

## Known issues
- None new.

## Decisions pending (for the owner)
- **Richer veins, how much and where (default taken alone, 2026-11-16):** as before within 2,000 blocks of spawn, twice the ore at 12,000, no more than twice (`asteroids.veinRicherFrom`, `veinRicherDoubleAt`, `veinRicherMost`). Other choices: start at spawn itself; three times at most; richer by step at set distances.
- **Richer veins, what "richer" means (default taken alone, 2026-11-16):** more of the rock is ore (bigger lumps), the ore blocks themselves unchanged. Other choices: the same ore but more dust or raw ore per block; or new rarer ores only far out.
- **Richer veins, which veins (default taken alone, 2026-11-16):** every ore, rich rock and Void Alloy grow richer; stones, ice and snow do not. Other choice: Void Alloy stays as rare everywhere (its `richer_far` 0).
- **Richer veins, by distance across (default taken alone, 2026-11-16):** distance from spawn is measured across (x and z), as wrecks are, not up and down. Other choice: straight-line distance.

## Ideas for the owner
- None new.
