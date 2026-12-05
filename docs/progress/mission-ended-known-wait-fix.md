## Tools, a dead agent in a wait with no timeout, or in a worktree another job holds, ends again (2026-12-05, mission-ended-known-wait-fix)

Fixes the review findings on mission-ended-known-wait. Mission Control's `has_ended` let any known wait keep a card whose session was
over from ending, unless its call was out past its own timeout. Two paths broke that promise, both reproduced by the review:

- A pending call that names no timeout was never overdue: a Bash call with none (two of every three waits in the transcripts) or a
  helper call. A session that died mid-wait read as running on its PR line and lane for the whole 24-hour window, with no "ended" item.
- `fill_waits` stamps "the heavy queue" on every started card in the queue's worktree, so a dead agent with no call came back as
  running whenever a newer agent in the same worktree held or waited for the heavy lock, and could not be marked redone.

Now a wait keeps a card working only while its own pending call may still be running (`glance.wait_may_hold`): the call's own timeout,
else 600 s for a Bash call (the most a foreground one can run), plus the usual two-minute grace. A helper or monitor call that names no
limit, or no pending call at all, cannot keep a dead session's card alive. The silent alert (`silent_reason`) is unchanged.

Tests (tools/test_mission_collect.py): a dead session in a timeout-less Bash wait and in a helper wait ends, a young Bash wait still
holds; a dead card with no call in a worktree holding the queue ends; a dead attempt in a timeout-less wait is redone by a finished redo.
Four faults through tools/fault.py, all caught.

Not seen in a client: no player text (a tools change).

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205a-da-mission-ended-known-wait-fix-1: a Bash wait that names no timeout is held to 600 s (the Bash tool's ceiling) before a dead session's card counts as ended: the longest it can really run, so a live agent is never called ended early.
- Decided alone, yours to undo: n1205a-da-mission-ended-known-wait-fix-2: a helper or monitor call that names no limit, or a queue wait with no call of the card's own, no longer keeps a dead session's card from ending (as before mission-ended-known-wait): nothing bounds such a wait, and a dead session's helper call cannot return.
