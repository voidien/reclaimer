## 2026-12-24: a passenger hovering over the deck crosses the portal with the ship (`hover-crew-crosses`)
- **Found in the two-player survival run:** a ship with its pilot at the Helm and a passenger over the deck flew into an Atmospheric Portal. The ship and the pilot came out on Earth; the passenger was left in deep space. Through the pane alone they would have come out about 500 blocks from the ship.
- Only the seated, the held and those Sable tracks by touch crossed. A Drone has no legs, so a passenger mostly floats a hand over the deck, where Sable tracks them to nothing. One flying in the ship's frame within 2 blocks of its blocks crosses with it now (`ShipPortalTravel.crossersOf`), and the pane leaves them to the ship as it does the crew.
- Beyond, once the ship has its speed again, they are given its speed and frame as a returning passenger is (`RejoinPlace`), so it does not fly off without them.
- A client enters another world at rest, so the ship's whole speed is sent (`RejoinPlace.afterCrossing`). The way the server saw the passenger go is not taken off it: the places seen in the other world would have been a kick of thousands of blocks a second (found in review), and the push of about a block out of the hull they are set down against one of 20 (seen in the client).
- One standing on the ground beside the ship does not cross with it.
- One flying further off, or by the ship in no frame of its, crosses alone as before. Who a black hole takes with a ship is not changed.
- `debug portal why` names the new way: "hovering in its frame".
- Tests: `ShipPortalGameTests.aPassengerHoveringOverTheDeckCrossesWithTheShip`.
- Client look (two-client sessions of 2026-12-24): the First Ship to Earth and back out with the passenger hovering over the deck: both cross both ways, the passenger at the same place on the ship and given its speed (2.8 and 7.1 b/s; 20.8 the wrong way before the last fix).
