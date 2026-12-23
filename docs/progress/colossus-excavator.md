## The Colossus is the Excavator (colossus-excavator, 2026-12-23)
- The owner's pick (n1223d-q-colossus-pick): the Colossus is a walking excavator, a glazed cab on a slewing house, an engine with two copper stacks, a drum cutter for a right hand and a clamshell grab for a left. Drawn in code by the model kit (`tools/art/models/specs/entity/colossus.js`, `_colossus_moves.js`): the model, its sheet, a paint layer, nine animations and `body_rigs/colossus.json`.
- It stands, walks, runs, flies four ways and swings its cutter. Its feet hold the ground at its own pace, and every module its pieces can hold has a place: the two utility modules in the torso, which were not drawn before, are seen now.
- Looks only: no change to sockets, sizes, mass, prices, slots, saves or hit boxes. The draft was wider than the arm boxes, so its trunk and arms are drawn narrower to fit them.
- The five Colossus icons (torso, pelvis, head, hand, back frame) are drawn in code to match, in place of the tinted placeholders.
- The art run's `mech_suit` model, sheet and animations are gone: nothing used them any more.

**Tests:** `check.js colossus` and `test_models.js` pass. New `ColossusRigTest` (stands on the ground 9 blocks tall, arms on their hit boxes, feet do not slide, loops close and soles burn only in flight, the swing moves one arm, every module has a place); seen to fail with six faults in `tools/fault.py`, 6 of 6 caught. `fastTest` passes. `tools/verify.sh` and the GameTests were not run on this branch.

**Client look:** the Colossus preset, plain and full, from the front, side, above and three quarters; walking on Earth from the side; flying sideways; the empty hand in first person. Pictures in `~/Projects/reclaimer-audit/solo-1223e/colossus/`.

**Not seen in a client:** the run (the body had reached a wall in those shots), the cutter turning while a tool works, a painted Colossus, the five icons in a slot.

**Known issues:** the hands reach past their hit boxes, about a block lower and a block further forward (`docs/known-issues/colossus-hand-boxes.md`).
