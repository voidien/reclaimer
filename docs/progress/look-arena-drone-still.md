## 2026-12-21: The look check's body scenes hold still (`look-arena-drone-still`)
- **Cause:** `scene:arena-drone` was shot while the Drone's legs swung in their idle animation, so the picture was a frame earlier or later from run to run (0.117% and 0.135% of the sheet, over the 0.02% tolerance). It stopped two ships that had changed nothing near it (`first-fall`, `replicator-tanks`).
- **Fix:** a new client debug command, `/vrphoto still true|false` (`BodyRenderer.setStill`), holds every body in its rest pose, as the assembly view does while it spreads the parts. `tools/client-test/look-regress.sh` holds the body still for its two scenes and lets it go after. Nothing changes in a player's game.
- Removes the known issue `look-arena-drone-idle-swing`.
- Looks changed: scene:arena-drone, scene:arena-mech
- **Tests:** RESULTS_LINE
- Not seen in a client: no player text changes; the pictures are client shots of the look itself.

## Decisions pending (for the owner)
- (n1221j-da-vrphoto-still) Decided alone: the look check holds bodies still with a new debug command, `/vrphoto still true|false`.

## Ideas for the owner
- (n1221j-idea-guard-lighter) **Let the guard pass commands that only name a heavy job** (a syntax check, a fault list check and saving a script were each stopped because the text names a test run or a client start; loosening a refusal is the owner's, rule 11). (section: tooling)
