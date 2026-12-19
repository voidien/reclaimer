## Repair Bay: the orbit catch-up leaves a vessel a bay keeps where it woke (`bay-hold-catchup`)
- Fixes half of the known issue `bay-hold-joined-after-reload`. A bay with part of its frame not loaded (as right after a reload, when its frame reaches past the 32 blocks the catch-up holds loaded round the vessel) judges nothing, so a vessel it kept was not on the hold list, and the catch-up could fly it on along a black hole's pull into the frame. The catch-up now counts as joined, and leaves where it woke, a vessel a loaded bay holds or would hold as saved: formed, the vessel wholly inside its box, not let go, whatever the bay's status (`BayHolds.heldOrKept`, `RepairBayBlockEntity.wouldHold`). Its speed and any other vessel inside are left out: staying where it woke is the safe side.
- Left of the issue: a bay block whose chunk loads after the vessel woke (the issue file names a likely fix).
- Docs: the bay-hold item of the crash plan in `docs/design/ships-and-stations.md`.
- Tests: `BayHoldGameTests.aDeckInABaysBoxWokenBeforeTheBayJudgesStaysWhereItWoke` (spot 1,549,000): a bay formed, then its far chunk let unload (`UNLOADED`, formed as saved), a deck laid inside its box, not held, woken as if back after 200 ticks away: its catch-up outcome is a stay as `JOINED` (before, `OUT_OF_REACH`, as the fault check shows).
- Faults (`tools/fault.py`, 3): the catch-up's flag without the bay; `wouldHold` false when formed; `heldOrKept` skipping the loaded bays.
- Known issues: `bay-hold-joined-after-reload` narrowed to its case (2).

## Decisions pending (for the owner)
- (n1219b-da-bay-kept-catchup) The catch-up leaves where it woke any vessel wholly inside a formed bay's box and not let go, even one the bay would not take yet (too fast, or crowded with another): staying put is the safe side, and such a vessel near a black hole is rare. Decided alone (an implementation detail of a bug fix). Keep, or Undo it (then it asks the bay's speed and crowd rules too).
