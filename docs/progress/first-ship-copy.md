## 2026-12-22: a Replicator recipe for another First Ship schematic (`first-ship-copy`)
- The Replicator makes a copy of the schematic Starship gives, from Starship on (the owner's answer to n1222z-q-first-ship-lost, "A Replicator recipe for a copy"). Create's Schematicannon uses the schematic up as it prints, so a second ship needs one.
- 2 silicate and 4 carbon dust in 10 seconds: what an Empty Schematic costs in a Fabricator (row n1222k-first-ship-copy-price).
- It is the same item to the last component, so it stacks up with nothing new to learn: name, tooltip and outline are Starship's. A recipe names only the structure; its size is read as the item is made, so a pack that swaps the ship need not swap the recipe.
- Tests: `MilestoneRewardGameTests.theReplicatorMakesAnotherFirstShipSchematic`.
- Faults: 2 planted, both caught.
- Not seen in a client: one more row in the Replicator, drawn as any other.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-first-ship-copy-price: a copy costs 2 silicate and 4 carbon dust and 10 seconds. Default: as an Empty Schematic. Recommended: keep it.
