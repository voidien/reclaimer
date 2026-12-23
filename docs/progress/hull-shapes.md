## 2026-12-22: seventeen shapes for every hull plate (`hull-shapes`)
- Every hull plate, in all three grades and five paints, can now be a slope, an outer or inner corner, a low or high slope, an upright slope, a fin, a wing, a thin wall, a slab, a floor panel, a half wall, a panel, a half beam, a half cube, a post or a round pillar (the owner's answers n1222b-q-shapes and n1222b-q-pick). Each can be turned four ways and hung upside down, or laid on its side.
- One plate makes any of them, and breaking one gives the plate back. Each weighs and breaks as its plate. A wrench turns a placed one.
- The key and the wheel to pick a shape come in the next change (`hull-shape-wheel`); until then a plate goes in whole.
- It is one more block for each grade and paint, `<grade>_shaped`, with the shape in its state, because a ship's physics reads collision and mass from the state. Nothing in an old save changes.
- Defaults taken alone, on the Running Decisions page: a shape weighs a whole plate, as stairs do (n1222k-shape-weight); four shapes go beyond the page's picture: high slope, thin wall, floor panel and wing (n1222k-more-shapes).
- Tests: `PlateShapeTest` (every shape is closed, faces outward, fills what its collision says, and turns by the placing rules), `HullShapeGameTests` (one plate a shape and one back, weight and strength, turning and mirroring with a ship), `WornDropsTest` (a worn shape drops what its plate would). 6 of 6 faults caught.
- Client look: with the look at the whole stack (`cover-frame`): every shape in two paints, and a wall with slopes on its corners in every paint; the joints run on over the slopes.
- Known issues: none.
