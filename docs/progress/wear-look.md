## 2026-11-17: a worn full block shows its crack (block wear PR 4a, `wear-look`)
Block wear PR 4 (`docs/design/plans.md`, "Block wear and repair") is the crack overlays, client only. 4a covers the full blocks that wear: the hull plating's eight blocks (three grades, five paints), the gondola hull, the viewport, the deck grating and the hull truss.

- `datagen/ModBlockStateProvider.wearingCube`: stage 0 keeps the block's own model, as before. Worn, damaged and failing (stages 1 to 3) each use a model of their own, `block/<name>_wear_<stage>`. That model is the same cube with the stage's crack drawn over it, a second element of the same size (as grass draws its side overlay), and it is cut out, so the crack's clear pixels show the block. The parent model is `block/wear_cube`.
- A whole block stays in its old render type (solid for the plating and the gondola hull). Only a worn one is drawn cut out.
- Placeholder art: `textures/block/wear_crack_1.png` to `_3.png`, dark lines on clear pixels with more of them each stage (programmer art, made by script, until the owner's).
- Unit test `blockwear/WearLookModelsTest`, which reads the generated files: one model per stage, each stage the right crack over the block's own texture, cut out, and the parent's two elements culled on every face.
- `docs/testing.md`, the full CI's record: the T14's green run on `07dd47e6c` (2908 s, after wear-stage) goes in before the Omen's on `9020874e0`, sent after ci-record-9020874e0 had landed.
- Left for 4b: the slabs, the stairs, the viewport pane and the hull frame, each needing an overlay of its own shape. Until then they look whole at every stage.

Client look (headless client, 2026-11-17, with Sodium and the other three): rows of the hazard plating, the hull plating, the gondola hull and the viewport, set at stages 0 to 3 with `setblock ...[wear=N]`. Whole looks as before; each stage shows its crack on every face, a few lines at worn and many at failing; no black around the crack and no flicker between the block and its crack. Not looked at: the deck grating and the truss (the same model path).
