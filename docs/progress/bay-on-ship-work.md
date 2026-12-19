## Repair Bay aboard a ship, PR 3: drawn and read where it is in the world

- Builds the owner's answer on the Running page, `n1218k-q-bay-on-ship`: PR 3 of the plan in `docs/design/ships-and-stations.md`, "A Repair Bay aboard a ship".
- The bay's outline is drawn through the carrier's render pose, turned with it (`client/render/RepairBayOutline`; its range and frustum checks read a box round the turned outline). `debug bay` reads a bay's distance in the world, not from its far plot place, and names the carrier it is aboard (`debug/BaysReadout`).
- The work, the copy and the ghosts needed no change, nor the screen's reach (Sable's `canInteractWithBlock` reads a plot block in the world).
- Tests: `BayOnShipGameTests` (both carriers: `debug bay` names the carrier and reads the bay 0.0 blocks away from its place in the world).
- Not seen in a client: the outline aboard a ship; the look is PR 4's.
- Looks changed: repair_bay:on_ship (the strip and frame texts that bay-on-ship-form cut to fit: "Its vessel is gone", "Built on a vessel that is gone", "Build it again elsewhere").
