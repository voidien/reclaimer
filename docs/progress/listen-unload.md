## CC: a computer's listen() forgotten when the block's chunk unloads

- Closes: n1218k-idea-listen-unload
- `compat/cc/ListeningComputers` forgets the listeners of every place in a chunk when that chunk unloads (`forget(dimension, chunkX, chunkZ)`, called on `ChunkEvent.Unload` for server levels, skipped while nobody listens anywhere). Before, a computer stayed on a block's list for the whole session, found gone only when the next event came.
- The wired-modem check the idea asked for: when a chunk unloads, NeoForge invalidates its block capabilities and CC's modems detach the block, from a computer in another, loaded chunk too; when it loads again the computer gets a new attachment, so the old entry could never be told anything. A script calls `listen()` again then, as `docs/CC_PERIPHERALS.md` now says. Events kept for a place (`hold`) stay and run out on their own.
- Test: `ListenUnloadGameTests.aPlacesListenersAreForgottenWhenItsChunkUnloads` (spot 1_539_000): two places in a far chunk lose their listeners once it unloads; the test's own place and the same place in the Overworld keep theirs.
- Not seen in a client: no text in the game changed.

## Decisions pending (for the owner)
- None.
