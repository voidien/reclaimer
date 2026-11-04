## Stones, ice and snow in the asteroids
- 21 asteroid blocks, from the owner's list of 2026-11-04 and their pick of "asteroid versions": granite, diorite, andesite, tuff, calcite and deepslate; Create's asurine, veridium, limestone, crimsite, ochrum, scoria and scorchia; TFMG's bauxite, galena, lignite and sulfur; and clear ice, Packed Ice, snow and Powder Snow. One table, `ModBlocks.STONE_TYPES`, drives the blocks, items, models, loot, tags, names and veins.
- Each is drawn with the real block's texture, so there is no new art. It follows asteroid rules: only a drill, laser or the Harvester breaks it; a drill grinds it to its kind's dust; the Harvester takes it out as the real block, and Powder Snow as a Powder Snow Bucket. The vanilla ice is "Asteroid Clear Ice", as `asteroid_ice` is the ice rock itself.
- Veins are blobs in the rock of their kind, 2 to 5% each. Datagen vouches for Create's and TFMG's textures, which its file check can't see in their jars.
- `AsteroidGameTests.eachAsteroidStoneDropsTheRealBlock` (kind, rules, drop and vein for every row), fault-checked on the rules tag. Checked in the client: all 21 draw, none missing its texture.

## Decisions pending (for the owner)
- **Stone veins:** 2 to 5% of the rock each, by kind: about a fifth of a silicate asteroid is other stone. A vein that sorts first by block id wins a cell, so a stone can shade a few ore cells.
- **Powder Snow:** the Harvester gives a Powder Snow Bucket, with no empty bucket spent, so each is a free bucket's iron.
