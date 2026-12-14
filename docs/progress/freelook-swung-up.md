## Flight: a rolled swing's camera rolls by the swung view's own up (2026-12-13, `freelook-swung-up`)
Found by the camera hunt's sweep on main after `freelook-rolled-axes`: `freelook-rolled` passed at the slow and normal cursor speeds but warned at double speed, the camera's roll dropping to 0 for about a second (24.7° off as a Drone, 100° as a Titan).

- **Cause:** at double speed the up swing reaches Free Look's quarter-turn limit, which on a rolled view points the look straight along the body's up. `FlightCamera` rolled the camera by the body's up laid on the view, which then has no length, so `ShipCameraMath.roll` fell back to no roll.
- **Fix:** `OrbitCamera` keeps the up of the view it swung to this frame (`swungUp`), and `FlightCamera` rolls by that when there is one, else by the body's up as before. The swung view's up is never along its look.
- Tests: client-only, no unit test can reach the two camera events; the camcheck case is the check. Seen to fail: the sweep on main abf772a4d (without it) warned at double speed, as a Drone 24.7° and as a Titan 100° off (sweep-after.txt); with it the angle is within 0.03° at every speed for both bodies (run8.txt).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/run8.txt and sweep-after.txt. In run8 the Titan in third person still warned on position, its camera pulled in by blocks behind it (67 b from the body where 104 b was wanted: the start put it near an old test ship), not on the angle.
- Left: nothing for this cause.

## Decisions pending (for the owner)
- None.
