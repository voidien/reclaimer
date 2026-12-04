## Docs: lane prompts send unit work through the light lock (2026-12-03, lane-light-lock)
- The owner asked (2026-12-03, in chat) what would have made the 13-hour vanilla kit 3 lane (`wf_477f994c-7d7`) faster. Timed against `/tmp/void-reclaimer-heavy-jobs.log`: 59% of the lane's 784 min was spent queued for the heavy lock, 29% running heavy jobs, and 12% on the model's own steps. The lock was 100% busy from 08:36 to 16:36. The lane's prompt had sent every Gradle step and fault run through `tools/heavy.sh`, so 40 unit-only jobs waited 148 min for 36 min of work, though `tools/light.sh` runs them beside a heavy job. The owner said yes to writing this down. `docs/agent-tiers.md`, "How to spawn", now says which jobs are heavy and which are light, that a PR's look and its GameTest faults share one heavy script, and that a lane whose plan fans out gets a second worktree once the lock has room.
- Tests: none (docs only).

## Decisions pending (for the owner)
- The wording and placement of the heavy-or-light paragraph in `docs/agent-tiers.md` (n1203u-da-lane-light-lock): decided alone (a tool and docs choice in the decide-and-log trial), yours to undo.
