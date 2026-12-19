## Repair Bay aboard a ship, PR 1: it forms and holds what is inside

- Builds the owner's answer on the Running page, `n1218k-q-bay-on-ship` (allow it from the start; build after a short plan): the plan, four PRs, is written in `docs/design/ships-and-stations.md`, "A Repair Bay aboard a ship", and this is its PR 1.
- A Repair Bay built aboard a ship forms, its box in the carrier's plot. It asks Sable for the vessels round the box turned into the world, and a vessel is inside when its hull box, taken through its own pose and back through the carrier's, lies in the box (`station/BayRoom`; a bay on no ship reads as before). The carrier itself is never held. The same frame reads a ghost's landing place (it may not land outside the box or in one of the carrier's blocks) and the let-go of a vessel thrusting out of two bays.
- `on_ship` now reads only for a bay left in a removed vessel's plot; its texts say the vessel is gone.
- Still to come (PR 2): the hold stops the vessel dead in the world, so a carrier must be still while its bay holds; PR 2 holds it still against the carrier.
- Tests: `BayRoomTest` (unit: a bay on no ship as before, a turned carrier's room in the world, a vessel turned with its carrier inside and one lying across it out), `BayOnShipGameTests` (a carrier as built and one turned a quarter: the bay forms and holds a deck put in the middle of its box), `RepairBayStationGameTests.aRepairBayAboardAStationForms` (was `...DoesNotForm`).
- Not seen in a client: the `on_ship` texts changed wording only.

## Decisions pending (for the owner)
- (n1219b-da-bay-on-ship-gone-text) The `on_ship` status stays, for a bay left in a removed vessel's lingering plot, worded "the vessel this bay was built on is gone"; a script that tested for `on_ship` still reads it.
- (n1219b-da-bay-carrier-mass) A vessel held in a carrier's bay adds no mass to the carrier: Sable has no joint for it, and the carrier's thrust feels only its own blocks. Undo: a later PR adds the held vessel's mass to the carrier's handling while held.
- (n1219b-da-bay-carrier-jump) A carrier with a vessel held in its bay may not jump or cross a portal, as a held vessel may not (`Jumps.joined`); the vessel is let go first.
