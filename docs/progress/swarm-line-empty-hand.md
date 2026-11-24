## The open-space line says what the Swarm wants once the Swarm is picked (2026-11-24, swarm-line-empty-hand)
**Asked by:** nobody; found in the replay of 2026-11-24 at 13:15 and fixed under the stretch's latitude for hints (Running page row `n1124e-swarm-line-empty-hand`).

**Why:** a block used at nothing says "Nothing to set it against: the Nanite Swarm builds in open space". In the replay the Swarm was then picked and the block used again: the same line, nothing set. The Swarm wants an empty hand and the use button held; it sets Scaffold, and the block goes against that. It took four tries to the first block.

**Changed:** `nanite/OpenSpaceHint` gives a second line while the Swarm is the tool picked: "Empty your hand and hold [use]: the Nanite Swarm sets Scaffold to build against", the use key as the player has it bound (`Component.keybind`). `ToolModules.isPicked` says which tool is picked whatever the hand holds (`isActive` also wants the hand empty). `docs/design/replicator-and-tools.md` says so.

**Defaults taken alone:** the wording, and that the line names Scaffold (the default first block of `#void_reclaimer:nanite_fill`; a datapack that changes the tag would leave the word behind). The other way on the row: the Swarm sets the block in hand itself.

**Tests:** `NaniteGameTests.aBlockUsedAtNothingNamesTheSwarm` also asks for the second line with the Swarm picked, with its key argument, and none for a stick.

**Fault checks:** 1 of 1 caught. The second line never given: the GameTest said "with the Swarm picked, Scaffold used at nothing says what the Swarm wants, with the use key".

**No reviewer:** one more action bar line; nothing saved or sent that was not before.

**Client look:** in the replay world, Scaffold in hand in open space. With the Swarm picked a use read "Empty your hand and hold Right Button: the Nanite Swarm sets Scaffold to build against" in grey over the hotbar, on one line; with the Matter Harvester picked it read "Nothing to set it against: the Nanite Swarm builds in open space" as before.

**Known issues:** none new.

- Closes: none
