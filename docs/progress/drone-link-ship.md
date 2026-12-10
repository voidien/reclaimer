## Helper drones: a drone saves the ship each link is on (2026-12-10, `drone-link-ship`)
- The owner's answer `n1209n-q-drone-ship-id-saved` ("Save the ship's id on the link"): a helper drone keeps the id of the ship at each link in a ship's plot from the moment the link is made (`HelperDrone.assign`), else from the first time it finds one there, and saves it with the drone (`link_ships`: a list of `{pos, ship}`). A drone loaded again after its ship was removed and a new ship took the plot no longer takes the new ship for its own: it shows Ship gone and takes nothing. Closes known issue `drone-ship-gone-flaky` (file deleted, list rebuilt).
- On load an entry is kept only for a place a link still names; one that can't be read is left out (it held only a ship id, which the drone finds again at first sight). A drone made from its item (released) starts with none, as before, and takes the ship it finds as its own: the item's links carry no ship.
- `HelperDrone.linkShip(pos)` reads the kept id, for tests and debug readouts.
- Tests: `HelperShipGameTests.aDroneLoadedAgainKeepsItsLinksShipAndTakesNoNewShipInItsPlot` (the ship kept at `assign`; the drone saved, its ship removed and a new deck given the same plot, the drone loaded again: Ship gone, still, 8 stones left), in a batch of its own (`helper_reused_plot_saved`).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: no text or look changes.

## Decisions pending (for the owner)
- (Decided alone: implementation detail.) The ship ids are saved on the drone entity, not in `HelperLinks` (the item component and the sync payloads also carry `HelperLinks`, and a ship id there would change the item's data and the wire for no player-seen gain). A released drone therefore starts without them, as before.
