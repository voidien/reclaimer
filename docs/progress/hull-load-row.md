## The Helm's hull load row (2026-11-21, `hull-load-row`)
The approved `n1118c-hud-ship-g` (the owner, 2026-11-19, the ideas page): a body's G-force meter warns, and a pilot saw nothing before the ship's blocks wore.
- The Helm's readout (`HelmBlockEntity.Readout`, sent each tick) carries two more numbers: `hullLoad`, the vessel's load in g (`ShipG.Reading.load`, what wears its blocks), and `hullLimit` (config `blockWear.gLimit`, 0 while G-force wear is off).
- The pilot's stack shows "▲ HULL LOAD 4.2 OF 5.0 g" (short "▲ HULL 4.2 g"), amber from 70% of the limit and red with a ■ at it (`PilotHudLayer.hullLevel`, by `GForceWarning`'s levels). It takes the stack's top line, the Leave Seat line's place, ahead of the body's G-force meter and the gravity felt (`HudSlots.leaveLineShows`, `gForceShowsAtHelm`, `gravityShowsAtHelm`), so the smallest screen still fits. No tone of its own; the body's edge and tone are unchanged.
- Tests: `PilotHudLayerTest.theHullRowWarnsAsTheVesselsLoadNearsItsLimit`, `HudSlotsTest.theSeatLineHoldsOneLineAtAHelm`, `AttitudeTest` (the readout's codec), and `AeronauticsGameTests.aScriptReadsTheVesselsGForce` (aero suite: the readout's load is `ShipG`'s and its limit the config's).
- Run: `fastTest` green, the aero test passes. Faults: `hullLevel` always NONE fails `PilotHudLayerTest` ("at 70%"); a readout load of 0 fails the aero test ("a hull load of 0.0 g, ShipG's is 0.88").
- Not seen in a client: the row at a Helm under load (a look batch before the stretch ends).

## Decisions pending
- (n1120z-hull-load-slot) **Where the hull row goes.** Default taken: it takes the stack's top line first while it warns, and the body's meter gets the line after (the first of the three options in "Ideas for the owner"). The others: the two share the meter's line at a Helm ("G 7.4 g, HULL 4.2 g"); or the speed row turns amber, then red, with the hull's load.
