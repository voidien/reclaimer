## ShipPushedEvent for every hard landing (2026-11-12)
The owner's answer to `n1111m-land-event`: "Post it for every hard landing, with a zero push and the landing's speed".
- `ShipPush.landed` used to return after waking the ship when nothing of the landing pushed (a fall from rest inside the field). It now posts `ShipPushedEvent` for every landing over `bodyLandSpeed`, with a zero `getSpeed()` when nothing pushes.
- `ShipPushedEvent.getLandingSpeed()` is new: all of the speed the body met the deck with, in the world, blocks a tick. For a hull hit it equals `getSpeed()`. The old constructors are kept.
- Cancelling a zero-push landing changes nothing: there is no push to stop, and the ship was already woken.
- **Test:** `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize` now asserts the cow's fall from rest posts exactly one landing with a zero push and a landing speed over `bodyLandSpeed`, and still does not push the deck (`TestEventListeners.LOG_SHIP_PUSH`).
- **Fault check, caught:** the old early return put back: "a fall from rest should post one landing with a zero push and its landing speed; posted []".
- `docs/design/extension-points.md` and `ships-and-stations.md` say so.

## Ideas for the owner
- A CC event for a hard landing on a ship (`vr_ship_landing`, with the speed), now that the addon event carries it: a deck computer could sound an alarm or log who dropped in.
