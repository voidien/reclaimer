## 2026-11-17: a worn viewport pane shows its crack (block wear PR 4d, half: `wear-look-pane`)
Half of block wear PR 4d (`docs/design/plans.md`, "Block wear and repair"), client only. Built at the end of the 11-17b stretch.

- `datagen/ModBlockStateProvider.wearingPaneCracks`: the pane's own nine multipart parts stay. At each stage the same nine shapes are added again as parts, with the stage's crack as both textures (`block/wear_pane_crack_<stage>_post`, `_side`, `_side_alt`, `_noside`, `_noside_alt`, cut out). Each crack part has its own part's side condition and also `wear=<stage>`.
- Unit test in `blockwear/WearLookModelsTest`: 36 parts; each crack part matches its own part's condition, shape and turn, is cut out and uses the stage's crack. It passes. Fault checks (`tools/fault.py`, on the generated files): a crack side model not cut out, and the failing post shown at damaged. Both were caught, and nothing else failed.
- Left for the rest of 4d: the stairs.

Client look (headless client, 2026-11-17, with Sodium and the other three): a pane wall at eye level, three panes whole and three failing, joined east and west. The failing ones show the crack lines over the glass and its frame; the whole ones look as before; no black around the crack.
