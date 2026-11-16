## 2026-11-16: the Ore Prospector says which way a turtle faces, and `mine` goes by it
The owner answered the Running page's row `n1115m-mine-compass` ("The mine program asks the game which way the turtle faces") as recommended: add `getFacing()` to the Ore Prospector, and let `mine` use it when it is there.

- **`getFacing()`** (`ProspectorTurtleUpgrade.Peripheral`, a Lua function, free): `"north"`, `"east"`, `"south"` or `"west"`, in the world axes the marks of `scan()` are in (x east, z south; north is −z), or nil. It reads the turtle's own direction (`ITurtleAccess.getDirection()`). On a vessel it turns that direction by the vessel's orientation (`Ships.orientation`), since the marks are from the vessel's place in the world and a plot-frame word would be wrong on a vessel turned on its side; a vessel turned more than about 18 degrees off every compass way (`ProspectorReadings.COMPASS_ALIGNMENT`, 0.95 of the length along one axis) gives nil, as does a way up or down, so the program falls back to what it did before.
- **`mine`:** the game's word is read once, before the turtle moves. It wins over a word typed, and the turtle says so when they differ ("It faces east, not as told: going by the game."). Where the function is missing (an older prospector, a pack that replaced it) or gives nil, the typed word is used, and without one the turtle takes the one step and scans again, as before. The turtle that needs no word needs no step either, so it spends a scan and a step's worth of fuel less.
- **Tests:** `ProspectorReadingsTest` (the four words, a way near an axis named, 45 degrees and up and down and none not); `MineProgramTest` (the game's word needs no word and no step, and spends less fuel than the step; it wins over a typed word and says so, and says nothing when they agree; a nil from the game or no function keeps the typed word and the step); `CCTurtleGameTests.aTurtleWithTheOreProspectorScansTheOreAroundIt` (a real turtle turned each way says that word and burns no fuel). `docs/CC_PERIPHERALS.md` lists the function and `ShippedProgramsTest` holds `mine` to the functions the prospector offers.

## Known issues
- The vessel case is read from the vessel's orientation and is not covered by a GameTest (it needs a vessel with a turtle on it, turned). The pure compass step is unit tested.

## Decisions pending (for the owner)
- Two defaults taken alone, both easy to turn round: (1) the game's word wins over a typed word, and the turtle says so; (2) a vessel turned more than about 18 degrees off every compass way gives nil rather than a nearest guess, so `mine` falls back to a typed word or the one step. A nearest-axis guess would be wrong by up to 45 degrees there, and a wrong word sends the turtle the wrong way.

## Ideas for the owner
- `getFacing()` could be on the Survey Scanner and the other turtle upgrades too (a Drilling Turtle that digs "ahead" in a world word). Not built; nothing asks for it.
