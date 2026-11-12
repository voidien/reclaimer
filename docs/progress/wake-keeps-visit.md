## Fix: losing a shell no longer writes over what its wake wrote (2026-11-12)
- The mod review of 2026-11-06 ("`Links.wake` stores the Replicator data from before the shell's arrival", older, confirmed): when a shell is lost its item-paid Replicator jobs end. `Replicator.leftBy` works that out before the mind moves home, and `Replicator.settle` stored that older data after the move, so a dimension the move marked as visited (`noteDimension`) was written over and a set-foot milestone waited for the next login. The same held for `Links.leaveWreck` and the death drops.
- `Replicator.settle` now stores `ReplicatorLogic.endJobs(now, lost)`: the data as it is now, with only the jobs and the unread items taken from what `leftBy` worked out. The order of the saves is unchanged.
- Test: `RecipeInputsTest.endingALostBodysJobsKeepsWhatWasWrittenSince` (a unit test of the pure rule). Fault check: taking the visited list from the older data is caught.
- `HANDOFF.md`: the Station Core's growing storage is no longer "left"; it is built (16 to 512 slots).

## Known issues
- No GameTest drives a lost shell's wake across two dimensions with an item-paid job queued; the existing lost-shell tests cover that the jobs still end.
