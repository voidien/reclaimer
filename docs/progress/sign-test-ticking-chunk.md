## Tests: the sent-updates test places its later sign once the chunk ticks (sign-test-ticking-chunk)

2026-12-10, a red `main` fixed at its root (GitHub run 48579318908 on 475477717, seed 1196717937): `aTestPlayerIsSentABlocksUpdateWhenItChanges` failed "a sign placed in a chunk loaded after the player came was sent []".

## What was built
- The test waited for the later chunk to be loaded (`getChunkNow`), but a chunk's block changes go out only once it ticks (`ChunkHolder.blockChanged` reads the ticking chunk), and only then (`ChunkMap.prepareTickingChunk`) is the chunk put on the player's waiting list that `TestPlayers.blockEntityUpdates` takes it off. On a slow runner, three ticks after loading were not enough: the sign went out to no one. It now waits until the chunk's holder has its ticking chunk.

## Decisions pending (for the owner)
- None.

No fault check: the old wait fails only when the chunk is slow to tick, which a fault cannot make happen on demand. Not seen in a client: test code.
