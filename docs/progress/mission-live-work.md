## Tools, Mission Control lists live work with its changed files, including dirty trees on main (2026-12-04, mission-live-work)

Data for the page's live-work view (round 3, item 1; items 2 and 6 read it), in `tools/mission/collect.py` and `glance.py`:

- **Trees listed.** `collect_worktrees` also lists a tree that is on main (its branch is an ancestor of `origin/main`) when it has changed
  tracked files: a session editing in the main checkout or an idle tree with a stray edit. Such a tree has `ahead` 0 and `on_main` true.
- **Files per tree.** Each tree carries `files`, capped at 200 (`files_more` counts the rest): the files its commits change against main
  (`git diff --name-only origin/main...HEAD`, read once per HEAD and `origin/main` sha) then the working part (`git status --porcelain`,
  read on every collect, `-uno` on a tree on main so untracked files are only counted off main).
- **`snapshot["live_work"]`**: `[{tree, branch, slug, files, files_more, agents, live, label}]`, from `glance.live_work`. A tree is live
  when a started shipper (build, land or fix agent) works in it, it has changed files, or its newest commit is under `worktree_hours` old.
  A reader never makes a tree live nor shows in `agents`. The label is the plan PR's title when the slug is one (plan files now carry
  `titles` per slug), else the name of the lane working in it (a run with no workflow name is skipped), else the branch in words, passed
  through `sections.title_plain`.
- **Alert.** `glance.unshipped_worktrees` already took any tree with changed files, so the dirty trees on main join the worktree
  heads-up now that they are listed, unless a started agent works in them.

Cost: the status read per collect is the 0.29 s the plan measured for 82 trees; a real collect here took 1.2 s in all.

Tests (`tools/test_mission_collect.py`, class `LiveWork`, in a temp repo with `git worktree add`): a dirty tree on main is listed with its
tracked files only and a clean one is not; untracked files count off main; an edit between two collects shows with HEAD unchanged; the
committed part is read once per head and origin; the 200 cap; a started shipper makes a tree live, a reader (even one naming the branch)
neither does nor is listed in `agents`; labels from the plan title, the lane and the branch; a stale started card does not take the slug;
the alert fires for a dirty tree on main with no shipper and not with one; the snapshot carries `live_work`. Faults (`tools/fault.py`, each
failure read, all caught): the status part cached by head; the busy filter dropped; the reader filter dropped (first missed: the reader
test did not check `agents`, now it does); the committed part uncached; `-uno` on every tree; the `wf_` lane name skipped; the slug from
the first shipper instead of the branch's.

Not seen in a client: no player text and no page change; the data is not drawn yet (items 2 and 6).

## Decisions pending
- n1204p-da-mission-live-work-1: the working status is read on every collect (about 0.3 s for 82 trees), only the committed part is cached, so an edit shows at once.
- n1204p-da-mission-live-work-2: dirty trees on main join the worktree heads-up unless an agent works in them, as every dirty tree already did.
- n1204p-da-mission-live-work-3: untracked files are listed only off main, because the main checkout always holds stray untracked notes.
- n1204p-da-mission-live-work-4: every listed tree gets a human label (plan PR title, lane name, else the branch in words) so the page never shows a slug.
- n1204p-da-mission-live-work-5: `live_work` lists every tree that holds work with a `live` flag, so the page decides what to hide.

## Known issues
- None.
