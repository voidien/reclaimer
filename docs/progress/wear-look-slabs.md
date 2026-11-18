## 2026-11-17: a worn slab shows its crack (block wear PR 4b, `wear-look-slabs`)
The second step of block wear PR 4, the crack overlays (`docs/design/plans.md`, "Block wear and repair"), after `wear-look` (4a, the full blocks). Client only.

- `datagen/ModBlockStateProvider.wearingSlab` covers the hull plating's eight slabs and the deck grating's. At stage 0 a slab keeps its bottom, top and double models, as before. Worn, damaged and failing, each half uses a model of its own, `block/<slab>_wear_<stage>` or `block/<slab>_top_wear_<stage>`: the same half with the stage's crack drawn over it, cut out, on the parents `block/wear_slab` and `block/wear_slab_top`. Their inner face is not culled, the same as vanilla's slab. A double slab at a stage uses its full block's stage model from 4a.
- Unit tests in `blockwear/WearLookModelsTest`: twelve variants per slab (three types at four stages), with the right model for each; each stage model is the slab's own texture with that stage's crack, cut out; and the two parents put the half and then the crack over it, with the inner face left unculled.
- Fault checks (`tools/fault.py`, on the generated files the test reads): a double slab's stage pointing at the whole model, and the top half's inner face culled. Both were caught.
- Left for 4c: the stairs, the viewport pane and the hull frame.

Client look (headless client, 2026-11-17, with Sodium and the other three): hazard plating bottom slabs, hull plating top slabs and deck grating slabs set at stages 0 to 3 with `setblock ...[type=...,wear=N]`. Whole looks as before; each stage shows its crack on the half's top and sides, more each stage; no black around the crack and no flicker. Double slabs use the full blocks' models, looked at in `wear-look`.
