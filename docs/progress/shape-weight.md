## 2026-12-23: A cut plate weighs what is left of it (`shape-weight`)
- A slope weighs half its plate, an outer corner a third, a floor panel a quarter: every shape of every grade, paint, Cover Frame, lamp, window and wired plate weighs its share (the owner's answer n1222k-shape-weight, "Weigh them by how much metal is left"). It still costs one plate and is as hard as one.
- A Carved Block weighs an eighth of a Hull Plate for each half cube of it that has a piece: physics reads a block's state, which knows the half cubes and not the 128 pieces.
- A crafted slab weighs half a plate, as before, and stairs a whole one until `wheel-slabs-stairs`.
- A ship already built gets lighter when its world loads, if it has cut plates. Nothing in the save changes.
- The numbers are made by datagen (`ModShapeWeightProvider`, `physics_block_properties/cut/`) from the shapes themselves, so a pack can still change one.
- Tests: `PlateShapeTest.aShapeFillsWhatItShould`, `HullShapeGameTests` (every shape in every grade against a count of points inside it; frames and carved blocks; lamps, windows and wired plates).
- 6 of 6 faults caught (the sixth in `PlateShapeTest`; one is for `aShipWithSomethingDockedStaysBehind` of `line-tests-agree`).
- Not seen in a client: weights only.
- Known issues: none.
