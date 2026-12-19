## Repair Bay aboard a ship, PR 2: the hold rides with the carrier

- Builds the owner's answer on the Running page, `n1218k-q-bay-on-ship`: PR 2 of the plan in `docs/design/ships-and-stations.md`, "A Repair Bay aboard a ship".
- A bay aboard a ship holds its vessel by a Sable fixed joint to the carrier, made at take as the two lie, at the vessel's centre, with contacts between them off (`BayHolds.take`, `join`; the pattern of `asteroid/RockJoints`). The step that stops a held vessel dead in the world is skipped while the joint holds, so the vessel flies and turns with the carrier. Never saved: the first take after a load, or after Sable dropped the joint, makes it again; a let-go, the vessel removed or the bay gone drops it. A bay in the world holds as before.
- Aboard a ship, the capture speed (`repairBay.captureSpeed`) is read against the carrier at the vessel's centre (`RepairBayBlockEntity.speedOf`), so a bay on a carrier flying fast still takes a vessel that keeps pace.
- A carrier whose bay holds a vessel may not jump or cross the Atmospheric Portal (`Jumps.joined`), as the held vessel itself may not.
- The plan's first way for this step, matching the carrier's speeds each physics step with a pull back to the kept place, was dropped for the joint: no creep, no lag of a step, and the code Asteroid Tugs already run.
- Tests: `BayOnShipGameTests.aFlyingCarrierKeepsItsHeldDeckInPlace` (a carrier flying at 5 blocks a second and turning at 0.3 radians a second keeps its deck within 0.1 of its kept place over 4 seconds, joined all the while, and may not jump), `aFlyingCarriersBayTakesADeckKeepingPace` (a carrier and a deck both at 10 blocks a second, over the capture speed: the bay takes the deck).
- Not seen in a client: nothing a player reads changed.

## Decisions pending (for the owner)
- (n1219b-da-bay-carrier-mass) A vessel held in a carrier's bay is felt by the carrier, as a tug's rock is: the hold is a Sable fixed joint, so the carrier's thrust moves both and its handling is heavier while it holds. Undo: hold by matching speeds instead (the plan's first way), so the carrier feels only its own blocks.
