## A leaning body's wall check is its turned square's, not the axis's (2026-11-15, tests only)
- Closes the rest of the known issue of "Held bodies 3.2d" (the box along the exact up): "the wall check does not show a case where the turned square and the axis square give different answers". Its other half, `liftClear` off the axis, was closed by `lift-off-axis` earlier on 2026-11-15.
- `HeldRuleGameTests.aPigDroppedBesideABallRestsOnItsSide` (the pig leaning about 0.24 rad off east on the ball's side) now also checks `Holds.inWall` where the two squares differ (`turnedWallTells`). For the one check its feet are put along its box's up (`Holds.boxUp`) until its eyes stand a little short of the next block east, so a square across east, 0.5E-6 thick, stays in its own block, while the square turned to its up reaches half its reach into the next. A block of iron where the turned square's furthest corner is must be a wall its eyes are in, and with none they are in none. The feet go back and the iron goes before anything ticks; the check is a read of the wall test, so it moves nothing.
- **Measured** (cold run): the pig's box's up (0.971, 0.094, 0.218); lifted 0.0497 along it, its eyes stood 0.0596 short of the next block east, the turned square reaching 0.1192 east of them, so its furthest corner was 0.0596 into that block. With no iron its eyes were in no wall; with iron there, in one.
- **Seen to fail** (`tools/fault.py`), two faults, each caught with "a leaning pig's wall check is not its turned square's: ... with no iron in a wall false, with iron false; its eyes were not in the iron its turned square reaches (false)":
  - `Holds.inWall` turning its square to the face's axis (`hold.upVector()`) in place of the box's up, the eyes where they were;
  - the off-axis branch skipped, so the axis's square at the axis's eyes answers. The test's older check, a block put on the eyes, still passed under it: the two squares agree there.
- No game code changed.
- `.claude/skills/gametest/SKILL.md`: a trap from `cleared-before-dock`, a block that works only every few ticks of the game's time (a powered Docking Clamp) acts on a different watched tick from run to run.

## Known issues
- None new. The draw, the crosshair and the look going by the axis (the same section's part 2, client) are untouched.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
