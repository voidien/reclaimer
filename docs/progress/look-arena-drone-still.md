## 2026-12-21: A body held still stands on its idle's first frame (`look-arena-drone-still`)
- **The look check:** `scene:arena-drone` was shot while the Drone's legs swung in their idle animation, so the picture was a frame earlier or later from run to run (0.117% and 0.135% of the sheet, over the 0.02% tolerance). It stopped two ships that had changed nothing near it (`first-fall`, `replicator-tanks`). A new client debug command, `/vrphoto still true|false` (`BodyRenderer.setStill`), holds every body still, and `tools/client-test/look-regress.sh` uses it for its two body scenes.
- **The assembly view:** pressing Exploded on a Mech showed a thruster's flame beside its torso and a hammer by its right hand. The spread stopped every animation, and the Mech's animations are what fold those two away. A spread body now stands on its idle's first frame too, so neither shows.
- **How a body is held:** the idle animation at speed 0 once it has eased in (`BodyAnimatable.play`), and eased back in when let go. A rig with no idle animation (the Shuttle) stops as before.
- Removes the known issue `look-arena-drone-idle-swing`.
- Looks changed: scene:arena-drone, scene:arena-mech
- **Tests:** the two body scenes shot from two fresh clients are the same picture at tolerance 0 (`look-regress.sh record`, then `check --tolerance 0`). No unit test or GameTest covers the change: it is client drawing, and the two scenes are its check from now on.
- Client look: a Mech in the assembly view, together, spread and together again, on `main` and with the fix (2026-12-21). On `main` the spread shows the flame and the hammer; with the fix it shows neither, and the body closes up as before.

## Decisions pending (for the owner)
- (n1221j-da-vrphoto-still) Decided alone: the look check holds bodies still with a new debug command, `/vrphoto still true|false`.

## Ideas for the owner
- (n1221j-idea-guard-lighter) **Let the guard pass commands that only name a heavy job** (a syntax check, a fault list check and saving a script were each stopped because the text names a test run or a client start; loosening a refusal is the owner's, rule 11). (section: tooling)
