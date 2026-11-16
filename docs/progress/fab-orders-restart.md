## 2026-11-15: a Fabricator's standing orders and saved patterns outlive a crash
The T14's hand-over: a restart pair for the two lists a Fabricator keeps with the block alone (neither is an item, and neither is sent with its updates).

- **Test:** `RestartGameTests.aFabricatorsOrdersAndPatternsOutliveACrash` (in the restart matrix of `.github/workflows/build.yml`). Two Fabricators, each in a chunk of its own: one is given two standing orders (sticks to 16, bowls to 4), the other two saved patterns (a chest, oak planks). Each chunk is saved once with its Fabricator new and again once its list is given, as an autosave would find it, and then the JVM halts. After the restart both lists come back whole, in the order given.
- **Why two blocks:** with one block, the second list's `setChanged` would dirty the chunk and the save would carry the first list too, so a first list that never marked its block changed would go unseen. `ChunkMap.save` skips a chunk that is not unsaved, so each list is the only change its chunk's second save has to write.
- **Not in it:** orders and patterns the Fabricator can't read (a mod gone). `CCPeripheralGameTests` already round-trips them through the block's NBT, and a restart reads the same NBT.
- **Faults seen to fail (restart form):** with the `setChanged()` after `setOrder` adds an order taken out, the orders come back empty; with the one after `savePattern` adds a pattern taken out, the patterns come back empty.
- `docs/design/replicator-and-tools.md` ("Through a crash") names the test.
