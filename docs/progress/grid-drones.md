# Grid part 3: every helper drone linked to the grid, a LAN guest's included (Control Panel plan PR 59)

Built on the drone index (PR 58). `control/GridDrones` lists every drone the world's index (`helper/DroneIndex`) holds whose links point into the player's grid, whoever owns it, a LAN guest's included (the owner's answer `n1203g-cp2-drones`). A link points in when its block is one the grid's look lists (`GridCensus.of`, every block entity, uncut, the hidden ones aside) or, on a ship's grid, any block of the ship's plot. A loaded drone (`ServerLevel.getEntity`, loads nothing) is read live: place, links, mark (`HelperStatus`), next stop's reach (`ShipLink.Reach`, through the new `HelperDrone.nextStopReach`), the network's signal at it and its distance. One not loaded is listed as `not_loaded` at the index's last place with the index's links. Only the index is read, never a shell's row (link/CLAUDE.md).

Sent as a new payload, `network/GridDronesPayload`, right after each `ControlRowsPayload` answer (`AskControlRowsPayload.answer`), loaded drones first, at most 256 with a cut count; `NONE` off any grid or to a spectator. The client stores nothing yet (a no-op handler): the tab draws the drones in PR 60, `control-tab-drones`. `debug grid` gains the drone lines: how many are linked, loaded or not, how many are not, and each in (by the links that put it there) or out (with its links).

**Where the plan differed from the code:** the plan put drone rows into `ControlRowsPayload` (id, owner, status, reach, route, last place) with a PROTOCOL_VERSION bump, and named `ControlRows.java`. The owner's `n1203g-cp2-protocol` answer prefers new payload types where possible, a full third section of rows would not fit the 1 MB packet beside a full grid and far list (`EveryPayloadRoundTripsTest`'s sample at the caps is about 0.7 MB for two), and two other lanes are changing `ControlRowsPayload.Row` now, so drones go in a payload of their own: `ControlRowsPayload` and `ControlRows` are untouched, and PROTOCOL_VERSION is not bumped (no existing codec changes).

Tests:
- `GridDronesTest` (unit): every link listed in kind order, only the grid's marked; a ferry linked by its end in the grid; seeded, loaded drones first, each group in order, the cap keeping the first and counting the rest.
- `GridDroneGameTests` (aero): a drone linked to the deck's chest is listed, loaded, with its owner and its destination marked; one linked elsewhere is not; a LAN guest's drone linked to the deck is, under the guest; a shell on the deck never is; `debug grid` names the drone in by its destination and the one out. A discarded drone whose row is kept is listed as not loaded at its last place, no distance or signal, and the read loads no chunk (the far chunk its mine point names stays unloaded).
- `EveryPayloadRoundTripsTest`: the new payload round-trips, and at its caps (256 drones, six links each, 32-character names in 3-byte characters) fits one packet.

Fault checks (`tools/fault.py`, 8 of 8 caught): no link counts as in the grid; every owner named as the asking player; drones not linked listed too; no drone read as loaded; a not-loaded drone's place lost; `debug grid` naming all links of a drone in; every link marked in (unit); loaded drones not first (unit).

Not seen in a client: this PR sends the drones but the tab does not draw them yet (PR 60, `control-tab-drones`); `debug grid`'s new lines are debug text, read by the GameTest.

## Decisions pending (for the owner)
- A drones payload of its own (`GridDronesPayload`) in place of drone rows inside `ControlRowsPayload`, so no PROTOCOL_VERSION bump (kind: implementation detail no player sees; follows `n1203g-cp2-protocol`).
- The drones' cap is 256, a grid's own (`cp-grid-cap`), with a cut count; loaded drones first, then the index's order (kind: a number, still a question; reversible, a constant).
- A link points into a grid at a block entity the grid's look lists or, on a ship's grid, any block of the ship's plot; on a world station's grid only listed block entities, so a mine or collect point on a world station's bare rock does not count (kind: a gameplay rule, still a question).
- A drone in a held rock's plot or a held ship's non-block-entity block is not counted by plot (only block entities the look lists are), as with a world station (kind: implementation detail; reversible).
- An owner the server does not know by name is named by the first 8 characters of its id (kind: wording).
