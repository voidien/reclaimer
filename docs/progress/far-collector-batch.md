## far-collector-batch: a full collector's far-owner test has a batch of its own (2026-11-28)

The full CI on main 81b903ee8 (the Omen, 1251 s, shuffled seed 227147431) was red in one test: `HelperCollectGameTests.aFullCollectorWithItsOwnerFarAwayWaits`, "owner 500 blocks away: TO_POINT", in lane 2. Everything else passed, the 60 restart tests among them. Lane 2 run again in the same shuffled order, then in the fixed order, passed both times: a race on time, not on order alone.

- **Cause.** It shared the batch `fastCollector` with `aCollectorFillsItsTankInTheCloudAndHandsTheDustToItsOwner`. Both shrink the drone's tank to 0.5 for their run, and each puts it back to 50 at its own tick 200. Each starts once its own chunks tick entities, which takes longer or shorter by what ran before, so in some orders the other test finished first. This drone, full in a tank of 0.5 but not in one of 50, then flew back out to its collect point.
- **Fix.** The test has a batch of its own, `farOwnerCollector`, as `aFullCollectorWhoseOwnerHasNoRoomWaitsAtItsPointAndSaysSoOnce` got for the same reason (2026-11-26). Its comment says why.
- `GameTestConfigBatchTest`'s doc, which said tests setting the same values may share a batch, now says only when none puts a value back while another still needs it.

Faults caught: 1 of 1. The other test's tidy-up put in by hand, the tank set back to 50 at this test's tick 150 ("owner 500 blocks away: GATHERING"): a drone full in a tank of 0.5 is not full in one of 50, as the red run showed.

Not seen in a client: a GameTest's batch only.

## Decisions pending (for the owner)
- None.
