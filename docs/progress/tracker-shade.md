## The Solar Tracker's tooltip says what a block above it costs (2026-11-23, tracker-shade)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123k-tracker-shade`: "Build it: the tracker's tooltip says "Keep the block above it clear: even a pipe takes a tenth of its light"" (as recommended).

**Why:** in the playtest's sixth leg (`playtest-after-lattice`) a Fluid Pipe laid straight over two Solar Trackers left each 230 SU of its 256. Their groups, sized to exactly one tracker, were overstressed and stood still, and six Frames rode past the stopped machines unworked. The goggles' sunlight line said 90%, to a player who thought to look.

**Built:** the Solar Tracker's line under its name, and the same line in the Replicator's detail box, now reads: "Sunlight turns it at 16 RPM. Keep the block above it clear: even a pipe takes a tenth of its light. A Mixer wants 30 RPM: a Large Cogwheel driving a small one doubles it." The new sentence takes the place of "it needs open sky above it", which said the same with less.

**Default taken alone:** a machine's line may be 170 characters (`BlockItemTooltipsTest`), and the old line with the new sentence was 205. Your sentence and the Mixer sentence are kept word for word; the first sentence was shortened from "Turns a shaft by sunlight alone, at 16 RPM in deep space's sun" to "Sunlight turns it at 16 RPM". The Ponder scene and the Replicator's description still say the rest. It is in the row's outcome on the Running page. Text only: the light rule (`machine/Sunlight`) is as it was.

**Not changed:** the Mk II's line ("the same sunlight rule"), the Ponder scene (its third line shows a solid block putting the tracker in the dark), the Solar Panel and the Greenhouse.

**Tests:** none new; the line is text, and `BlockItemTooltipsTest` holds it to 170 characters (it failed the first ship at 205). `./gradlew runData` wrote it.

Client look: the Inventory tab, the pointer on a Solar Tracker: the name, then the line on two rows, whole, inside a 1280-wide window, then "Hold [W] to Ponder".

**Known issues:** none.

- Closes: n1123k-tracker-shade
