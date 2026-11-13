## The item census counts what a Fabricator holds; "can't be read" is strict in rule 9 (i192, 2026-11-13)
- `ItemCensus.nearby` (and so `link census`) now also counts every Fabricator within range: what its queued jobs took (not what they make, as with the Replicator) and its output, with what it can't read by id behind `unread `: a job's unread paid items, a whole job that can't be read (its `paid` list), and the output's unread items. It goes over the chunks already loaded around the area with `getChunkNow`, so it never loads one.
- `FabricatorBlockEntity` gains `unreadJobs()` and `unreadOutput()`, copies of what it keeps as saved, for the census.
- Known limit: a Fabricator aboard a ship stands in the ship's plot, far from the player, and is not counted.
- `link census`'s second number now says "Nearby, lying or in a Fabricator" (lang and generated `en_us.json`), and `docs/debug-commands.md` says what is counted.
- `CLAUDE.md` extensibility rule 9 now states that "can't be read" is strict: an item with any component from a gone mod is kept whole as saved and never read without it (a default of the 2026-11-06 stretch, accepted; `docs/history/decisions-accepted.md`). Its line leaves `docs/approved-ideas.md`.
- Test: `FabricatorGameTests.theItemCensusCountsWhatAFabricatorHolds` (queuing moves planks from body to job and the total stays; the job read back unreadable still counts its planks by id; two sticks and a gone mod's item in the output count).

## Decisions pending (for the owner)
None.
