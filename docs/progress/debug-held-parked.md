## `debug held` says parked or walks, and a big body's yaw (p1116-debug-batch)
- `debug held` (`space/hold/HoldReadout`) ends with whether the body is parked (a big body: the yaw in its frame its boxes stand by, fixed when it was taken, `Hold.yaw`) or walks (a body of one box). From the reviewer's "`debug held` should show a hold's yaw and parked", one of the batch the owner kept on 2026-11-16. Not in it: the box overlay drawing the boxes a parked body is really swept by (`BigBoxes.stand`), client drawing that waits on its own PR.
- Test: `DebugReadoutGameTests.debugHeldReadsAHold` also checks that the held pig reads "walks" and that the same hold given a big body's yaw of 30 reads as parked at 30.0. Seen to fail with the line left out (`tools/fault.py`).
- Not seen in a client: chat lines of a debug command, read whole by the GameTest; in the stretch's batch client look.

## Ideas for the owner
- None new.
