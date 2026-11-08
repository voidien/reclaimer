## Held bodies 2.10c2: Q/E roll in flight, with the camera and mouse (2026-11-08)
- Keys "Flight: Roll Left" and "Flight: Roll Right" (`ModKeyMappings.FLY_ROLL_LEFT`/`RIGHT`, Q and E, `SeatKeyContext.BODY`, so the Helm's own Q/E are untouched). `client/input/ClientFlightRoll`: while on thrusters with no screen open, drains vanilla's drop and inventory clicks that share a key with them (as `ClientPilotController` does at the Helm), and rolls `ModAttachments.FLIGHT_ROLL` at `ThrusterFlight.rollPerTick`: the new config `flight.rollRate` (90 degrees a second), and no faster than a big body turns (`BodyTurning.degreesPerTick`). Off thrusters the roll is reset to 0 at once.
- The mouse: `HeldTurnMixin` hands a rolled flyer's turn to `ClientFlightRoll.turn` (`FlightAttitude.turnLevel`), moving the last tick's angles with it as vanilla's turn does.
- The camera: `client/camera/FlightCamera` (priority LOW, after the orbit camera) rolls the view so the body's rolled up is the top of the screen, through `ShipCameraMath.roll`, between ticks by the last tick's roll. Photo mode is left alone.
- The Codex's flight page lists the roll keys and the Inventory key, and its text names the roll keys.
- Unit test `FlightAttitudeTest.theFlightCameraShowsTheRolledAxes` (vanilla's `Camera.setRotation` maths: the screen's top and right are the body's rolled up and right), fault-checked (the camera roll's sign).
- Client check (headless client, survival Drone in deep space): E and Q roll the view both ways; Q dropped nothing and E opened nothing; I opened and closed the body inventory; Space while rolled -45 moved the body along the rolled up (dot product 1.000 with the expected axis).

## Known issues
- The body model doesn't roll in third person: the camera rolls round an upright body. The model and a big body's hit boxes rolling wait for Phase 3.1.
- Landing, sitting down or being held drops the roll at once (step 2.11 eases it).

## Decisions pending (for the owner)
- **Roll rate (default taken: 90 degrees a second, config `flight.rollRate`).** A half roll in 2 s; a big body rolls no faster than it turns (a Titan's 15 degrees a second). Say if it should be faster, as SE's feels, or scale with the body's gyros.
