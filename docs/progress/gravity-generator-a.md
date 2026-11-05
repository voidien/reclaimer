## Gravity Generator, PR A: the block
- **Done:** `station/GravityGeneratorBlock` and `GravityGeneratorBlockEntity`: a block on any face (`FACING` points away from what it is fixed to), lit while it runs on Forge Energy (`RelayPower`'s rules: a dark one waits for 20 ticks of energy), switched off by a redstone signal (`POWERED`).
  - Settings: a `GravityMode` (point or plane, a new fixed set), a radius (1 to `shipBlocks.gravityMaxRadius`, 64) and a strength (0 to 1 of normal gravity). They are kept with the block and sent to clients, which will move their own player by them.
  - Changing them: right-click reads it; a sneak-click with an empty hand steps the radius (4, 8, 16, 24, 32, 48, 64, then 96 and 128 if the config allows); Create's wrench swaps the mode.
  - Power: `space/GravityField.fePerTick`, a base plus more with the radius squared and the strength (config `gravityFeBase` 5, `gravityFePerRadiusSquared` 0.1, `gravityFeBuffer` 20,000).
  - The pull itself is pure math in `space/GravityField` (point and plane pulls, overlapping fields capped at normal gravity, the 30° rule for standing), unit-tested (`GravityFieldTest`). **Nothing pulls yet:** that is PR B.
- **Peripheral:** `GravityGeneratorPeripheral`: `isOnline`, `isPowered`, `get/setMode`, `get/setRadius`, `getMaxRadius`, `get/setStrength`, energy (`docs/CC_PERIPHERALS.md`).
- **Recipe:** Replicator, Blocks, Starship milestone, 90 / 60 / 30 / 60 dust and 120 s (placeholder price).
- **Tests:** `GravityGameTests` (power and running out, the redstone switch, placing on a face, the sneak-click, the wrench and the cost, settings through a save and to the client, an unknown saved mode) and `CCPeripheralGameTests.theGravityGeneratorIsAPeripheral`.
- **Placeholders:** textures `block/gravity_generator_face`, `_face_lit`, `_side` and `_back` (programmer art, listed in `docs/art/ASSETS.md`).
