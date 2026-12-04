## Tools, Mission Control warns before a plan PR starts when live work already changes its files (2026-12-04, mission-plan-overlap)

Round 3, idea 4, in `tools/mission/glance.py` (and one field in `collect.py`), no page change:

- **A new heads-up kind, `plan_overlap`** (`glance.plan_overlap_items`, `HOW` = heads_up), one item for each plan change that could start now: not landed, in no lane (no agent line of any lane, no live work folder holds it) and every `dependsOn` landed. Its paths are compared with the files of the live work folders (`overlap_ignore` files never count). Up front: `The next Ships plan change, "Helm keeps its target", would change files the Held bodies lane is changing now.` (two lanes: "the Helm controls and Held bodies fixes lanes are changing now"; the main checkout is "the main checkout is changing"); the shared files are behind the tap (the item's `detail`); it jumps to the open branches box.
- `collect.stage_prs` carries each unlanded PR's paths as `files` (a landed one's are empty), since the snapshot only had a count. The phone's slim snapshot still drops the PRs, so it does not grow.
- A path in a plan that ends in `/` names the files under it, and one with a `*` is a pattern.
- `docs/debug-commands.md`: Mission's row names the new alert.

Tests (`tools/test_mission_collect.py`, `OverlapAlert`): a ready PR sharing a file gives one item with its words and detail; two trees are named together; a PR whose dependency has not landed gives none (and the same PR once it has, and a dependency no PR names); a PR in a lane or a live tree gives none; ignored files give none (and one without the ignore list); no shared file or no live tree gives none; a tree that is not live gives none; a folder path; the kind is a heads-up; the snapshot carries an unlanded PR's paths only; the closed-set test raises it with the rest. Faults (`tools/fault.py`, each failure read, 6 caught): the dependsOn check skipped; the in-a-lane check skipped; the folder match dropped; live trees not filtered; the changed-file match dropped; the ignore list dropped. Two other faults (the PR side's ignore filter, which the tree side already covers) showed that filter redundant, so it was removed.

Not seen in a client: the alert uses the existing strip, branches box and chip; only its sentence is new, and it is tested for plain words.

## Decisions pending
- n1204p-da-mission-plan-overlap-1: only plan PRs that could start now (not landed, in no lane, every dependsOn landed) are checked, so the alert is never about work that cannot start yet.
- n1204p-da-mission-plan-overlap-2: a PR counts as "in a lane" when any lane line (even a finished or failed one) or live work folder holds its slug, so a handed-back PR is not warned about as if nobody had started it.
- n1204p-da-mission-plan-overlap-3: a dependency that no plan PR names counts as not landed (no alert), since the alert is only worth raising for work that can really start.
- n1204p-da-mission-plan-overlap-4: the target is the open branches box, as the other overlap alert's is, so no page change is needed.

## Known issues
- None.
