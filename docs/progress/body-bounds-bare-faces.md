## 2026-12-22: A model that leaves out a hidden face no longer crashes the game (`body-bounds-bare-faces`)
- A model from the model kit leaves out the faces nobody sees, and GeckoLib keeps an empty place for each. `BodyBounds`, which measures a body for the camera, the holo-displays and the view's edge, stopped the game on the first one. It passes them over now, as `BodyRenderer` and `StillMesh` did already.
- Seen with the knight worn as the Mech's body (`knight-rig`): the client crashed when the camera went outside it (F5). No body in the game has such a model yet, but a Holo Projector measures any model it shows the same way, so one showing the new Helper Drone (`models-entities`) should crash too; that is read from the code, not tried.
- Tests: `BodyBoundsTest.aFaceLeftOutIsPassedOver`, seen to fail without the fix.
- Client look: with the knight worn, F5 and flying every way no longer crash (2026-12-22); the same look crashed before the fix.
- Known issues: none.
