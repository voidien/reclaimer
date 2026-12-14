## Debug: a camcheck case for a parked big body's let-go (2026-12-14, camcheck-parked)
- The owner's "Build it" on `n1213c-idea-camcheck-parked`. New case `board-leave-parked` (`client/debug/CamCheck`): `board-leave` with a Titan parked on `scene ship`'s deck by `debug hold @s park` (the hold rule's own park of a big body, heading kept), the deck rolled 15° and stopped, then let go adrift and parked again, so the parked let-go (L46) and the eye ease after it (`EyeSettle`) are checked in one camcheck run instead of a hand-written orientation script. The case sets the Titan itself and puts the Drone, camcheck's own body, back after; a sweep runs it on the Titan only.
- Client check: `tools/heavy.sh tools/client-test/camcheck.sh board-leave-parked` (2026-12-14): the Titan set ("Dev now has a complete titan body"), parked twice ("Parked 1 in the nearest ship's frame", at the start and again after the let-go), PASS over 533 held frames, 1,342 frames checked frame to frame with no turn past the ease. Log: `~/Projects/reclaimer-audit/solo-1213b/camcheck-parked/run.log`. Not run in a sweep.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- (n1214a-da-camcheck-parked-titan) The parked case runs on a Titan, which it sets itself, and puts the Drone back after; a sweep runs it on the Titan only. Keep or Undo it.
