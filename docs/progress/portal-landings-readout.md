## 2026-12-24: `debug portal landings` says where ships came out and why (`portal-landings-readout`)
- Since `land-beside` a ship may be set down beside the gate or further out. A read-only command lists the last ten ships at a portal: where each was put, how far from the spot before the gate, and what lay in the way there, or why it was turned back. Built under the standing yes; the crossing itself decides as before.
- Tests: `PortalLandingsTest`, `ShipPortalGameTests.aShipIsSetDownBesideAnotherThatLiesWhereItWouldLand` and `aShipIsTurnedBackWhenNoSpotBeforeTheGateIsClear`.
- Not seen in a client: chat lines only, checked by the tests.
