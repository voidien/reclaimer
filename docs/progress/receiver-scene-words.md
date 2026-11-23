## The Quantum Receiver's Ponder scene names the Launch Controller, not the Mass Driver (2026-11-23, receiver-scene-words)
**Found by:** the playtest's seventh leg (`playtest-receiver`), reading the Receiver's lines before making one.

**Why:** the scene "Drawing Power from the Dyson Sphere" said in its third line "Each truss a Mass Driver launches into the shell adds to its stress capacity". The Launch Complex took the Mass Driver's place (`docs/design/machines-and-materials.md`, "Replaced since"): its three blocks have no recipe and their own tooltips call them inert. A player who reads the scene would look for a machine that cannot be made.

**Changed:** the line now reads "Each truss a Launch Controller launches into the shell adds to its stress capacity, up to the full amount once the shell is whole" (`MachineScenes.quantumReceiver`, and the same line in `ModLangProvider`). Nothing else in the scene changed.

**Default taken alone:** the words "a Launch Controller", the block the player loads and that the Launch Controller's own scene and tooltip name. It is the row `n1123l-receiver-scene-words` on the Running page.

**Also:** `docs/design/machines-and-materials.md` gave the Receiver's first two steps the wrong way round. The recipe, and `docs/progression.md`, deploy the Carbon Composite Plate first and the High-Efficiency Solar Cell second; the doc now says so. The recipe is unchanged.

**Not changed:** the config names (`massDriver`, `massDriverStress` and the rest) still cover the Launch Complex, as the design doc says; the sound's subtitle "Mass Driver fires" belongs to the old blocks.

**Tests:** none new; the line is text. `./gradlew runData` wrote it.

Client look: `/ponder` on the Sub-Light Quantum Receiver, a picture every 3 seconds: at 11 s and 14 s the third line reads "Each truss a Launch Controller launches into the shell adds to its stress capacity, up to the full amount once the shell is whole", on four rows, whole, beside the turning Receiver. The other four lines are as before.

**Known issues:** none.
