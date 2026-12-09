## Asteroids: glowing crystal clusters grow on new rock (2026-12-08, asteroid-crystals)

- The ambience plan's `asteroid-crystals` (IDEA-007, the owner's answer n1207d-crystals: "glowing clusters: light and some dust"). Four new blocks, `crystal_silicate`, `crystal_ice`, `crystal_carbon` and `crystal_metallic` (Silicate, Ice, Carbon and Metallic Crystal Cluster; light 5; a cross model in the middle of the cell; placeholder art), one per built-in dust kind, as `ModBlocks.asteroidBlock(kind)` picks the rock (another kind gets silicate).
- `asteroid/AsteroidCrystals` (config-free) says whether an empty cell grows one: a share `asteroids.crystalShare` (0.004) of the cells against the body's rock, drawn from the body's seed and the cell alone, so every chunk a rock spans agrees. `AsteroidChunkGenerator.fillAsteroids` now looks one cell past each body and sets a crystal of the body's kind there; a body made later that fills the cell takes it. Only new chunks get them: rocks already made keep what they have. Drifting rocks are filled by the same code, so they grow them too.
- A crystal is an `AsteroidBlock` (`AsteroidCrystalBlock`) and is in `#void_reclaimer:asteroid_blocks`, so a drill grinds it, the Harvester takes it whole, a tug takes it with its rock and a black hole tears it. Its `rock_dust` entry has yield 2 (`AsteroidBlock.dustYield()`, which datagen now writes for every asteroid block; the rock's stays 1). No block entity, so no CC peripheral and no screen; no recipe (found, not made).
- Tests: `AsteroidCrystalsTest` (unit): crystals only in empty cells touching rock, the share within a tenth of 0.01 over 200 seeds, a share of 0 grows none, the same seed the same crystals and another seed others. `AsteroidGameTests.aDrilledCrystalGivesItsKindsDust` (an ice crystal glows 5 and grinds to twice the drill's yield of ice dust, no other kind) and `crystalsGrowOnlyAgainstTheirRock` (a generated chunk of a large rock at a share of 0.05: at least 3 crystals, each against its body's rock of its kind; at 0, none; batch `crystal_share_config`).
- Seen to fail: FAULTS_RESULT
- Docs: `docs/design/machines-and-materials.md` ("Crystals"), `docs/art/ASSETS.md` (four placeholders), the config comment.
- Not seen in a client yet: the crystals' look, glow and names on a new rock, for the stretch's batch client check after the merge (fly to rocks in chunks not made yet).
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-crystal-names) New names: "Silicate Crystal Cluster", "Ice Crystal Cluster", "Carbon Crystal Cluster" and "Metallic Crystal Cluster". Default: these names, until changed.
- (n1208k-crystal-numbers) Numbers: light 5 (an amethyst cluster's), twice a rock block's dust when ground, and a share of 0.004 of the cells against a rock (about 5 on a rock of radius 10, 0 or 1 on a small one, 80 on a giant). Default: these, until changed.
- (n1208k-crystal-config) Config id: `asteroids.crystalShare` for that share. Default: this id.
- (n1208k-crystals-are-rock) Gameplay rule and tag: crystals are in `#void_reclaimer:asteroid_blocks`, so only a drill or the Harvester breaks one, a tug takes it with its rock and a black hole tears it, like the rock it grows on. Default: this; the other choice is a tag of their own any tool breaks.
- (n1208k-crystal-look) Art: a non-directional cross of spikes in the middle of the cell (it grows on any face, so a facing would need a state). Default: this until the art pass; the other choice is a facing like vanilla's amethyst cluster.
