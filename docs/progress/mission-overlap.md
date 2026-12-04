## Tools, Mission Control warns when live lanes or worktrees change the same files (2026-12-04, mission-overlap)

Round 3, item 1's alert, in `tools/mission/glance.py` (reads the `live_work` trees of the last PR; no page change):

- **One alert for each set of trees that share files.** `glance.overlap_groups` takes the live trees (a started shipper, changed files, or a
  recent commit) and groups the files two or more of them change by the set of trees that change them: three trees on the same 3 files are
  one item, two different pairs are two. The new `needs_you` kind `overlap` is a heads-up (`HOW`), its target is the open branches box.
- **Words.** Up front: "Three lanes are changing the same 3 files: Helm controls, Held bodies fixes and CC item 4." The lane labels are
  `live_work`'s plain labels (a label two trees share gets its folder after it); the file names are only the item's `detail`, for the tap.
  The page draws no `detail` on a Needs you item yet, so the names show once a page step does (idea below).
- **Folded into a worktree item.** When the existing "worktrees hold work not on main" item names one of the trees of a group, the sentence
  is appended to that item (and the files to its `detail`) instead of a second item. Lanes with an agent at work have no worktree item, so
  their overlap stands alone.
- **Ignored files.** `overlap_ignore` in `thresholds.json` (read by `read_limits` as a list of patterns; a bad value falls back with one
  line in `limits_errors`): `src/generated/*`, `docs/known-issues.md`, `docs/recipes.md`, `docs/reachability.md`, the generated `en_us.json`,
  `PROGRESS.md` and `docs/progress/*`. A `*` takes a `/`.
- `collect.py` takes the plan titles from the new `glance.plan_titles`, so `glance()` and the snapshot's `live_work` use one function.
- `docs/debug-commands.md`: the strip's list and the limits' list name the new kind and key.

Tests (`tools/test_mission_collect.py`, class `OverlapAlert`, and the closed-set test now raises `overlap`): two trees on one file give one item
with the labels up front and the file in `detail`, which passes the plain-text lint; three trees on three files give the one sentence; two
sets of trees give two items; the ignored files alone give none (and with an empty list they give one); a tree with nothing live is left
out; a tree the worktree alert names takes the sentence into that item; two working lanes beside a worktree item stand alone; the limits
file carries the list and a bad one falls back. Faults (`tools/fault.py`, each failure read, all caught): the ignore check dropped; the
grouping broken (a group for each file); the fold off; the live filter dropped.

Not seen in a client: the page does not draw `detail` yet; the sentence shows in the Needs you strip as it is.

## Decisions pending
- n1204p-da-mission-overlap-1: files are grouped by the set of trees that share them, one item for each set, so three trees on the same files are one sentence, not three.
- n1204p-da-mission-overlap-2: the lane labels are up front and the file names only in the item's `detail`, so the strip stays plain English at 390 px.
- n1204p-da-mission-overlap-3: the sentence joins an existing worktree item when it names one of the trees, so a tree is never listed twice in the strip.
- n1204p-da-mission-overlap-4: `overlap_ignore` holds patterns where a `*` takes a `/`, so one line covers a whole folder.

## Known issues
- None.
