## Docs: known issue L226 closed (2026-12-14, `l226-closed`)
L226 asked for a lap round an asteroid to be looked at in a running game: the camera should not hitch at a rock's edge. camcheck `asteroid-lap` now walks it: on main abf772a4d, after `held-drawn-up`, a Drone in first person passed at all three cursor speeds, eight edges crossed each time, no frame turning more than 0.78° past the camera's ease and the camera never moving more than 0.03 b off the feet (sweep-after.txt). Third person is vanilla's camera pulled in by the rock's blocks (`camcheck-lap-first-person`).

- Tests: none, docs only. Seen to fail: before `held-drawn-up` the same case warned, 5.6° to 13.5° past the ease (run1.txt, run3-w233.txt).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/sweep-after.txt.
- Left: a Mech or bigger body has no room on that rock and is not checked (the case skips it).

## Decisions pending (for the owner)
- None.
