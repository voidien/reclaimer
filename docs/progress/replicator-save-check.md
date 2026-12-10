## Tools: a loaded Replicator queue with a job id twice is said in the log (replicator-save-check)

2026-12-10, a log line under the standing yes (backlog row n1201d-replicator-save-check).

- Closes: n1201d-replicator-save-check

## What was built
- `replicator/ReplicatorData`: the load still mends a queue whose jobs share an id (`ReplicatorLogic.distinctIds`, L132), and now warns in the log with each job given a new id; `ReplicatorLogic.mendedLines` writes them ("job 2 (void_reclaimer:replicator/a) was saved with id 7, which job 1 has too: now 2"). Nothing loaded or saved changes; a queue whose ids are its own says nothing.
- Test: `ReplicatorLogicTest.theLoadSaysEachJobGivenANewIdAndNothingForAQueueLeftAsItIs`.
- The `replicator unread` row in `docs/debug-commands.md` says where the line is; the backlog line is gone.

## Decisions pending (for the owner)
- (Decided alone: tools; row `n1210n-da-replicator-save-check`.) The line names the jobs, not the player, as the idea asked: the attachment's codec is not told whose data it reads, and passing the player in would change the load path for a log line. One warn line a load, as `ModCodecs` says an item it can't read.

Not seen in a client: a server log line.
