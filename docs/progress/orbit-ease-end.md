## Camera: the orbit ease's last tick is drawn (2026-12-13, `orbit-ease-end`)
Found by the camcheck sweep (baseline on main 85b5afd0b): `orbit` as a Titan in third person warned at every cursor speed, the camera 0.09 to 0.11 b off the orbit spot for one tick near the end, then back.

- **Cause:** `OrbitState.offset()` asked only this tick's angles. On the ease back's last tick the yaw snaps from its last small value to 0, so `offset()` said false and `OrbitCamera` added nothing, while the drawn offset should still have run from that last value to 0 across the tick. The camera snapped home at the tick's start: about 0.05°, which is 0.1 b at a Titan's orbit distance of about 100 b (a Drone's 4 b hides it).
- **Fix:** `offset()` also asks the last tick's angles, so the last step is drawn between them and the next tick ends it.
- Tests: unit test `OrbitStateTest.theEaseBacksLastTickIsDrawnBetweenItsAnglesNotSnappedHome`. Seen to fail: `tools/fault.py` with `offset()` put back to this tick's angles alone ("the ease's last tick was not drawn").
- Client look: `/vrclient camcheck sweep orbit` in the test client with the fix: orbit/titan/3p PASS at all three cursor speeds (0.022, 0.000 and 0.000 b, was 0.105, 0.093 and 0.095 b); log ~/Projects/reclaimer-audit/solo-1213b/camera/run1.txt, baseline sweep-baseline.txt beside it. (orbit/drone/3p/x0.5 warned in that run only because the case before it left the body beside the asteroid-lap rock, whose blocks pulled the camera in: a harness fault fixed in `camcheck-asteroid-lap`.)
- Left: nothing for this cause.
