## Debug: debug held's ground look and push lines say when they run (held-rest-probe-wording)

2026-12-10, a wording fix to held-rest-probe-push (040d431f2), decided alone (wording of a debug readout).

## What was built
- `debug held`'s look-for-the-ground and push lines said "no rest kept, made anew each time" where none is kept; they now say "no rest kept (swept anew at each move its client sends)". Both sweeps run only on a move the player's client sends (`Holds.acceptMove`), so a body that sends none keeps no rest of either and is not swept every tick: the parked-rest GameTest's first run of the lines (its players send no moves) read "made anew each time" for both, which was not so. `HoldReadout.otherRest`'s javadoc and the `debug held` row in `docs/debug-commands.md` say so.

## Tests
- `HoldReadoutRestTest` and the parked-rest GameTest's line check take the new words.
- Faults (`tools/ship.sh --faults`): the old words put back; caught by the GameTest.

## Decisions pending (for the owner)
- Decided alone (wording): the line names when the sweeps run rather than a separate "not run" state, which would need a mark in the hold for each.

Not seen in a client: chat lines of a debug command, read by the GameTest.
