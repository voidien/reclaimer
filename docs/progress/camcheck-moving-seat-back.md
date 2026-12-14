## Debug: camcheck moving-seat brings its vessel back (2026-12-13, `camcheck-moving-seat-back`)
Found by the camera hunt's sweep on main: `seated` aborted 12 of 12 and `moving-seat` 9 of 12 ("never seated in a passenger seat"), where `seated` passed 12 of 12 before `moving-seat` was added.

- **Cause:** `moving-seat` drove `scene base`'s vessel off at 20 to 30 b/s and left it there, and `scene base` keeps a vessel it already finds, so every later seated case found no seat near the player.
- **Fix:** each move is matched by one back, the same speed for the same time the other way, so the vessel ends about where it started.
- Tests: the case is client-only. Seen to fail: the sweep on main abf772a4d aborted `seated` 12 of 12 and `moving-seat` 9 of 12 (sweep-after.txt); with this, `/vrclient camcheck sweep freelook-rolled,moving-seat,seated` passed `moving-seat` 12 of 12 and `seated` in every run (run8.txt).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/run8.txt and sweep-after.txt.
- Left: `ship-spin`, `orbit-hole` and `board-leave` still abort as a Titan now and then ("never held standing in a frame"), as on the baseline before this hunt.

## Decisions pending (for the owner)
- None.
