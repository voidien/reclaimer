## The Nanite Swarm's inventory blocks are a tag
- **Why:** a rule break the repository review found (extensibility rule 3: game logic asks a tag, not a specific item). `Nanites.source` looked for Scaffold by item.
- **Done:** item tag `#void_reclaimer:nanite_fill` (`ModTags.NANITE_FILL`, Scaffold by datagen); with an empty offhand the swarm builds with the first block item in it from the inventory. Rows in `docs/design/extension-points.md` and `docs/design/replicator-and-tools.md`.
- **Test:** `NaniteGameTests.theSwarmBuildsWithAnyBlockInItsFillTag`: the GameTest pack adds Sponge to the tag, and the swarm builds Sponge from the inventory.
- **Fault checked:** `Nanites.source` back to Scaffold by item: caught ("it did not build with a block from its tag").
