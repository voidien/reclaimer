## bh-take-near-ship: a black hole taking a vessel looks for what is aboard near it, not through the whole level (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L156. When the edge took a vessel, `BlackHoleShips.take` looked through every entity in the level (`level.getAllEntities()`) for those aboard it: rare, but a level with many mobs, items or drones paid for all of them at once.

- **`BlackHoleShips.take`.** It looks only at the entities whose boxes meet the vessel's world box grown by `NEAR` (32 blocks), at those in the vessel's own plot chunks (a Create seat's entity stands there, in plot coordinates, and a mob riding it with it: the first try left the plot out and the test's seated cow stayed behind; a box search over the plot's chunks did not find it either, since a plot's entity sections are not counted as accessible, so they are read chunk by chunk from the level's section storage, as Sable reads them when it removes a vessel, through two new accessors, `ServerLevelEntitiesAccessor` and `EntitySectionManagerAccessor`), and at every body held in a frame in the level (`Holds.held`), since a field aboard holds a body out past its hull. Each still goes through the same `aboard` test (seated at its Helm, standing on it or riding on it by Sable's tracking, or held in its frame), so who goes with the vessel is unchanged for all but one: a mob or item Sable still tracks to the vessel more than 32 blocks off it, which went with it before and now stays (Sable keeps tracking one that stepped or jumped off for a while; 32 blocks is well past a jump).
- Known issues: L156 deleted.
- **Test.** `BlackHoleShipGameTests.theCrewGoWithTheVesselTheEdgeTakes` (its cow on a Create seat now found through the plot) gets a third cow, held in the vessel's frame 40 blocks off its side on a block of the world's (its chunk forced for the test): taken with the vessel like the others.

Faults caught: FAULTS.

Not seen in a client: no text changed; who is taken is read in the GameTest.

## Decisions pending (for the owner)
- None.
