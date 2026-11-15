## A big body reaching past its field's edge is not parked (2026-11-15, tests only)
- Closes the known issue of "the park rule (2026-11-11)": "No GameTest covers a body at a field's edge (`parkLift`'s "inside the frame's plane fields" check); the unit test of `BigBoxes.fits` does."
- `HeldPlayerGameTests.aSwitchedOffShuttleReachingPastItsFieldsEdgeIsNotParked` (main suite, batch `held_big_rule`, at 338,600 / 3,000): a flat 37 x 37 deck with a Gravity Generator of radius 24 near one end. A switched-off Shuttle is set on the deck's middle line, nose pointing away from the generator, where its middle is half a block inside the field (the test works the spot out from the field's centre and the body's own middle, and checks the field pulls it there): it is not parked. Set down 10 blocks from the generator, where its furthest box corner (`BodyBoxes.reach` at its scale) is still inside, it is.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold), both in `Holds.parkLift`: the corners never asked whether the field holds them, and only the feet asked in place of each corner. Both read "a Shuttle reaching past its field's edge was parked". The run's numbers: field radius 24, the Shuttle reaches 9.45 from its feet, its middle 23.5 from the field's centre at the edge spot, its furthest corner at most 19.46 off at the inside spot.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
