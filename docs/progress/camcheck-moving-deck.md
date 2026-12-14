## Debug: camcheck moving-deck and moving-seat (2026-12-13, `camcheck-moving-deck`)
Two new `/vrclient camcheck` cases from the camera hunt (the owner's "new camcheck cases"): a frame that moves fast without turning, which no case covered (the held cases all turn their frame).

- `moving-deck`: held standing on `scene ship`'s deck, as `ship-spin` sets it up; the ship set going by `debug shipspeed` at 20 b/s south, then the cursor turning, then 25 b/s across and 15 up, then stopped; let go at the end.
- `moving-seat`: in `scene base`'s vessel's passenger seat, as `seated` sets it up, the vessel moving the same way. No cursor turn: a seated view turns with its seat (vanilla's passenger turn), which the check does not follow; a first try with one warned 56° for that reason alone.
- Both reuse the riding check: the camera against the view and eyes kept still in the frame as Sable draws it (`renderPose`), so a lag behind the moving hull shows as a position error.
- Listed in `docs/debug-commands.md`'s camcheck row.
- Tests: the cases are the check; no game code changed. Not seen to fail: both pass on main, so they stand as regression checks.
- Client look: `moving-deck` PASS (1,043 frames, 0.000° and 0.000 b), log ~/Projects/reclaimer-audit/solo-1213b/camera/run1.txt; `moving-seat` PASS as a Titan (1,035 frames, 0.003°, position not checked in a cockpit), run2.txt.
- Left: the seated cases do not follow a cursor turn; a Drone run of `moving-seat` would check the seat's position too.
