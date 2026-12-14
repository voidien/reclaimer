## Debug: camcheck asteroid-lap (2026-12-13, `camcheck-asteroid-lap`)
A camcheck case for known issue L226, a lap walked round a rock: a 7-block stone cube far from the arena with a point gravity generator under its centre (on a creative energy source), the body put on top and walked forward for 12 s, held all the way round. Only `CamCheckMath.Jumps` judges it (there is no script for a ball), and it needs three or more faces walked; it skips a body taller than 2.5 b, which has no room on the rock. Afterwards the body is let go and moved 40 blocks up, so the next case does not start beside the rock (it pulled `orbit`'s camera in).

- Tests: the frame-to-frame check's unit test, `CamCheckMathTest.aLetGoMayEaseTheRollButNotJumpIt` (in `camcheck-board-leave`); the case itself is client-only. Seen to fail: on main the case warns, the view leaning a whole tick at a time (5.6° to 13.5° past the ease); with `held-drawn-up` it eases frame by frame (3.3° at one edge).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/run3-w233.txt (before) and run4-w233.txt (after `held-drawn-up`), faces walked up, east, down, west, up, east, down, west, up.
- Left: the one 3.3° hitch at an edge crossing and a 0.09 b move off the feet, both in L226.

## Decisions pending (for the owner)
- None.
