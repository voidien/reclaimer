## Held bodies 2.9c: an engaged Mech lands on a wall and is held (2026-11-08)
- Root cause of "a Mech held after flying stays engaged": `ZeroGravity.isZeroG` is true in any field that pulls more than `gravityStandAngle` off world-down, and `FlightInput.engagedNext` keeps a walker engaged whenever it is in zero-G; vanilla's `onGround` never fires against a wall either. So a Mech that flew onto a vessel's wall never disengaged, and was never held.
- `Holds.wouldHoldWalking(player)`: whether a vessel's field would take this body with legs into its frame if it stopped flying, by `decide`'s own rule (`HoldRule.frameFor` on the same pulls), behind `gravity.holdBodies`. Client-safe.
- `BoxCollision.restsAlong(body, down, depth)`: its boxes, or its one box, meet a block in the world or on a vessel within `depth` along `down`.
- `ThrusterFlight.engagedNext(player, upHeld)` (common code, so a GameTest can reach it; `ClientFlightController` calls it): in such a field the body is not in zero-G for this, and it has landed when it rests along the pull 0.1 deep. `canEngage` counts such a field as gravity.
- `ThrusterFlight.isActive` is left alone: a body in a sideways field stays on thrusters until it is held, so nothing is stuck if a `BodyHoldEvent.Enter` cancels the hold.
- GameTest `HeldPlayerGameTests.anEngagedMechLandsOnAWallAndIsHeld` (X 318_600).

## Known issues
- Where an addon cancels `BodyHoldEvent.Enter`, a Mech that lands on such a wall counts as disengaged while it rests there, but is not held: it is still in zero-G, so it stays on thrusters, and it counts as engaged again once it leaves the wall. Untested in the game.

## Decisions pending (for the owner)
- **Held bodies 2.9, "thrust turned by the frame" for Drones and engaged flight (default taken: folded into 2.10).** Turning a flyer's thrust by a vessel's frame without also rolling its camera would make Space and strafe disagree with the screen (`HeldCamera` leaves flyers alone, by design). Step 2.10 builds thrust and the camera from one full-turn quaternion (Q/E roll), which gives both together, so frame-turned thrust lands there rather than as a half step now. Flyers in a vessel's field keep feeling its pull (answer 5), and `Landers` already brakes along it (2.9a). Say if you want frame-turned thrust earlier, without the camera.
