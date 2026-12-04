## Tools, Mission Control's review fixes: looks owed, the main checkout, stacks and a slimmer phone snapshot (2026-12-04, mission-r3-glance-fixes)

Round 3 review findings (fix:r3-A-4), all five "should" items, in `tools/mission/collect.py`, `glance.py` and `server.py`:

- **Looks owed only for player text (mission-plan-stages).** Each plan PR now carries `needs_look`: the plan says it has player text, or its merge changed player-text files by `tools/ship.sh`'s rules. `to_look` counts only those; the `looked` stage is true for a landed PR that needs no look, so looked and to look add up. On the live data the Control panel plan said 8 to look where only 1 was owed. `collect.changed_in` is read once per merge now (a cache: a merge's files never change).
- **One rule for who works in a tree (mission-live-work).** `glance.tree_agents` is the one match `live_work` and the worktree alert share: by folder, or by branch only when the branch names work (never `main` or a detached head). The alert stays quiet only for a started shipper (build, land, fix, or one that merged), as the spec says. An agent on main in another folder no longer hides the main checkout's changes.
- **The main checkout in plain words.** The worktree alert says "The main checkout has 1 changed file not committed." on its own, before the worktrees sentence, with the folder and branch behind the tap; `live_work` labels it "the main checkout", so the overlap sentence does too.
- **Stacks are not overlaps (mission-overlap).** `collect_worktrees` marks a tree whose head stands on another off-main tree's head (`stacked_on`, asked only for trees that share a file, cached by `is_ancestor`); `overlap_groups` leaves a file to the lowest tree of a stack, so a stack alone raises nothing and a side branch still overlaps it once.
- **Slimmer phone snapshot.** `server.page_view` cuts each plan to `{name, key, landed, total}`, drops `files`, `files_more` and `stacked_on` from the worktrees and live work, and keeps the last green run's waiting merges as a count. The whole snapshot keeps them all.
- `docs/debug-commands.md`: the collector's and server's rows say so.

Tests (`tools/test_mission_collect.py`, `tools/test_mission_server.py`): a server PR whose note says "Not seen in a client:" owes no look, a plan PR with player text does, and a PR the plan calls silent but whose merge changed the HUD does too; looked plus to look equals landed; an agent on main in another folder does not hide the main checkout, and live work agrees; only a shipper makes a tree busy; the main checkout's plain sentence, its tap detail and label; a real stacked branch in a temp repo names the tree below it and gives no overlap while a side branch overlaps once; a stack of three trees in the alert; the slim snapshot without plan PRs, file lists and waiting hashes. Two older assertions changed with the rule: a landed PR with no player text is now looked. Faults (`tools/fault.py`, each failure read, all 12 caught): the looked stage back to "seen" only; `to_look` without the player-text test; `needs_look` from the plan only; busy by any started card on the same branch; busy by any non-reader; the main checkout sentence dropped; its label back to the folder; the stack filter dropped; `stacked_on` never filled; the slim pipeline, green and live work each left whole.

Not seen in a client: no page change; the alert wording reaches the page through the Needs you strip, checked by the tests' plain-words rules.

## Decisions pending
- n1204t-da-mission-r3-glance-fixes-1: a PR needs a look when the plan says it has player text or its merge's files do, either one, so a plan that left out its player text never hides an owed look.
- n1204t-da-mission-r3-glance-fixes-2: the worktree alert keeps quiet only for a started shipper, not for a checker or planner in the tree, following the mission-live-work spec.
- n1204t-da-mission-r3-glance-fixes-3: "the main checkout" is the tree whose branch is main (git lets only one tree have it), with no new field in the snapshot.
- n1204t-da-mission-r3-glance-fixes-4: other worktrees keep their folder and branch in the alert sentence as before; only the main checkout moved its names behind the tap, to keep this PR small (a plain-label rewrite for all trees is an idea below).
- n1204t-da-mission-r3-glance-fixes-5: a stack's shared files go to its lowest tree, so a side branch that touches them overlaps the stack once, named by the lower lane.

## Ideas for the owner
- Name every worktree in the alert by its live-work label (plan title or lane name), with folders and branches behind the tap, as the main checkout now is: the presentation rule asks for it and the label is already computed.

## Known issues
- None.
