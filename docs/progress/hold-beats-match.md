## A script's hold wins over a pilot's match (2026-11-15, tests only)
- Closes half of a known issue of "CC item 2, PR G: `holdPosition`" (2026-11-11): "Not tested: a command's velocity winning over a matched vessel's, and a `setInput` move axis under the hold". The second half, a `setInput` move axis under the hold, is `input-under-hold`'s.
- `AeronauticsGameTests.aScriptsHoldPositionWinsOverThePilotsMatch` (aero suite, X 381,000): the pilot matches speed with a block of stone going north at 2 blocks a second beside the ship and gets up, the match still on; a script gives `holdPosition()`. 150 ticks on, the match still standing (`getMatchedVessel` before, after and then), the Helm is within half a block of its spot and the ship is still.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): with the tick taking a command's velocity only when no vessel is matched, the matched stone's speed won and "under holdPosition() beside a matched vessel the Helm went 14.03 blocks from its spot".
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR G's tests, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
