## Room air, PR 2: a closed room's air and the Air Vent (2026-12-26, branch `room-air`)
- **The Air Vent** (`hull/air/AirVentBlock`): a plate for any face inside a closed room. A pipe or a tank behind it fills the room with oxygen or carbon dioxide, 100 mB a block when full, or drains it. Create's wrench and a computer set what it does; set to one gas it is the filter. It shuts the hole its own pipe goes through. Unlocked at Diversified.
- **Who holds the gas:** each millibucket is held and saved by one vent, the one that let it in, and a room's air is the sum of its vents' shares, worked out when asked. The plan said "one saved record a room"; there is none, because a second place that says how much there is, is what gas gets doubled or lost through. So:
  - two vents in a room: one air, one brim; gas let out leaves the vent's own share first, then the others';
  - a vent broken: its share goes to the nearest vent it can reach; the last vent broken, or the last one loaded, takes its share with it; a new vent starts with none;
  - two vents on one pump's pipe: what a vent promises the pipe in a tick it takes, even past the brim, so the pipe loses none (the review found it lost some); once, and that tick only;
  - rooms joined: the airs add up. A room split: each side has what its own vents hold; a side over its fill keeps it and takes no more; a side with no vent has none;
  - part of the room not loaded, or a hole in it: nothing goes in or out, each vent keeps its share;
  - lifted aboard a vessel, docked, let go or set down: the shares travel with their vents. The vent is empty when Sable takes the old block away, and a moved block hands nothing on: two guards, either is enough;
  - a restart: each share is in its own chunk, and none is moved between chunks as the room is found again.
- **Goggles:** what it is set to, the room's size and fill, each gas in mB and percent, how many vents share it; or that it is not closed and where the hole is, or that part of it isn't loaded. The hole is the block most shut in at its sides on the way from the vent to open space (`RoomWalk.hole`); a room over 4096 blocks may name an inner doorway, so the line says that too.
- **Computers:** `getAir()`, `getMode()`, `setMode(mode)`. To make room in the help index (47,984 of 48,000 characters) the first sentence of five functions of the Airlock Panel and the Intake was cut in two; no fact went.
- **`debug air`:** each room nearby and each vent's own share, its next look and what the last one cost.
- **Looks:** one vent looks for its whole room every 100 ticks, less often while it is not closed. A new wall or hole is noticed within 5 seconds.
- Nothing grows, breathes or runs differently: nothing reads a room's air yet. No body is touched.
- Placeholders: the model `block/air_vent` (made in code, model kit) and the recipe prices.

Tests: `AirVentGameTests` (10 and a restart pair; two vents on a real pump's pipe with every mB counted each tick, and one drained by a pump), `RemovalPathsGameTests.aRoomKeepsItsAirAboardAStationAndBack` and `aVentLiftedAboardLeavesNoAirBehind` (aero), `CCPeripheralGameTests.theAirVentIsAPeripheral`, `AirSharesTest`, `RoomWalkTest.theHoleInAWallIsNamed`.

Seen to fail (before the review's fix, commit 0229e2ace5): 4 of 4 unit faults and 12 of 14 GameTest faults, among them the brim, gas lost or made between tank and room, the share of a broken vent, a vent that isn't loaded, a hole, and the restart. Two were missed, each twice:
- "A look tells only the vent that made it": the test placed both vents in one tick, so each looked for itself. The test now places the second one later.
- "A vent is not emptied as a vessel lifts it": Sable also takes the block away as a moved one, for which nothing is handed on, so one guard covered for the other. `aVentLiftedAboardLeavesNoAirBehind` is new, and its fault breaks both guards.

After the fix, on the code as it is: every test here passed again (11 main, 2 aero, the restart pair, `fastTest`; `runData` changed nothing), and 7 of 7 GameTest faults were caught, the two above among them: no promise kept (3 mB gone at the brim), a promise kept twice, one kept a tick later, half of what a pump draws taken from the room, a later vent not told to the first, a wall that parts no shares, and both guards gone as a vessel lifts a vent (30 aboard and 30 left behind). The other faults caught before the fix were not run again.

As a vessel with a room aboard docks and is let go, the room keeps its air, each vent its own share (`RemovalPathsGameTests.aRoomKeepsItsAirAsItsVesselDocksAndLeaves`, aero, 2026-12-26). Seen to fail with the shares not read back. It does not see both guards gone, as no vent stays behind when a vessel docks: `aVentLiftedAboardLeavesNoAirBehind` does.

No test for: which of three vents is the "nearest" that takes a broken one's share; that a wall or hole is noticed within 5 seconds (the tests only wait for it); the 10 ticks between looks others ask for.

Known issues: `air-vent-open-room-looks`.

Client look: a vent on a room's back wall with a tank of oxygen behind it filled 26 blocks to 2,600 mB; the wrench's four modes with their messages; with a pane of the front out, its goggles name the hole and what is kept, and closed again it is full. Not seen: carbon dioxide, and a vent on a pipe.

Left for the later PRs of room air: leaks and airlocks (3), growth (4), the machines' carbon dioxide (5), final model, sound and Ponder scene (6). Refs: `/home/void/Projects/reclaimer-audit/solo-1225/room-air-plan.md`; `docs/design/ships-and-stations.md`, "Room air".

## Decisions pending (for the owner)
- (n1226x-air-shares) **Who holds a room's air.** Built: each vent holds what it let in, and the room's air is their sum; no record of the room. Breaking the last vent of a room loses its air. The other way: a record that stays with the room's place while no vent is there.
- (n1226x-air-over-full) **A room made smaller, or two joined, with more air than it holds** keeps it all and takes no more until it is under its fill again. The other way: the rest is lost.
- (n1226x-air-not-closed) **A room with a hole lets no air out through its vents either**, only keeps it, until leaks come (PR 3). The other way: a vent may still save what is left into a tank.
- (n1226x-air-numbers) **Numbers:** 100 mB a block is the plan's; a vent moves 20 mB a tick from or to a tank right behind it (`roomAir.ventRate`), a pipe at its pump's speed.
- (n1226x-air-price) **The vent's price** is the Airlock Panel's: 4 and 2 dust and a plate, at Diversified; or crafted from a Hull Grille and a Fluid Pipe.
- (n1226x-air-modes) **What the wrench goes through:** fill, drain both (oxygen first), drain oxygen, drain carbon dioxide. It does not turn the vent; to turn it, break and place it.
- (n1226x-air-names) **Names a computer and the settings use:** `getAir`, `getMode`, `setMode`, `roomAir.fullPerBlock`, `roomAir.ventRate`.
- (n1226x-air-event) **No event for addons yet:** one for a room's air changing comes with the leaks, when there is something to react to.

## Ideas for the owner
- (n1226x-i-debug-fluids) **`debug fluids`:** a read-only census of each fluid in the tanks and vents nearby, with the change since the last call. It would show at once where a fluid is lost or made, which the review of this PR had to work out by reading.
