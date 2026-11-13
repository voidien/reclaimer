## CC item 12, the Survey Scanner: a block that lists the ore in reach to a computer (2026-11-13)
The CC track's Survey Scanner: a plain block (the `new-block` skill) whose peripheral is the Ore Prospector's reading as a list, so a scanner plus Drilling Turtles and Prospecting Turtles make a full mining loop.

- **`SURVEY_SCANNER`** (new block and item, no block entity, no power, like the Sky Sensor): registered, in the creative tab, a cube with a placeholder texture (the Tether Anchor hue-shifted to a lime ring), loot `dropSelf`, mineable with a pickaxe, `#void_reclaimer:salvageable`, a Replicator recipe (placeholder price 40/30/20/30 dust, milestone Expansion, as the Ore Prospector module), lang name and description (datagen).
- **`compat/cc/SurveyScannerPeripheral`** (new, type `void_reclaimer:survey_scanner`): `scan()` (main thread: `{ x, y, z, block, distance }` tables built by `ProspectorReadings`, offsets in world axes from the scanner, a scanner on a vessel scanning from the vessel's place in the world), `getRange()` and `getLimit()`. Attached through the block capability in `CCCompat`.
- **`OreProspector.survey(level, from, range, limit)`** (new): every `#void_reclaimer:prospected` block in reach nearest first, up to `limit`. A bounded max-heap keeps the nearest `limit`; sections are visited nearest first and the visit stops at the first section lying no nearer than the farthest kept, so a long list in a small cluster opens few sections. The module's own `scan` is untouched.
- **Config:** `surveyLimit` (64, 1 to 512) in the asteroid group beside `prospectorRange`.
- Tests: `CCSurveyScannerGameTests.aSurveyScannerListsEveryOreInReachNearestFirst` (the peripheral through CC's capability, four ore blocks of three kinds, two of the same kind both listed, plain rock not listed, the order and offsets and distances, the limit keeping the nearest, the range cutting, and a mined ore gone).
- Docs: `docs/CC_PERIPHERALS.md` ("Survey Scanner"), the item's line in `docs/design/ships-and-stations.md`, `docs/art/ASSETS.md` and `assets.csv` (the placeholder texture).

### Decisions pending (for the owner; defaults taken alone)
- **The scanner lists every ore block, not the nearest of each kind** (the module and the Prospecting Turtle mark one a kind). A mining loop needs the next block to dig, and a list of 64 from the nearest outward gives it. The other way: the same marks as the module, or a scan for one named ore.
- **No power and no cooldown**, like the Sky Sensor and the turtle's prospector. A script scanning in a loop reads the real blocks each time (one call a tick at most, as every CC call). The other way: an energy cost per scan, or a cooldown of a few seconds.
- **Reach is the body prospector's** (`prospectorRange`, 128, no Mind's Eye doubling) and the list is capped by the new config `surveyLimit` (64). The other way: its own range.
- **Price and milestone are placeholders** (40/30/20/30 dust, Expansion): the Ore Prospector module's price and milestone. The other way: a milestone of its own, or dearer, so the module comes first.
- **The texture is a placeholder** (the Tether Anchor hue-shifted).
