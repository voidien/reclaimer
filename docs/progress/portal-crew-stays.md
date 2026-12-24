## 2026-12-24: a ship the portal turns back keeps its crew (`portal-crew-stays`)
- **Seen in the test client:** a ship a portal turns back keeps its way and drifts on through the pane, and the pane sent whoever stood on deck to the far side alone, about 500 blocks from the gate, with the ship left behind.
- The pane now leaves the crew, the Helper Drones and the loose things aboard to a ship that was just turned back, for the 5 seconds it cools down (`ShipPortalTravel.keepsItsCrew`, a mark of its own beside the cooldown, as a ship that has come out cools down too). Someone aboard no ship goes through as ever, and so does the crew of a ship parked in the portal.
- The same holds for any ship that moves through the opening or within 2 blocks of it (0.05 blocks a second or more): a long or slow one is still in the pane when the 5 seconds are over, and a body at its very stern a little longer (found in review).
- `debug portal why` says "yes, just turned back".
- A save keeps the mark for those 5 seconds in the ship's own data; nothing older changes.
- Test: `ShipPortalGameTests.theCrewOfAShipTurnedBackIsNotSentOnAlone`.
- Client look (2026-12-24, two clients on the pack's server): a ship turned back drifted on with its player standing on deck in the pane, and the player stayed with it for as long as the ship moved. Once the ship lies still in the pane and has cooled down, the pane takes whoever stands in it, as before.
