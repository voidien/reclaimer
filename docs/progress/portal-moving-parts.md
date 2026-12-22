## 2026-12-21: What a vessel's bearings and pistons move crosses the portal with it (`portal-moving-parts`)
- A vessel through the Atmospheric Portal lost every block that a Create bearing, piston, pulley or gantry aboard was moving. Such blocks are an entity while they move, which Sable deletes with its vessel; the crossing copies blocks only.
- Now they are set down as blocks of the vessel, at rest, before it crosses (`ship/MovingParts`), so they come through with it. The machine is told where it is one of Create's own kinds (Aeronautics' propeller bearings are bearings), so it is not left thinking it still turns something.
- Set down they may reach past the hull, so the gate's fit is asked again: a vessel too big for the gate that way bumps with the usual line.
- The pilot's line then says so: "The vessel came through the portal, its moving parts set down at rest."
- A vessel turned back after the parts were set down (too big with them, or the far side blocked) keeps its blocks, at rest: its machines have to be started again.
- Tests: `ShipPortalGameTests.whatABearingAboardTurnsCrossesWithTheShip` (a Mechanical Bearing and a Clockwork Bearing, each turning a block; both blocks come through and the bearing is at rest). Faults: `faults/portal-moving-parts.txt`, with the ship.
- Client look: the new line, put on the action bar by command, fits on one line at 1280 x 720 (2026-12-21). The crossing itself was not watched in a client; the GameTest does it.

## Decisions pending (for the owner)
- (n1221j-da-portal-moving-parts) A vessel's moving parts are set down at rest when it crosses the Atmospheric Portal, rather than the crossing being refused until the pilot stops them. Default taken: set down.
