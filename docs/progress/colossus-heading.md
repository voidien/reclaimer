## The Colossus's model faces its heading in flight (2026-11-20, `colossus-heading`)
Colossus PR 4 (`docs/design/plans.md`, build order step 9), on the owner's answer to `n1119m-colossus-turn` ("In flight only; on foot it turns at once, as the Mech", as recommended, 2026-11-19). It comes ahead of PR 3a, the arm boxes, because the two touch nothing in common. Client only.
- In flight a Colossus already turned with its weight by rank (`body/BodyTurning`: 60 degrees a second with the basic preset, 50 with the full one), but its upright model never showed it: `BodyRenderer` drew a heading only for rigs that pitch. An upright rig always faced vanilla's body turn, which a body hanging still never brings round. So the model pointed neither where the body points nor where the view looks.
- `client/render/body/BodyLook.facingYaw` (pure): while a heavy body turns with its weight, its model faces its heading, upright walker or flyer alike. Otherwise a flyer faces its view and an upright walker its own body turn, as before. `BodyRenderer` now reads the heading for every rig, and an upright one takes only its yaw: no pitch, no roll. `BodyRenderer.facing`, used by the photo tools, follows the same rule.
- On foot, and for the Mech (rank 1, which turns at once), nothing changes.
- Docs: `docs/design/body.md` ("Colossus", the PR 4 bullet), `docs/design/hit-boxes.md` ("Colossus", turning with weight), `docs/design/plans.md` (step 9).
- Defaults leaned on: none new.
- Test: `BodyLookFacingTest` (unit). A turning upright body faces its heading, and so does a turning flyer. One not turning faces its own body turn (upright) or its view (flyer). The Colossus and Mech rigs are upright, the Shuttle's pitches.

Seen to fail (`tools/fault.py`, 2026-11-20): 1 of 1 caught. With the old rule put back (the heading only for a rig that pitches), `anUprightBodyTurningWithItsWeightFacesItsHeadingNotItsView` read 95 (the body turn) where 30 (the heading) was right.

Seen in a client (2026-11-20, w21's test client, survival, a basic Colossus floating in the arena, third person, the view turned a quarter by `/tp @s ~ ~ ~ <yaw> 0`):
- New rule: 0.3 s after the turn the model was still side-on, pointing where the body pointed. At 1.3 s and 3.8 s it had come round to face away from the camera.
- With the old rule swapped into the running game, the model was still side-on 3 s after the turn.
