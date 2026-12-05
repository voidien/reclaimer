## Tools, an agent flagged ended stays running until it has been quiet, and its Details say it ended (2026-12-04, mission-ended-not-running-fix)
Three review findings on mission-ended-not-running (ce874adb3), each re-checked against the code; the second and third are the same fix.
- **One gate for "ended".** A new `glance.has_ended` (started, `session_ended`, and quiet for `quiet_s`) is now what `is_working`, the PR line's stage choice, `redone_map`, `ended_items` and `tree_agents` all ask. Before, `is_working` and the tick dropped a `session_ended` card at once while the Needs strip waited `quiet_s`, so a wrongly flagged live agent (or one in its first seconds after a real end) was a grey "■" that nothing asked about. Now the tick, the lane, Right now, the worktree's agents, the redo and the strip change together. This replaces n1204v-da-mission-ended-not-running-2 (which had a dead-flagged card end at once).
- **Details agree with the tick.** `glance()` sets `ended_no_result` on a card that has ended and was not redone (on the snapshot's own card too, as with `redone_by`), and `server.CARD_FIELDS` carries it. The page's agent block then says "ended without a result" and "ended HH:MM" in place of "started" and "quiet …", and `toolsStale` no longer refetches the tool list of such a card (or a redone one) every few minutes.
- **Tests.** `tools/test_mission_collect.py`: one new (a flagged card quiet 30 s is running on its line and lane, counts in its worktree, is not redone and asks nothing; at `quiet_s` it ends, asks and carries `ended_no_result`). `tools/test_mission_server.py`: the ended test now checks the Details words and the slim field; the redone test's ended card is quiet 10 min (it was 60 s, under the new gate). 7 faults, each caught and the failure read.
- **Not seen in a client:** a Mission Control page change, checked through the node page harness only; no game text changes.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204v-da-mission-ended-not-running-fix-1: the page reads a derived `ended_no_result` set by the glance rather than the raw `session_ended` the review suggested: the page does not know `quiet_s`, so the raw flag would bring back two gates.
- Decided alone, yours to undo: n1204v-da-mission-ended-not-running-fix-2: `redone_map` uses the same gate, so a card flagged ended but still writing is never shown as redone while its lane is running.

## Ideas for the owner
- None.
