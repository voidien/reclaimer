## 2026-12-23: Shift with the Plate Carver no longer drives the body off the hull (`carver-steady`)
- In flight Shift is thrust down, and it is also the key that makes a Plate Carver's click fill. In a play run, holding it to see and place a fill flew the Drone away from the hull. Now Shift pressed while aiming at a block, with the Plate Carver or a Helper Drone in hand, is only the sneak until it is let go: the fill shows, and the body stays where it is.
- Shift pressed while aiming at nothing thrusts down as before, and stays thrust when the aim passes a block. The wrench, blocks in hand and the Helm are as they were.
- `ClientFlightController` sends up and down both (`FlightInput.withSneakOnly`), which push nowhere, so nothing changed in the network or the saves. The Plate Carver joined the item tag `#void_reclaimer:sneak_use`, so its sneaking click also skips the clicked block's own use in flight, as on foot.
- Tests: `ShiftThrustTest` (2 new), `FlightInputTest.theSneakAloneIsHeldAndPushesNowhere`, and the flying fill in `PlateCarverGameTests`.
- Old wording: none.

## Decisions pending (for the owner)
- (n1223e-da-carver-shift) With the Plate Carver or a Helper Drone in hand, Shift pressed while aiming at a block no longer thrusts down. To sink along a hull with the carver out, press Shift while aiming past it.
- Client look: seen, 2026-12-23 (play run 4). A Drone in survival held Shift and filled a cut: it stayed at the same place to the last decimal, with the blue fill outline showing. Shift with the aim off the hull still flew it down.
