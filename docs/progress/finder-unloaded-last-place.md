## Control Panel: a block whose last place is not loaded is "not found for now" (2026-12-17)

Known issue `block-identity-2` (the `block-identity` review): `BlockFinder.find` searched round the last world point when the last place's chunk was not loaded, so a copy holding the same id within 16 blocks (a creative pick with its data, `/clone`, a Create schematic print) could take a pin's or far row's reference while the block itself still stood in the unloaded chunk.

- `control/BlockFinder.searches`: a last place in the world whose chunk is not loaded is not searched round; one in a ship's plot still is (a ship set down leaves its plot, and its blocks are then in the world near the last point).
- Unit test `BlockFinderTest.aLastPlaceInTheWorldWhoseChunkIsNotLoadedIsNotSearchedRound`, both halves faulted and caught.
- Docs: `docs/design/ships-and-stations.md` (block identity); the known issue's file deleted.

Not seen in a client: no player text changed.

## Decisions pending
- None.
