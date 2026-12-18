## Debug tools: ship-remove-as-edge, `debug ship remove-as-edge` takes a vessel as a black hole's edge does (2026-12-18, ship-remove-as-edge)

- `/void_reclaimer debug ship remove-as-edge [ship]` (backlog item n1201d-debug-sable-remove, `debug/ShipRemoveAsEdge`): takes the vessel under the crosshair, or the one named by its id, an id prefix of 8 or more characters or its name, through the edge's own public entry `BlackHoleShips.takeNow`, by the black hole nearest it (`BlackHolePull.nearest`). No refactor was needed and nothing in `blackhole/` changed: the same event (`ShipCrossedBlackHoleEvent`, which an addon can cancel), the same Sable `REMOVED` removal, the same Backup Core, seat, crew and loose-thing handling. Destructive: a player aboard dies to the black hole.
- The chat says what was taken and by which black hole, then `Heard:` with each event heard during the take, in order and counted, from LOWEST-priority listeners that also see cancelled events, and a Sable removal observer added once to each level's container (Sable has no `removeObserver`; it records only while a take runs).
- Refused, taking nothing: no vessel under the crosshair or no player to look, no loaded vessel by that name or id, or no black hole near it (outside deep space).
- Tests: `BlackHoleShipGameTests.removeAsEdgeTakesAVesselAsTheEdgeDoes` (main): a refused call by an unknown name and one with no player leave the vessel and ask nothing; by name, the vessel with a chest aboard is gone, the test listener heard its `ShipCrossedBlackHoleEvent`, the chat names the nearest hole's kind and heard the event, `Sable removal REMOVED` and the held pig's `BlackHoleCrossedEvent`, the pig died to the black hole and no item fell.
- Docs: `docs/debug-commands.md` (the row after `debug attractor`); the item's line left `docs/debug-tools-backlog.md`.
- Not seen in a client: a chat readout of a server command, checked through its lines in the test.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-sremove-name) The command is `debug ship remove-as-edge [ship]`, a new `ship` word under `debug`, as the backlog named it, not a `debug shipremove` beside `debug shipspeed`. Debug tool naming, decided alone.
- (n1218h-da-sremove-hole) It takes the vessel by the black hole nearest it (the one the edge would use), and refuses outside deep space, rather than a made-up hole or the test attractor: the events then carry a real kind, centre and edge. Debug tool behaviour, decided alone.
- (n1218h-da-sremove-heard) "Heard" lists four of our events (the vessel's crossing, a body's or loose thing's crossing, a hold's let-go, a main body gone) and Sable's removal reason, not every event posted (NeoForge refuses a listener on the abstract `Event`). Debug tool behaviour, decided alone.
