## A full reserve still counts what a cloud gives toward the dust milestones (2026-11-23, full-reserve-counts)
**Asked by:** nobody: found in the replay of the first hours (the stretch of 2026-11-23, order item 2), built alone as a clear bug. On the Running page as `n1123p-full-reserve-counts`.

**Why:** Expansion asks for 200 dust of one kind gathered, and the reserve holds 200. The count the milestones read grew only by what went into the reserve. The starter gift is in the reserve and was never gathered (15 Silicate are left of it after the Dust Sensor), and a refund is the same. So a new player who does what the locked designs say, "Gather 200 dust of one kind", fills the reserve at 185 gathered, and nothing more is counted however long the body flies in the cloud: the meter reads 200 and the milestone does not come. Nothing on the screen says to spend some first.

**Built:** what a cloud gives a body counts as gathered whether or not the reserve has room for it (`dust/DustTicker`). The reserve itself still stops at its capacity, and nothing else changes: a drilled block's dust and a helper drone's still count only what went in, and the gift, refunds and the Replicator still count for nothing.

**Tests:** `DustGameTests.aFullReserveStillCountsWhatTheCloudGives` (a full reserve stays at its capacity and the record grows). `gatheringLeavesAReserveAboveCapacityAlone` no longer asks that the record stay at zero, which was this bug stated as a rule.

**Known issues:** none.

Met in play: in the replay's fresh world the Silicate meter stood at 200.0 after eleven minutes of sweeping a core, and `milestone why` read "Expansion (not reached): dust gathered, the most of one kind: 185/200".

Seen to fail: three faults, three caught (the record taking only what went into the reserve, the old rule: "a full reserve gathered nothing for the record: 0.0"; the record taking twice what the cloud gave: "the gathered-dust record does not match the dust gained"; the reserve given 50 more room: "the full reserve went from 200.0 to 200.71033").
