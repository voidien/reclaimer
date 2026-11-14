## Fix: the screen rewind test ran its last step twice (2026-11-14)
`ClickRewindGameTests.anOpenScreenOnAFastShipStaysOpenWhileItWasInReach` (merged 5f096524) failed now and then with "No sub-level at 0, 2": it scheduled its 24 ticks and its last step all at once from inside a running step, the pattern the `gametest` skill warns against, and the last step ran twice, removing the deck a second time after the test had passed. Each tick now schedules the next (`watchScreen`), so every step runs once. Seen in a run of `print-rewind`; three cold runs of `ClickRewind,GhostPrint` after the fix logged the step once each.

## Decisions pending (for the owner)
- None.
