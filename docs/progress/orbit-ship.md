## Black holes: the Orbital Computer reads the ship you ride (2026-12-11, orbit-ship)

- The Orbital Computer's ship side (docs/design/plans.md, "The Orbital Computer"; the owner's answers `n1211b-orbq-whom`, "the ship you ride, the Helm's seat included, else your body", and `n1211b-orbq-ship-burn`, "the speed to add and the mark, no burn time"): `ClientOrbit` now reads the vessel the player rides from the orbit the server sends with the upgrade fitted (`GravimeterLayer.vessel`, PR (2)'s `GravimeterPayload.Vessel`), ahead of the body's own orbit, at a Helm too. The panel, the dotted path and the burn mark all follow it: the path is drawn from the vessel's middle as last judged.
- The panel's title says whose orbit it reads: "ORBITAL COMPUTER: SHIP" ("ORBIT: SHIP" where the room is short) for a vessel.
- A vessel's thrust is not modelled, so its readout takes it as boundless: its burn row and its burn mark give the speed to add and no time (`ClientOrbit.Reading.burnTime`, `OrbitBurnLayer.label(burn, timed)`), and its point of no return sits at the edge, so its one red row is a path that meets the edge.
- Tests: `OrbitalComputerLinesTest.aRiddenVesselIsReadAsTheShipWithNoBurnTimeAndNoPointOfNoReturnButTheEdge` (new); `OrbitBurnLayerTest` (a ship's mark gives no time); `HudShortFormsTest` (the ship title's short form fits the smallest GUI).
- Seen to fail: `tools/fault.py`, 5 of 5 caught: a vessel's reading not marked a ship's, its burn given a time, its thrust read as a body's (a red "no return" row), the ship's title said as the body's, the mark's time given for a ship.
- Client look: LOOK.
- Known issues: the vessel's orbit comes from the server's judged look, sent once a second when it changes, so the path starts where the vessel was then, up to a second behind a fast ship.
- Ref: `orbit-ship`.

## Decisions pending (for the owner)
- n1211w-da-orbit-ship-title: the panel reading a ridden vessel is titled "ORBITAL COMPUTER: SHIP", "ORBIT: SHIP" when short, so a pilot knows whose orbit it reads. (Decided alone: wording.)
- n1211w-da-orbit-ship-thrust: a vessel's readout takes its thrust as boundless, as its thrust is not modelled (`n1211b-orbq-ship-burn`): no burn time, and no "point of no return" red row, only "meets the edge". The Helm's own black hole row still turns red at the point of no return, as the server judges it. (Decided alone: what the readout shows.)
