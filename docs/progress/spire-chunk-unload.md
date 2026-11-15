## A chunk unloading takes its tower off the Spire list, tested (2026-11-15, tests only)
- Closes the known issue of "UI 6.4a: sectors in progress on the Planetary Grid" (2026-11-07): "No GameTest covers a chunk unloading taking its tower off the list: a GameTest holds its chunks, and GameTest runs save no chunks. The unload handler is a few lines in `Spires.onChunkUnload`."
- `PlanetaryGridGameTests.aChunkUnloadingTakesItsTowerOffTheList` (main suite, Earth at -3,000, 3,000, off the planet so no other test's chunks hold it): the test holds two chunks with tickets of its own, four chunks apart, and writes a row in each by hand (no Spire stands there, so nothing but the unload can take a row off). Five ticks on both are still listed; it lets the first chunk go, and nothing else holds it, so it unloads for real, unsaved, as any chunk in a GameTest run does. The test waits for that row to go, then checks the other chunk's row, still held, is still there.
- A GameTest can see an unload after all: it holds its chunks only by its own tickets, and a chunk it lets go unloads; with no chunk saves it comes back as the generator made it, which a row written by hand does not mind.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold), both in `Spires.onChunkUnload`: the row never taken off ("the row of a tower whose chunk was let go is still listed (the chunk loaded: false)"), and every row taken off whatever its chunk ("the row of a tower in a chunk still held went too: Optional.empty").
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
