## Debug tools: `debug speeds` reads every row of ships' speeds a level remembers (2026-11-30)
- **What changed:** a new read-only command, `debug speeds`, lists the rows of ships' speeds the level remembers (`ShipSpeeds.readout`, through `ShipResume.speedsReadout`): a line counting them, evictable (past 4,096 the one seen longest ago goes for room) and pinned (a station's, or for good once the ship had a chunk ticket), and how many of their ships are loaded; a line naming the rows kept for good whose ship is not loaded (a Relay's or an Uplink Seat's ship left unloaded, which never go for room); then a line a row, up to 40, the evictable ones first and the next to go for room first, then the pinned: the ship's name (the start of its id when it is not loaded), how its row is kept, loaded or not, where its speeds were taken, and the speed it would come back with and how old its row is (or "no time stamp"). Reading it changes no row's place in the eviction order. Listed in `docs/debug-commands.md`. Built from the owner's briefing of 2026-11-29 ("the Later debug tools we would actually use").
- Closes: n1129k-debug-speeds
- **Tests:** `ShipSpeedsTest.theReadoutCountsEachKindOfRowAndNamesTheKeptOnesNotLoadedWithoutReorderingThem` (the counts, the kept-for-good row whose ship has gone, each kind's words, the order left alone by a read and moved by a real look, and the rows past the most counted). The Aeronautics GameTest `ShipResumeGameTests.aShipRemovedForGoodForgetsItsSpeeds` now also reads a real ship's row as evictable and loaded, then, once kept pinned as a ticketed ship's is, as pinned for good, and after its removal not at all.
- **Fault checks (`tools/fault.py`):** 3 of 3 caught, the baselines (`ShipSpeedsTest` and the Aeronautics GameTest) green: the line of rows kept for good naming the loaded ones instead of those not loaded, and every pinned row called a station's (both `theReadoutCountsEachKindOfRowAndNamesTheKeptOnesNotLoadedWithoutReorderingThem`); and every row read as not loaded ("debug speeds did not read the ship's row as evictable and loaded").
- Not seen in a client: a chat readout of a debug command, read by its tests.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None.
