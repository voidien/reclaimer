## `debug held` counts the ups a client claimed (p1116-debug-batch)
- A held player's moves can say which up the client turned its box to (`HeldMovePayload.sweptUp`). The server takes one only within 20 degrees of its own exact up (`HoldRule.takesUp`, which `claimedUp` now uses). `debug held` now ends its hold lines with how many claimed ups came within that, how many were over it (refused where the box turns), and the widest, since the body was taken (`Hold.noteClaimedUp`, not saved). A move with no claimed up counts nothing.
- It answers the reviewer's Ideas entry "A count of refused ups in `debug held`": whether 20 degrees is enough near a point field's middle, where a two-tick stall at a sprint already passes it. One of the batch the owner kept on 2026-11-16; the next prune can move that entry out.
- Tests:
  - `HoldRuleTest.theClientsSweptUpIsTakenOnlyNearTheServersOwn` also checks `takesUp`: 17 degrees taken, 23 refused, none and NaN never.
  - `HeldPlayerGameTests.debugHeldCountsTheUpsAClientClaimed`: moves claiming 10, 30 and 40 degrees off read as 1 within, 2 over, the widest 40.0.
- Not seen in a client: chat lines of a debug command, read whole by the GameTest; in the stretch's batch client look.
