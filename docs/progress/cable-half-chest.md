## 2026-12-22: Fabricator, a chest that reaches into an unloaded chunk waits (`cable-half-chest`)
- A Fabricator, or a Runner at its home, asks each container along its cables for its items. A double chest at the edge of the loaded chunks then read its other half, and a part of a Create vault its controller, and that read loaded the chunk with the game waiting for it. Such a container is left out now until all of it is loaded (`fabricator/StoredContainer.loaded`), so half a chest is never taken for a whole one either.
- Known issues: `runner-cable-far-half` is fixed.
- Tests: `FabricatorCableGameTests.aContainerThatReachesIntoAnUnloadedChunkIsLeftOut`: half a double chest and a vault's part at the edge give nothing and load nothing; the chest counts with 54 slots once its other half is there.
- Seen to fail: 2 of 2 faults, each by its own message: half a double chest counted, and a vault's part whose controller's chunk is not loaded.
- Not seen in a client: nothing is drawn differently.
