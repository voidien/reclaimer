## Debug: `scene boots`, and spin gravity seen in a client (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (scene-boots: yes, with a spinning ring). `/void_reclaimer scene boots` builds three ships (`debug/BootsScene`): a hull deck with a stone strip on its east edge (boots let go there), a Viewport and an iron block set in it; the same deck rolled 90 degrees; and a square stone ring, nothing magnetic in it, turning at 1.5 rad/s with a pig inside. The command says when `gravity.holdBodies` is off, as it does for `frames`.

- Files: `debug/BootsScene.java` (new), `debug/TestScenes.java` (`Scene.BOOTS`), `ModCommands` (the hint), `docs/debug-commands.md`, `TestScenesGameTests.theBootsSceneSpinsItsRing` (one fault caught: a ring that doesn't spin).

**Client check of spin gravity (the first time it was seen in a client), on this scene:** the pig drifts out and stands on a wall of the ring, `debug held` says "by the ship's spin". A Mech put inside with its thrusters on is not taken (as designed: flyers fly); thrusters off (X), it is on the rim within a few seconds, the HUD shows the gravity arrow and "GRAV 0.28 g", the camera stands along the rim's up, and it walks along the rim and round a corner onto the next face, still held. A jump comes back down.

## Known issues (scene boots, spin in a client)
- **A config file written before 2026-11-10 keeps the old spin numbers** (0.1 rad/s and a tenth): a changed default doesn't reach a value already in `void_reclaimer-common.toml`. The test client's file had them (set to 0.25 by hand in the `reclaimer-main` worktree). The owner's own run directory may too: see "Decisions pending".
- `debug spin` read the ring at 1.35 rad/s in the client, steady, against the 1.5 it was given (the GameTest reads it within 0.1 of 1.5 at 300 ticks). Not looked into; the pig or the Mech being taken along may cost the ring some spin, or the first seconds do.
- A held Mech standing still on the rim reads a speed of 0.018 b/t into the floor in `debug held`. It does not move; not looked into.

## Decisions pending (for the owner)
- **Your game's config may still hold the old spin numbers.** If your `run/config/void_reclaimer-common.toml` was written before today, `gravity.spinThreshold` and `gravity.spinHoldShare` are still 0.1 there. I left your file alone (default: no change). Say the word and I set both to 0.25, or delete the two lines and the game writes the new defaults.
