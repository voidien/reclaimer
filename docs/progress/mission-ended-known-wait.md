## Tools, an agent in a known wait is never shown as ended (2026-12-05, mission-ended-known-wait)
`glance.has_ended` (the one gate for the "ended" tick, the lanes, the worktrees and the Needs strip) ignored a known wait: a live agent polling `tools/heavy.sh --wait` (or holding the heavy queue) for longer than `quiet_s`, with a wrong `session_ended` flag, got a false "ended without a result" item and a grey "ended" tick and dropped out of its lane's running. `silent_reason` already exempted waits for the "maybe stalled" alert; now `has_ended` does too, so the page, the lanes and the strip keep one rule.
- A card with a wait (`card["wait"]`) is not ended, unless its pending call is out past its own timeout plus `SILENT_GRACE_S` (a new `glance.pending_overdue`, shared with `silent_reason`): that call should have returned, so a session that really ended mid-wait still ends after a few minutes instead of showing as working forever.
- Test: `tools/test_mission_collect.py`, one new (a quiet, flagged card in the heavy queue stays running on its line and lane, asks nothing and carries no `ended_no_result`; with its call overdue it ends and asks). 2 faults, each caught and the failure read.
- **Not seen in a client:** no page text changes; the glance data only.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205a-da-mission-ended-known-wait-1: a known wait keeps a card from ending only until its pending call is past its own timeout plus the 2-minute grace, as the "silent" alert already counts it: a session that really died mid-wait would otherwise read as working for good.

## Ideas for the owner
- None.
