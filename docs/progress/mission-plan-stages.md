## Tools, Mission Control gives each plan PR its evidence stage (2026-12-04, mission-plan-stages)

Round 3, the plans' side of the merge evidence, in `tools/plan_progress.py`, `tools/mission/collect.py` and `glance.py`; no page change:

- **`plan_progress.read_prs(path)`** returns `(prs, warnings)`: each PR whole as `{slug, order, title, kind, depends_on, paths, player_text}` in the plan's order. `depends_on` reads `dependsOn` or `depends_on`; `paths` come from `create`, `change` and `files`, each item cut at its first ` (` (the comment after the path); `player_text` comes from `playerText` or `clientLook`. A plan where no PR has either field gets a plain warning, kept on the plan and in its source's detail line. `read_plan` and the command line are unchanged (they share a loader).
- **Stages, in `collect.collect_plans`** (through `stage_prs`): every PR of every plan gets `landed`, its merge hash and time, `ci` (green, waiting after the last green full run, or unknown), `look` (seen, not seen, missing, n/a) and `stages {planned, in_lane, landed, ci, looked}`. The whole merge log is read, so a PR that landed days ago, long past the page's last 15 merges, keeps its hash and test stage. The last green run is only known after the plans are read, so the snapshot calls `restage_ci` once it has it.
- **Health, in `glance.plan_health`:** `health.plans` stays a list (the page maps over it) but each entry carries `key`, the plan's folder stem (`control-panel-plan-1203`), and `counts` {planned, in_lane, landed, ci, looked, to_look}: how many PRs reached each stage. A PR in a lane counts for `in_lane` while a live work folder holds it (landed PRs count as having passed it); `to_look` is landed PRs with player text that no client look covers. `working_now` lists the plain titles of the PRs in a lane now. Counts and lists, never a percent. The old fields (`name`, `landed`, `total`) stay.
- `docs/debug-commands.md`: the collector's and `plan_progress`'s rows name the new fields.

Tests (`tools/test_plan_progress.py`, `tools/test_mission_collect.py`): `read_prs` cuts "path (comment)" and reads both schemas; a plan with neither field warns (an empty field counts as present); a PR landed 5 days ago, beyond the last 15 merges, keeps its hash and green stage and a later one is waiting; the stage is set afterwards when the green run is known later; look stages and `to_look`; the key is the folder stem and not the display name; the warning reaches Health and the source's detail; a live tree puts its PR in a lane until it lands; a plan with no PR records still counts. Faults (`tools/fault.py`, each failure read, all 9 caught): the `dependsOn` read dropped; the `clientLook` read dropped; the comment cut dropped; the warning dropped; keyed by display name; the ci stage always unknown; the merge looked up in only the last 15; the in-lane match dropped; `to_look` dropped.

Not seen in a client: no page change; the stage data reaches the page in a later step.

## Decisions pending
- n1204p-da-mission-plan-stages-1: Health's `plans` is keyed by folder stem as a `key` field on each list entry rather than as a dictionary, because the page maps over the list and changing its shape belongs to a page step.
- n1204p-da-mission-plan-stages-2: stages are counted per plan as PRs that reached each stage, never as a percent, so the page can say "7 landed, 5 passed a full run" in words.
- n1204p-da-mission-plan-stages-3: a PR counts as client-looked only on a seen note (not for "n/a"), and `to_look` names the landed PRs with player text and no look, so a silent one is never hidden.
- n1204p-da-mission-plan-stages-4: the snapshot carries each PR's file count and whether it has player text, not the lists, to keep the phone's snapshot small; `read_prs` still returns them for later steps.

## Known issues
- None.
