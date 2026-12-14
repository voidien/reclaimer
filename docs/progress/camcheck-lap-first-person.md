## Debug: camcheck asteroid-lap checks first person only (2026-12-14, `camcheck-lap-first-person`)
Found by the camera hunt's sweep on main: `asteroid-lap` as a Drone passed in first person at every cursor speed but warned in third person, "a jump off the feet" of about 1.4 b.

- **Cause:** vanilla pulls a third-person camera in front of any block behind it, at once. Walking round a rock seven blocks across, the camera behind the body meets the rock's own blocks at every edge, so its place jumps; that is vanilla's, and says nothing of the hold's camera, which the case is for (known issue L226).
- **Fix:** in third person the case says SKIP with that reason.
- Tests: the case is client-only; a SKIP line is its whole effect. Seen to fail: the sweep on main abf772a4d warned asteroid-lap/drone/3p at all three speeds, a jump off the feet of 1.4 b (sweep-after.txt).
- Client look: not run again for a SKIP line, which is plain text; ~/Projects/reclaimer-audit/solo-1213b/camera/sweep-after.txt has the warnings it replaces.
- Left: nothing for this cause.

## Decisions pending (for the owner)
- None.
