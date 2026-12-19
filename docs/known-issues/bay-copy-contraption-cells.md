area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked

A Repair Bay's copy of a vessel (`station/BayCopies`) is taken from the blocks in its plot: a Create bearing, piston or gantry aboard that is disassembled at a clean hold puts its blocks in the copy, and while it is assembled (turning or extended) those cells are empty, so a damaged hold then marks them as ghosts, and a repair would build them back where the moving contraption will land. Contraption cells can't be told apart cheaply from the plot (the contraption entity holds them); docked visitors' cells are left out already (`DockingClampBlockEntity.dockedBlocks`). Found by the bay-copy review (crash plan PR 9). (`bay-copy-contraption-cells`, 2026-12-19) (`bay-copy-contraption-cells`, 2026-12-19)
