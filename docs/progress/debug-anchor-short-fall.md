## Debug tools: `debug anchor` says the last fall toward a black hole the short-fall cap cut (2026-11-30)
- **What changed:** `debug anchor` gains a line after its black hole line: the last fall toward a black hole that the cap (`station.anchorShortFallSpeed`) cut after a stop its Anchors paid only in part, with how many ticks ago, how fast the station was falling in and what the cap left, which black hole and where, how far out, and how far its kept place was off it then (the place is taken where it is at a cut); or "Short fall: none cut since the level loaded". `AnchorHold` keeps the last cut per station for this line alone, while the level is loaded, never saved; nothing else reads it. Listed in `docs/debug-commands.md`. Built from the owner's briefing of 2026-11-29 ("the Later debug tools we would actually use").
- Closes: n1129i-debug-anchor-short-fall
- **Tests:** `AnchorRulesTest.debugAnchorsShortFallLineSaysTheFallWhatTheCapLeftAndThePlace` (a cut with a kept place, one with none, and none cut). The GameTest `AnchorBlackHoleGameTests.anAnchorThatCannotPayLetsItsStationDriftInSlowlyAndHoldsItAgainWhenCharged` now also reads the Anchor's `debug anchor` lines: the last cut is toward its black hole and down to the cap.
- **Fault checks (`tools/fault.py`):** 3 of 3 caught, the baselines (the GameTest and `AnchorRulesTest`) green: the record naming no black hole ("debug anchor did not say the cap cut the station's fall toward its black hole"); `debug anchor` leaving the line out (the same failure, no short-fall line); and the words leaving out where the kept place was (`debugAnchorsShortFallLineSaysTheFallWhatTheCapLeftAndThePlace`).
- Not seen in a client: a chat readout of a debug command, read by its tests.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None.
