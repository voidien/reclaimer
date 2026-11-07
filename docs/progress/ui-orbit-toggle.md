## UI 5.4: the orbit camera on O, as a toggle (2026-11-07)
- The owner's call on the plan page (2026-11-06): the orbit camera moves off middle mouse, which it shared with pick-block, to **O**, and is switched rather than held.
- `client/input/ModKeyMappings`: `ORBIT_CAMERA` defaults to O (a keyboard key). Minecraft saves every key in `options.txt`, defaults too, so a game that has run before keeps middle mouse, now as a toggle, until the key is reset in Controls.
- `client/camera/OrbitCamera`: each press in third person switches it, with "Orbit camera: ON. The mouse looks around me; [O] stops it." or "Orbit camera: OFF." on the action bar. A press in first person says "The orbit camera works in third person: [F5] changes the view." Going to first person turns it off (and says OFF). An open screen eases the view back without turning it off, so it orbits again when the screen closes.
- `client/camera/OrbitState.nextOn`, the pure rule, with `OrbitStateTest.theKeySwitchesItOnAndOffInThirdPersonOnly`.
- Lang: the key's name "Orbit Camera (toggle, third person)" and the three messages. The `orbitSensitivity` tooltip, `docs/design/body.md`, `docs/design/ui.md` ("Keys" and the plan line) and `docs/PLAYTEST.md` follow.
- **In-game checklist:** F5 to third person, O: ON on the action bar, the mouse swings the camera round the body and the body doesn't turn, scroll zooms; O again: OFF, the view eases back. O in first person: the message names F5. On, press F5 twice back to first person: OFF. On, open the inventory: the view eases back; close it: orbiting again.

## Decisions pending (for the owner)
- **What shows it is on** (made without the owner): only the action-bar message at each switch. A small HUD line while it is on ("ORBIT: O") could follow; it is in the ideas.
- **First person turns it off** rather than pausing it, so it never comes back on by itself on the next F5.
- **A screen pauses it** (the view eases back, it stays on), so the inventory or the Replicator never opens with the camera swung round.

## Ideas for the owner
- A dim "ORBIT" line on the HUD while the orbit camera is on, so a player who forgot it knows why the mouse doesn't turn the body.
