## CC item 3, the Ore Prospector turtle upgrade: a turtle that scans for ore (2026-11-13)
The second of the CC track's turtle upgrades (the Mechanical Drill was the first). A turtle that carries our Ore Prospector module gets a peripheral on that side, so a script can find the veins a drill turtle then digs.

- **`compat/cc/ProspectorTurtleUpgrade`** (new): an `AbstractTurtleUpgrade` of CC's type `PERIPHERAL`, whose `createPeripheral` gives `Peripheral` (type `void_reclaimer:ore_prospector`) with `scan()` and `getRange()`. `scan()` is `OreProspector.scan` (the same marking a body's prospector HUD uses: the nearest block of each ore, through rock, loaded chunks only, nearest first) from the turtle, as tables `{ x, y, z, block, distance }`. On a vessel it scans from the vessel's place in the world (`Ships.worldCentre`), and a turtle in a plot with no vessel reads nothing. **`compat/cc/ProspectorReadings`** (no CC class) builds the tables, so they can be unit tested.
- **`CCCompat.registerUpgradeTypes`** (new, on the mod bus from `VoidReclaimer`, only when CC is loaded): registers the type `void_reclaimer:ore_prospector` in CC's registry of turtle upgrade types (`ITurtleUpgrade.typeRegistry()`), which a datapack entry names.
- **Data:** `data/void_reclaimer/computercraft/turtle_upgrade/ore_prospector.json` (`{ "type": "void_reclaimer:ore_prospector", "item": "void_reclaimer:ore_prospector" }`); lang `upgrade.void_reclaimer.ore_prospector.adjective` ("Prospecting", datagen). The upgrade item is the existing module, so the recipe and the Replicator price are the module's own.
- Tests: `ProspectorReadingsTest` (unit: the offsets, the id, the distance from the viewpoint, the order) and `CCTurtleGameTests.aTurtleWithTheOreProspectorScansTheOreAroundIt` (a real CC turtle, the upgrade from CC's registry, the peripheral on its left, two ores beside it at the right offsets and distances, the nearer first, and a mined ore gone from the next scan).
- Docs: `docs/CC_PERIPHERALS.md` ("Turtle upgrades"), the item's line in `docs/design/ships-and-stations.md`.

### Decisions pending (for the owner; defaults taken alone)
- **The upgrade is the existing Ore Prospector module, one per turtle**, as the drill is, rather than a new item. The other way: a cheaper "Prospector Probe" item for turtles only.
- **A turtle's scan costs no energy and has no cooldown**, since a turtle has no energy meter and a body's prospector pings once a second only to save the network. A script that scans in a loop reads the real blocks each time (`scan` is on the main thread, one call a tick at most, as every CC call). The other way: a delay between scans, or a fuel cost.
- **The range is the body prospector's** (`prospectorRange`, 128), without the Mind's Eye doubling, which is a relic of the player's.
- **Offsets are in world axes** (x east, y up, z south), not in the turtle's facing, so a script turns them with `turtle.getFuelLevel`-free arithmetic of its own (it knows its facing from `gps` or its own moves). The other way: forward, right and up from the turtle's facing (`ITurtleAccess.getDirection`), which is how a turtle's own moves read.

### Ideas for the owner
- The same `scan()` could be the survey scanner block of the CC track (item 12) and a pocket computer upgrade; the table is already built apart from CC.
