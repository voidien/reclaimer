## 2026-11-19: the Ore Prospector's `getFacing` on a turned vessel (CC track)
`docs/known-issues.md` carried an item from "The Ore Prospector says which way a turtle faces" (2026-11-16): the facing of a turtle aboard a turned vessel had no GameTest. `getFacing()` (`ProspectorTurtleUpgrade`) gives the way the turtle faces in the world: the turtle's own direction in the vessel, turned by the vessel's orientation (`Ships.orientation(ship).transform(way)`), then named by `ProspectorReadings.compass`, which names a way only when it lies within about 18 degrees of a compass axis. `ProspectorReadingsTest` pins the words for a way; nothing had run the vessel's turn through a real turtle. This is that test. Tests and docs only; no game code changes, and the first run passed with the words worked out from the turns beforehand.

- **The test.** `aTurtlesProspectorSaysWhichWayItFacesInTheWorldWhenItsVesselIsTurned` (`CCTurtleGameTests`, default batch, X 522 100): a real CC `turtle_normal` stands on a deck assembled as a vessel (`HeldDecks.build`), the Ore Prospector on its left side. The vessel is teleported through seven turns with `RigidBodyHandle.teleport`, the turtle turned in it with `setDirection`, and four ticks after each the test checks that the vessel did turn (its pose is the turn asked for), that the turtle faces the way set, and what `getFacing()` says:

  | the vessel's turn | the turtle faces in it | `getFacing()` |
  |---|---|---|
  | none | north | `north` |
  | a quarter turn about its up, to the left | north | `west` |
  | the same quarter turn | east | `north` |
  | a half turn | north | `south` |
  | a quarter turn the other way | north | `east` |
  | 35 degrees | north | nil (between two ways) |
  | tipped on its side (a quarter turn about its right) | north | nil (the turtle then points up) |
- **Not a program on the turtle's computer.** The test calls the peripheral's `getFacing()` on the turtle's peripheral directly, not a Lua program on a running computer: the method is a plain call with no wait (it costs nothing), so a real computer would add real time and no more truth. The turtle is found by its block entity (a class ending `TurtleBlockEntity`, its `getAccess()` called by reflection, since that class is CC's own and not part of its API), so it is the same object CC's own turtle code holds.
- **Fault check.** 8 faults with `tools/fault.py`, cold, all caught by this test.
  - *Game code:* the vessel's turn left out of `getFacing()` (a turned vessel says the way it started); the turn applied backwards (`transformInverse`: the quarter turn says east for west); the check for a vessel turned round (`ship != null` to `ship == null`); the alignment bound `COMPASS_ALIGNMENT` 0.95 loosened to 0.5 (the 35 degree turn then names a way); the north and south words swapped; the east and west words swapped.
  - *Test side:* the turtle not turned in the vessel (`setDirection` always north: the east case fails); the vessel not turned (the test's own check that it did turn fails).
- **Docs.** The known-issues item is deleted; `docs/CC_PERIPHERALS.md` (the `getFacing()` row of the Ore Prospector) says it is run on a real turtle aboard a turned vessel.
- Not seen in a client: nothing a player sees on a screen changes.
