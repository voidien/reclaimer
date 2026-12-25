## 2026-12-25: a Suit Rack keeps a set of modules and swaps it for the one you wear (`suit-rack`)
The owner's answer of 2026-12-25: the rack holds the worn modules as one set and one click swaps them back, only modules the body can wear.
- An empty hand on either half hangs up every module the body can take off and puts on the set that hung there, each on the mount it was worn on where that is free. `ModuleSet` works the change out whole before anything moves; what of the rack's set does not fit stays on the rack, beside the set just hung up.
- Hands only: no hopper, funnel or turtle reaches a set. A computer reads it (`getSet`), goggles name it.
- The set goes with the rack aboard a ship or a station and back, once. Broken, it drops the modules; one of a mod that is gone is kept as saved and goes with the rack's own item.
- Tests: `SuitRackGameTests`, `RemovalPathsGameTests.aSuitRackKeepsItsSetOnceThroughEveryRemoval`, `KeptItemsGameTests.aSuitRackItemCarriesAModuleItCantReadAndSetDownKeepsIt`, `CCPeripheralGameTests.theSuitRackIsAPeripheral`.
- Client look: 2026-12-25, an empty hand on the rack with five modules worn: "Set changed: 0 on, 5 off". Fixed there: Jade said nothing on the rack's upper half (goggles did); it reads the lower one now, a Docking Collar's ring too.

## Decisions pending (for the owner)
- (n1225q-rack-core) **Does the rack take the parts the body can't be without?** No, a part that can't come off on its own stays on (taken) / yes, it swaps the core too.
- (n1225q-rack-fit) **What if some of the set does not fit this body?** The rest goes on and those stay on the rack (taken) / nothing changes at all.
- (n1225q-rack-hands) **May machines and programs change the set?** No, hands only; a program can read it (taken) / a turtle may swap it for a player standing there.
