## Flight: Free Look swings along a rolled view's own axes (2026-12-13, `freelook-rolled-axes`)
Known issue L18, found again by the camera hunt's new case `freelook-rolled` (`camcheck-freelook-rolled`, which this branch stacks on).

- **Cause:** `OrbitCamera` added Free Look's (and the orbit key's) yaw and pitch offsets to the world's yaw and pitch, and `FlightCamera` then rolled the camera so the body's up was the screen's top. With the view rolled, a sideways cursor swung the view about the world's up, at an angle to the screen.
- **Fix:** with a roll on the camera (`FlightCamera`'s case: thrusters on or adrift, not photo mode, not the front view), `OrbitCamera` turns the view by the offsets about the body's own up and right (`FlightAttitude.turn`), and sets the camera's yaw and pitch from that. `FlightCamera` needs no change: the body's up, laid square to the swung look, is the swung view's own up. An unrolled view and the front view swing as before.
- L18 narrowed to its other half (Free Look on foot and on a deck).
- Tests: the camcheck case is the check. Seen to fail: in the test client as a Drone, `/vrclient camcheck freelook-rolled` warned without this fix, the view 87.7° off at worst and 40.9° on average, swung about the world's up (run3-w227.txt), and passes with it, 0.274° at worst (run1.txt).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/run1.txt (with the fix) and run3-w227.txt (without).
- Left: L18's other half (whether Free Look should work on foot and on a deck) is a design question, unchanged.

## Decisions pending (for the owner)
- (n1213c-da-freelook-rolled-axes) A rolled flyer's Free Look and orbit camera swing about the body's own up and right as the screen shows them, not the world's up, whatever `camera.freeFlightTurn` says: the camera's roll can only agree with that swing. Unrolled views and the front view are as before.
