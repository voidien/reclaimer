## 2026-12-21: A station takes its super glue and moving parts aboard (`station-keeps-glue`)
- A Station Core or Station Anchor assembles its blocks with Sable's bare assembly, which moves blocks and what hangs on them. The super glue over them, armor stands and carts were left in the world where the station was built, so a bearing or piston started later let go of what was only glued on. Simulated's own assembly takes the glue along itself.
- They come aboard now (`ship/AboardEntities.pickUpFrom`: the glue over any of the blocks, and what stands on or in one).
- What the station's Create bearings, pistons and pulleys are moving at that moment is set down first and gathered with the rest (`MovingParts.stopAt`).
- A Docking Clamp letting a vessel go had the same gap: the vessel's glue stayed on the station. Fixed with the same call.
- Simulated's Honey Glue goes along too, here and through the portal, where it was still deleted with the old ship.
- Tests: `StationGameTests.aStationTakesItsGlueStandsAndMovingPartsAboard`, and a glue check in `whatADockedVesselsBearingTurnsLeavesWithIt`; `ShipPortalGameTests.glueFramesAndStandsAboardCrossWithTheShip` has honey glue aboard. Faults: `faults/station-keeps-glue.txt`.
- Not seen in a client: no words or drawing changed.
- Left: a station assembled before this change has no glue to bring back; glue it again.
