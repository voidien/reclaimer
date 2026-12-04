## Tools, Mission Control's plan heads-up names plan work by its title and says "the next" only when it is (2026-12-04, mission-plan-overlap-words)

Review findings on `mission-plan-overlap` (round 3), in `tools/mission/glance.py`:

- **A live tree building a plan change is named by its work, not as a lane.** `live_work` gives each tree a `plan_pr` flag (its label is a plan change's title); the new `glance.trees_phrase` names such a tree `the lane building "Helm keeps its target"`, the main checkout as a place ("the main checkout", also when other trees are named beside it), and the other lanes together ("the frame lag and bin sorter lanes"). Before, a plan title was run unquoted into the lane slot ("files the Tools, Mission Control's Sections tab opens each section with plain… lane is changing now"), and the main checkout beside a lane came out as "the X and the main checkout lanes".
- **"The next" only when it is true.** When one change of a plan can start now its item still says `The next Ships plan change, "…"`; when two or more can, each says `A Ships plan change that can start now, "…"`, so two items no longer both claim to be the next.

Tests (`tools/test_mission_collect.py`, `OverlapAlert`): the two older wording tests now expect the plan-work wording; a main checkout, two lanes and a plan tree together, and the main checkout alone; a long real plan title on a live tree is quoted and reads plainly (`plain_problems`); two ready changes of one plan are not both "the next", and a change waiting on the other leaves one "next". Faults (`tools/fault.py`, each failure read, 3 caught): `plan_pr` always false (the plan title back in the lane slot); "the next" always; the main checkout counted as a lane.

Not seen in a client: only the sentence of an existing heads-up changes, and every form of it is tested for plain words.

## Decisions pending
- n1204t-da-mission-plan-overlap-words-1: "the next" stays when a plan has only one change that can start now and becomes "a ... change that can start now" otherwise, since that keeps the common case's wording and is always true from the data.
- n1204t-da-mission-plan-overlap-words-2: the order in the sentence is the main checkout, then the lanes named together, then the plan work, each quoted title on its own, so a long title never splits a list of short lane names.

## Known issues
- None.
