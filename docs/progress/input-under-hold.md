## A script's move axis wins under its hold (2026-11-15, tests only)
- Closes the other half of a known issue of "CC item 2, PR G: `holdPosition`" (2026-11-11): "Not tested: ... a `setInput` move axis under the hold". The first half, a command's velocity winning over a matched vessel's, is `hold-beats-match`'s.
- `AeronauticsGameTests.aScriptsMoveAxisWinsUnderItsHoldPosition` (aero suite, X 382,000): the rig's ship is told to hold where it is and, in the same tick, given half of surge: it goes ahead, north, with the command still standing. Twenty ticks on the script sets every axis to zero (not `clearInput`, which ends the command) and the hold brings the ship back: 150 ticks after the command the Helm is within half a block of the spot and the ship is still.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): the Helm dropping a script's axes while a command stands ("half of surge under holdPosition took the Helm only 0.0 blocks ahead of its spot"), and the allocator's hold no longer giving way to a held key on its axis (0.344 blocks ahead, the hold pulling against the surge).
- Docs: `docs/design/ships-and-stations.md`, CC item 2's "The autopilot" (an axis the script holds wins on that axis), names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
