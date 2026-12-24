## 2026-12-24: a ship put away with one far off comes back for the next try (`portal-roped-ship`)
- **Fixed:** a ship turned back at the portal because another lies put away on its landing spot keeps that one's chunks loaded, so the next try sees its real blocks. Sable brings back ships that are roped, joined or overlapping only together, so one joined to a hull many chunks off never came back, and every newcomer was sent beside it or turned back until somebody went to the gate. The chunks of every hull it is joined to are held too, each by itself and for the same half a minute (`StoredShips.comeBackWith`, `ShipPortalTravel.holdFarSide`).
- Not changed: one hull longer than `MOST_FAR_CHUNKS` reaches is still held only that far.
- Closes `portal-roped-ship-stays-put-away`.
- Tests: `ShipPortalGameTests.aShipPutAwayWithOneFarOffIsBroughtBackForTheNextTry`, with the two put away in Sable's memory and on the disk. The two overlap, which Sable keeps together the way it does roped ones; a real rope is not tested.
- Not seen in a client: nothing new to look at.
