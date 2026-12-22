## 2026-12-22: The knight as a rig for the Mech (`knight-rig`)
- The owner's knight from the shells pages, at both marks, as files only: model, texture, paint layer, animations and `body_rigs/knight_mk1.json`, `knight_mk2.json`. Nothing in the game names them yet; the Mech looks as it did. The Colossus keeps every `mech_suit` file.
- A body of 0.6 x 1.8 blocks at a size class scale of 1.0, 51 bones, no crown on the helm. Its sockets and mounts have the names of today's Mech rig, so sections come off and modules sit by the same rules.
- Moves: idle, a longer idle (it looks round, turns its hand over, winds its shoulders up and lets them drop), walk, run, flying ahead, back and to both sides, a tool swing as a layer, and a seated one fitted to the Helm's chair that nothing plays yet. The feet are solved against the ground at 4.317 and 5.612 blocks a second. The cape hangs, lags, streams in flight and is pushed clear of the legs in every move; its plates gather behind the back in the chair.
- The model kit writes a paint layer (`ID_paint.png` beside the texture, greys where paint shows) and a rig file (`rig` in a spec); that part is the same as the Diver's branch has it (`diver-rig`), so the two merge without a conflict. Paint covers the cape, shoulders, skirt and shield, about a fifth of what is seen.
- `node tools/art/models/kit/frames.js` draws a rig's animations as contact sheets with its modules on.
- The spec is `tools/art/models/specs/entity/_knight.js` with its moves in `_knight_moves.js`; `test_models.js` compares the files with it.
- Tests: `KnightRigTest` (height and bones, feet that do not slide, the cape out of the legs, loops without a jump, no flame on foot, the paint layer, the swing's one arm) and the four rig tests, each seen to fail for the knight; the kit's self-test covers the paint layer and the rig file.
- Client look: both marks worn as the Mech's body, at a scale of 1.0 set for the look only (2026-12-22): Mk II standing, bare, with sections off, flying ahead, back and to both sides, Mk I in a flying pose; feet and helm fill the 1.8 block box, modules sit where they should. Not seen in a client: walk, run, the long idle, the tool swing, the seated move and the paint layer; those were looked at in contact sheets, four rounds.
- The first look in the client crashed when the camera went outside the body; that is mended in `body-bounds-bare-faces`, which this stands on.
- Known issues: a body keeps its pose after a change of dimension (`body-pose-held-after-dimension-change`, fixed by `body-pose-after-dimension`), found in this look, in code this does not touch; it is why the walk was not seen. A whole-model rig draws no crown or trim, reads no `paint` and has no pose for a seat: that is the swap's work.

## Decisions pending (for the owner)
- (n1222y-q-knight-lean) The knight leans 8 degrees ahead and 10 to the side at speed (today's Mech 22 and 16), because the lean tips the feet into the ground on foot; the flying poses are tilted themselves.
- (n1222y-q-knight-shield) It keeps the shield of the page on its left arm and leaves the lance out, for its hands hold tools.
- (n1222y-q-knight-paint) Paint covers the cape's plates, the shoulders, the skirt and the shield; on Mk I copper patches and a tenth of the texels stay rusty.
- (n1222y-q-knight-mounts) One back thruster sits between the pack's two nozzles, and both forearm tools stand on the front of the forearm (the page had a pair, and the right one on the outside).
- (n1222y-q-knight-cosmetics) The body's cosmetic slot is on the helm (the Cogwheel Crown), the pelvis's is on the belt, and a bone at the breastplate waits for a Brass Trim made for this body.
- (n1222y-q-knight-seat) The seated move is made but unused: a seat needs its own pose key in code.
