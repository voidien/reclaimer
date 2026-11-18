## 2026-11-17: a worn viewport pane shows its crack (block wear PR 4d, half: `wear-look-pane`), NOT SHIPPED
Half of block wear PR 4d (`docs/design/plans.md`, "Block wear and repair"), client only. Built at the end of the 11-17b stretch; its client look is not done.

- `datagen/ModBlockStateProvider.wearingPaneCracks`: the pane's own nine multipart parts stay. At each stage the same nine shapes are added again as parts, with the stage's crack as both textures (`block/wear_pane_crack_<stage>_post`, `_side`, `_side_alt`, `_noside`, `_noside_alt`, cut out). Each crack part has its own part's side condition and also `wear=<stage>`.
- Unit test in `blockwear/WearLookModelsTest`: 36 parts; each crack part matches its own part's condition, shape and turn, is cut out and uses the stage's crack. It passes. Fault checks (`tools/fault.py`, on the generated files): a crack side model not cut out, and the failing post shown at damaged. Both were caught, and nothing else failed.
- **To do before shipping:** look at it in the client. A pane wall at eye level, about two blocks away, at stages 0 and 3: in the 20:33 shot the panes sat below the frame. Then fill in the client look.
- Left for the rest of 4d: the stairs.

Not seen in a client yet (see above).
