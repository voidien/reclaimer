## Tests: the catch-up event's "from" is checked against the ticks since the wake (catchup-from-ticks)

2026-12-10, a test fix for a red `main` (GitHub run 48608384436 on aa673f7a9, seed 2858893178): `BlackHoleCatchUpGameTests.aMovedDecksComputerHearsFromWhereToWhereEvenIfItListensAfter` failed with "told from (9678.8, -761.5, 7597.0), it woke at (9672.1, -761.5, 7609.4)", 14 blocks off, where it allowed 5 ticks of flight. The event's "from" is where the move found the deck, and the move waits for its landing to load and tick (`ships.catchUpWaitTicks`), which takes more ticks on a loaded runner. The commit that went red changed only a unit test.

## What was built
- The test writes down the tick of the wake and allows the flight of every tick since (plus one), not a fixed 5; its message names the ticks and the step. The other checks (where it went against where it is, far apart, the seconds away) are as they were.

## Decisions pending (for the owner)
- None.

Not seen in a client: a GameTest change.
