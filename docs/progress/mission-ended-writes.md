## Tools: Mission Control calls a dead workflow agent ended, and a landing checker no reader (2026-12-04, mission-ended-writes)

Two review findings on Mission Control (r3, group A-3), both in `tools/mission/collect.py`:

- **A workflow agent of a dead session is "ended", not "maybe stalled".** `session_ended` was only set for a subagent with no journal, so a
  workflow agent still marked started in its journal, whose conversation was over, read "has been quiet for 3.3 h while still marked
  working; it may be stalled" for the whole 24 h window and counted in the 12 h stalled figure. Now any working card whose session is
  not live is ended: `silent_reason` skips it and `ended_items` gives the heads-up "ended without a result". A workflow resumed in a live
  session is read from its newest copy, which is in that session's folder, so it is not called ended.
- **A checker that lands keeps its worktree.** A reading-kind agent (check, verify, review, read, plan, explorer) counted as a reader
  unless it edited or ran `git commit`. `WRITE_COMMAND` (replacing `GIT_COMMIT`) also counts `tools/ship.sh`, `tools/land.sh`,
  `tools/fault.py`, `git merge|push|rebase|cherry-pick|am|reset|apply|stash` (with `-C dir` or `-c x` before the verb) and an in-place
  `sed` (`-i`, `-Ei.bak`, `--in-place`).

Tests (`tools/test_mission_collect.py`): a started workflow agent of a dead session is ended with the heads-up item and nothing silent; a
workflow resumed in a live session is read there and not ended; fourteen landing or tree-changing commands keep a checker's tree; four
look-alike reading commands (`sed -n`, `git log --grep merge`, `git diff`, a grep) leave a reader. The old test
`test_a_workflow_agent_with_a_journal_is_never_called_ended` was the wrong rule and is replaced. Faults (`tools/fault.py`, one chain of 14,
all caught, each failure read): the session rule put back to subagents only; each of ship, land, fault.py, merge, push, rebase,
cherry-pick, am, reset, apply, stash, `sed -i` and `--in-place` taken out of the pattern.

Not seen in a client: no player text; the page's wording is the existing "ended without a result" line.

## Decisions pending
- n1204t-da-mission-ended-writes-1: the write patterns match command text, so a read that names a landing script (`sed -n 1,5p
  tools/ship.sh`) or a read-only git form (`git stash list`, `git apply --check`) keeps a checker's tree. Kept simple: that direction only
  shows a reader as working in a worktree, never hides a lander.

## Known issues
- None.
