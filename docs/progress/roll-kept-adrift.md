## Flight: a body adrift with its thrusters off keeps its roll (2026-12-13, roll-kept-adrift)
The owner, in the play test: "the camera rotating when you turn thrusters off, even when there is no gravity, needs fixed". Off thrusters the flight roll was let go at once and the camera eased upright (plan step 2.11), wherever the body was, though in zero-G nothing turns a body.
- `ThrusterFlight.adrift`: thrusters switched off (X) in zero-G (`ZeroGravity.isZeroG`), with nothing seating, holding or carrying the body; `ThrusterFlight.keepsAttitude`: on thrusters or adrift.
- Adrift, the client keeps the flight roll (`ClientFlightRoll`), the camera keeps drawing it (`FlightCamera`, and `CameraSettle` counts it as flying, so switching off eases nothing), the mouse still turns about the rolled axes (`ClientFlightRoll.turn`) and the body's model keeps its roll (`BodyRenderer`). The roll keys need the thrusters. Stepping out of a vessel's field adrift keeps the frame's up, as a take-off does. Held, seated, or where there is gravity, the roll still eases upright as before.
- Design doc: `docs/design/ui.md`, "Roll settle off thrusters".
- Tests: `FlightGameTests.aBodyAdriftWithItsThrustersOffKeepsItsAttitude` (adrift switched off in zero-G; not riding a boat; not switched off on ruined Earth; on thrusters keeps its attitude without being adrift).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/roll-kept-adrift/faults.txt` (gravity, the seat and `keepsAttitude` each dropped).
- Not seen in a client: the camera check tool being built next (`camcheck`) is to run it; the next pack carries it.
- Ref: `roll-kept-adrift`.

## Decisions pending (for the owner)
- None.
