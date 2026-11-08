## Held bodies 2.10c1: thrust along a rolled body's axes (2026-11-08)
- `ModAttachments.FLIGHT_ROLL`: a flying body's roll about its look, in degrees (Float, not saved, not synced: flight runs on the client, the server only checks speed, which a roll doesn't change).
- `ThrusterFlight.attitude(player)` (the heading from `BodyTurning.of`, rolled) and `thrust(player, input)` (`FlightAttitude.basis().along`) replace `FlightPhysics.thrustDirection` in `step` and in the exhaust trail (`ClientBodyController`). With no roll it is the same thrust as before.
- GameTest `FlightGameTests.aRolledBodyThrustsAlongItsRolledAxes` (X 66_500): rolled 90 right, Space pushes toward the old right (-X looking south) and strafe right toward the old down, the thrust's size unchanged. Fault-checked (the roll dropped in `attitude`).
- Nothing sets the roll yet, so play is unchanged: the Q/E keys, the mouse turn and the camera roll are 2.10c2.

## Known issues
- A big body's hit boxes don't roll (plan Phase 3.1).
