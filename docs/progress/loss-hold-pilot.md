## A pilot's hand ends the hold after a script's loss (2026-11-15, tests only)
- Closes half of a known issue of "CC item 2, PR C: a Helm that loses its script" (2026-11-11): "Not tested: that a pilot taking the seat ends the hold after a loss (two lines in the tick)". The other half, the saved flag over a real restart, was closed earlier today by `RestartGameTests.aHelmsScriptSettingsOutliveACrash`.
- `AeronauticsGameTests.aPilotsHandEndsTheHoldAfterALoss` (aero suite, X 375,000): the script's computer goes and the empty Helm holds its ship; a pilot sits and the hold is off; the pilot leaves and it stays off, saved off too (`script_loss_hold`), and the ship shoved at 2 blocks a second still goes faster than 1.5 forty ticks later.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): with `helm.lossHold = false` gone from the tick's "a pilot's hand ends the hold" block, "lost and holding true, sat true, let go while seated false".
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR C's tests, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
