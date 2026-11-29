## crease-slide: a body that slides off one face of a wedge back into the other goes along their crease (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). In a narrow wedge `BodyBoxes.move` slid off one face into the other and back until its eight slides ran out, and dropped the rest of the move, where the groove between the faces still let the box go on (found in the review of held-jam-stands, 2026-11-24). A held Mech walked over rough rock ended some walks stopped off the ground because of it.

- **`BodyBoxes.move`.** When the move left after a slide goes back into the face met just before, what is left goes along the crease between the two faces (their normals' cross), where the groove still lets it, instead of back and forth. Faces nearly parallel (the cross under `CREASE`, 1e-6) are left as before.
- **A jam is read as before (`TurnedSweep`).** A held box leaning between the two walls of a slot one block wide (held-jam-stands, 2026-11-24) slid on down the groove one wall makes with its own turned faces once the crease step was in, so it never rested and `HeldJamTest` went red in `fastTest` (two of its six). The jam check now makes the move and its try straight down with no crease (`BodyBoxes.move(..., creases false)`, the old slide), so a jam is found where it was measured and rests as it did; any other move slides along the crease.
- **`RoughRockWalkTest`'s ratchet is the goal now:** no walk ends stopped off the ground (0 of 10 at a pull of 0.08 and 0 of 10 at 0.016, measured on this branch; 2 and 1 before). The client and server still disagree on standing on about 5% of ticks, as before; that stays a known issue.
- Known issues: L29 (the wedge) is deleted; L30 is narrowed to the disagreement.
- **Test.** `BodyBoxesCreaseTest` (unit): a body falling into a steep groove goes on along it (0.4 of a 0.4 move, where it went 0.013 without the crease), one coming in at an angle off one face onto the other too, neither into the faces; one face alone still slides down it as before.

Faults caught: 1 of 1 (before the jam change; to be read again). The crease step off ("a body that met both faces of a groove went (0.0133, -0.01, 0.0) of (0.4, -0.3, 0.0)", and the angled one 0.076 of 0.3). The ratchet's numbers were read by a forced failure: strong stuck=0, weak stuck=0.

Not seen in a client: no text changed; the moves are read in the unit tests.

## Decisions pending (for the owner)
- None.
