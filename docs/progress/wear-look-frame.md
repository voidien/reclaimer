## 2026-11-17: a worn hull frame shows its crack (block wear PR 4c, `wear-look-frame`)
The third step of block wear PR 4, the crack overlays (`docs/design/plans.md`, "Block wear and repair"), after the full blocks (4a) and the slabs (4b). Client only.

- `datagen/ModBlockStateProvider.wearingPillar`: the hull frame's block state is now a multipart. Its three axis parts are its old models with their old turns, so it looks as before at stage 0. At worn, damaged and failing, a fourth part draws a crack cube over it: `block/wear_crack_cube_<stage>`, a full cube of only the stage's crack, cut out, every face culled as the frame's are. Adding a part leaves the column's own faces and turns alone, with no copy of its model.
- Unit test in `blockwear/WearLookModelsTest`: the six parts with their conditions, models and turns, and the crack cube is cut out, one element, the stage's crack on every face.
- Fault checks (`tools/fault.py`, on the generated files): the crack cube not cut out, and the failing part shown at damaged. Both were caught.
- Left for 4d: the stairs and the viewport pane.

Client look (headless client, 2026-11-17, with Sodium and the other three): hull frames along y, x and z set at stages 0 to 3. Whole looks as before; each stage shows its crack on every face over the frame, more each stage; no black around the crack, and no flicker where the cut-out crack meets the solid frame under it.
