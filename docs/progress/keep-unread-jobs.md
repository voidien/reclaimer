## Fix: the Replicator keeps the items it can't read (review step 6b, part 1)
- **State: written, not yet built or tested** (the conversation was handed off here). Next: `./gradlew compileJava`, `tools/gametest.sh main "aGoneModsItemsWaitInTheReplicator,anUnreadableJobGivesBackWhatItTook"`, the faults below, the reviewer agent (saved data), then `tools/ship.sh`.
- `replicator/ReplicatorJob` gains `unreadResults` and `unreadItems` (raw tags, through `ModCodecs.keepingUnread`), written back; a 7-argument constructor keeps new jobs and the client's copy as before.
- `replicator/ReplicatorData` gains `unreadJobs` (whole jobs that can't be read) and `unreadItems` (the output's unread list), saved after the rest of `jobs` and `buffer`, never synced; every wither carries them; `withUnreadItems` appends.
- `ReplicatorLogic`: a cancel sends the job's unread items to the output's unread list; a finish sends its unread results there (its unread paid items are used up, as the readable ones are); a body gone sends the ended jobs' unread items there, in the same save as the jobs' end.
- Test: `ReplicatorGameTests.aGoneModsItemsWaitInTheReplicator`. Faults to run: the job's codec back to `eachOnItsOwn` for items; `withUnreadItems` dropped from cancel, from the finish, from `loseBody`; a wither (`withBuffer`) passing `List.of()` for `unreadItems`.
- The Fabricator (`FabricatorJob`, `FabricatorBlockEntity.JOBS_CODEC`) is part 2.

## Decisions pending (for the owner)
- **A dead body's unreadable job items wait in the Replicator's output list, not in its wreck** (a wreck holds stacks; these can't be read as stacks). They come back in the output when their mod does. Default taken; easy to move into the wreck's raw contents later.
