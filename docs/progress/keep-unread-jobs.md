## Fix: the Replicator keeps the items it can't read (review step 6b, part 1)
- Extensibility rule 9: a Replicator job's paid item or result from a mod that has gone was dropped at load (`ModCodecs.eachOnItsOwn`), and so was a whole job that couldn't be read and an output item. Now all of them are kept as saved and written back, through `ModCodecs.keepingUnread`.
- `replicator/ReplicatorJob` gains `unreadResults` and `unreadItems` (raw tags), written back after the rest; a 7-argument constructor keeps new jobs and the client's copy as before.
- `replicator/ReplicatorData` gains `unreadJobs` (whole jobs that can't be read) and `unreadItems` (the output's unread list), saved after the rest of `jobs` and `buffer`, never synced (the client never saves); every wither carries them; `withUnreadItems` appends.
- `ReplicatorLogic`: a cancel sends the job's unread items to the output's unread list; a finish (on the tick it's done, or later once there's room) sends its unread results there, and its unread paid items are used up, as the readable ones are; a body gone sends the ended jobs' unread items there, in the same save as the jobs' end. A job whose results are all unreadable stays cancellable for its refund, as before (`anUnreadableJobGivesBackWhatItTook`).
- Test: `ReplicatorGameTests.aGoneModsItemsWaitInTheReplicator`: the parse, the exact re-encode, the withers, a tick of work, a cancel, both finish paths, `loseBody` and a save round trip.
- Fault checks (`tools/fault.py`), all 7 caught, each by its own assertion: the job's unread items dropped at read; `withUnreadItems` dropped from the cancel, from each finish path and from `loseBody`; `withBuffer` passing `List.of()`; `advanced` dropping a job's unread lists.
- Review fixes (reviewer agent, 2026-11-06): **a job that took only items that can't be read still took items** (`ReplicatorJob.tookItems`): only its body cancels it, and that body's loss ends it and gives its dust back (`ReplicatorLogic.Lost.ended`, which `Replicator.settle` now reads, as nothing goes into `items` then). **A job saved before multi-output recipes keeps a gone single `result`** (read as `Codec.either(ItemStack, CompoundTag)`). The test now runs every wither. Faults: `canCancel` and `loseBody` looking only at readable items, the old result dropped, and `withItemMade` dropping the lists: all 4 caught, each by its own assertion.
- The design doc (`replicator-and-tools.md`) says unreadable job items are the one way items travel between bodies (the shared output list).
- The Fabricator is part 2 (`keep-unread-fabricator`).

## Known issues
- **A kept job that comes back can overflow the queue** (the reviewer's finding, client-only): kept jobs don't count towards the 5, so with 5 queued and one kept, the mod's return gives 6, and `ReplicatorScreen` draws the sixth row below the queue panel until a job ends. Needs a client check; the buffer already shows a "hidden" count, the queue could do the same.
- **(Older) `Links.wake` stores the Replicator data from before the shell's arrival** (`Links.java:508` then `:536`): a dimension change in between (`noteDimension`) is written over, so a set-foot milestone waits for the next login. The kept lists aren't touched. Fix: `settle` applies only the job removal to the current data.

## Decisions pending (for the owner)
- **A dead body's unreadable job items wait in the Replicator's output list, not in its wreck** (a wreck holds stacks; these can't be read as stacks). They come back in the output when their mod does. That list is shared by every body, so these are the one way items travel between bodies. Default taken; easy to move into the wreck's raw contents later.

## Ideas for the owner
- **A test that finds withers by reflection** (the reviewer's idea): every `with*` method of a record that keeps unread lists is called and must pass them on, so a new wither can't drop them. The body, the Replicator and the Fabricator all repeat this.
- **Unreadable jobs could wait instead of being given back** (the reviewer's idea): now that the codec keeps a gone result, a job whose results are all from a gone mod could wait at the back of the queue and finish when its mod returns, at the cost of a queue slot. Today it is given back when it reaches the front.
- **`link census` counting the Replicator's kept entries** (`debug/ItemCensus.java`), as suggested for bodies.
- **`debug replicator unread`**, or a count in an existing Replicator debug line: how many saved jobs and items a player's Replicator keeps unread, so a missing addon is easy to spot.
