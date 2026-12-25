## 2026-12-24: containers, latches, nets and crates for freight (`hull-freight`)
The sixth step of the owner's "more building blocks for ships and stations", taken from the recommended answer of the row "which family next" (n1224k-next); looks only.
- **Container Plate**: another paint (`HullGrade.PAINTS`), red and ribbed, by red dye, with the slab, stairs and all seventeen shapes. Drawn in `tools/art/plates/looks.py` (`container`).
- **Container Latch** and **Cargo Net** (`hull/FacePieceBlock`): two locking rods for a container's door, and a net to lay over crates; both run on from block to block and stop no body. **Cargo Crate**: a whole block that holds no items, as its text says.
- From the Replicator at First Structure and by crafting; a batch makes twice what it first did for the same price (16 latches, 16 nets, 8 crates), the owner's "Cheaper" of 2026-12-24; the weights stay.
- Tests: `HullDetailGameTests.fittingsGoOnAnyFace`, `aCargoCrateIsAWholeBlockThatHoldsNothing`; the paint is in the tables the unit tests check.
Client look: 2026-12-24, a container of the plates with latched doors and steel corner posts, a low wall of its slabs and stairs, crates under a net, and the four icons. The net was too near the crates' colour at first and is pale now.
