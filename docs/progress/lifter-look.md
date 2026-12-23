## 2026-12-22: The Lifter's arms hold the block they carry (`lifter-look`)
- The carried block is drawn between the Lifter's hands, at the bone `load` of the pack's model, nine sixteenths of its size (`client/render/body/LifterLook`). A client knows only which block it is, not what is in it.
- With nothing to carry the arms fold down behind the back. The model has them raised, and code turns six bones by name (`arm_l`, `fore_l`, `hand_l` and their right twins), the same in both looks. An addon's Lifter with other bones stays as its model has it.
- The folded pose was looked at in a still of the model kit on the Diver Mk I (front, side, behind), not in the game.
- Tests: `LifterLookTest` reads both looks' models: raised, the hands stand on either side of the load; folded, they hang behind the back plate. Seen to fail: 3 of 3 faults.
- Not seen in a client: the block between the hands, the fold in the game, flying, walking and first person. The look is ready to run (`reclaimer-audit/packs-1222/lifter/look-lifter.sh`).
- Left: Create's moving parts (a shaft, a cog) and a machine's own animated model are not drawn on a carried block, only its block model or its item.

## Decisions pending (for the owner)
- (n1222z-da-lifter-fold) **The empty arms fold down behind the back,** as recommended in `n1222z-q-pack-models-empty-hands`. Yours to undo.
