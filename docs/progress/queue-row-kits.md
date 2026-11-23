## Fix: a kit in the Body tab's "Queue in the Replicator" row is named as a kit (2026-11-23, queue-row-kits)

**Found in:** the playtest of 2026-11-23. With the Mech's Torso selected, the row of designs to queue showed each hull twice: Frigate Keel, Colossus Torso, Shuttle Hull, Drone Hull, and the same four again. The second of each was the frame's kit (Frigate Core Kit and so on), drawn as its first part and named as it: hovering said the part's name and "Click to queue in the Replicator", and the narrator read "Queue Frigate Keel in the Replicator". A click queued the kit, at the kit's price.

**Fix:** the row still draws a kit as its first part, but the tooltip's last line says "Click to queue the Frigate Core Kit: 3 parts", and the narrator reads the kit's name (`RecipeRows.queueHint`, `BodyPanel.renderQueueable`). A design that makes one part reads as before. Client only.

**Defaults taken alone (on the Running page, `n1123c-queue-row-kits-choices`):**
- The kit keeps its place in the row and its first part as its icon; only its words change. Leaving kits out of the row, or drawing a count on the icon, were the other ways.

**Tests:** `RecipeRowsTest.aKitInTheQueueRowIsNamedAsAKit`.

**Client look:** to come with the ship (below).
