## orbit-before-roll: the orbit camera turns the view before any roll is worked out (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L36. `OrbitCamera` and `HeldCamera` both listened to `ViewportEvent.ComputeCameraAngles` at the default priority, where the bus keeps no order a mod can count on, and `HeldCamera` works the view's roll out from the event's yaw and pitch: run first, it rolled for the view before the orbit turned it, so a body held in a tilted frame and orbited saw a roll meant for another view. `ShipCamera` (a pilot's roll) had the same dependence.

- **`OrbitCamera.onCameraAngles`** now runs at `EventPriority.HIGH`: its offsets are in the angles before `HeldCamera`, `ShipCamera` (both normal) and `FlightCamera` (low) read them. The other listeners only add to the roll or pitch (`CameraSway`), set the roll outright in photo mode (`PhotoMode`, which the others skip), or settle the roll last (`CameraSettle`, lowest), so the orbit going first changes nothing for them.
- `docs/design/body.md`, "Orbit camera": the order.
- Known issues: L36 deleted.
- **Test.** `CameraOrderTest` reads the listeners' priorities: the orbit's comes before each that works out a roll.

Faults caught: 1 of 1. `OrbitCamera.onCameraAngles` back at NORMAL priority fails `CameraOrderTest` ("OrbitCamera (NORMAL) does not run before HeldCamera (NORMAL)").

Not seen in a client: no text changed; the order is read by the unit test. An orbit while held on a tilted deck, with the view's roll on, would show it.

## Decisions pending (for the owner)
- None.
