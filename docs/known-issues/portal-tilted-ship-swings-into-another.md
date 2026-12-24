area: Ships and stations (Sable, Aeronautics, the ship layer)

A ship that enters an Atmospheric Portal askew is checked and put together square to the blocks beyond, then turned to its exact way two ticks later (`ShipPortalTravel.cross`): a long hull at 20 degrees swings its ends some 3 blocks sideways, into a ship or a block lying just beside the landing spot. Nothing is lost, Sable pushes the two apart. A fix: ask the cells the hull will lie in once turned too. (second review of `portal-ship-in-the-way`, 2026-12-24)
