## Tools: verify fails when a reachable count falls (2026-12-18, reach-count-verify)

The owner's Build it on n1217q-idea-reach-count-verify: a false hole sat on the reachability page 8 days before the content audit found it.

- `python3 tools/reachability.py --check-drop [REF]` reads `docs/reachability.md`'s table and REF's copy (`origin/main` by default, through `git show`) and fails naming each count that fell, in a scenario both pages have (a new or renamed scenario has nothing to fall from). It runs no recipe read, so it needs no jars.
- `tools/verify.sh` runs it (step `reachability-drop`) whenever a branch changes `docs/reachability.md`, after `tools/ship.sh` has merged main, so the compare is against the page as main has it.
- A drop that is meant (an item taken out of the game) passes with `REACH_DROP_OK=1` in the environment, said in the PR note.
- Test: `tools/test_reachability.py` (the table read, a fall in two columns named, a rise and a renamed row not); faults: a column left out, a renamed row compared, the count misread (3 of 3 caught). Tried by hand: one Create count lowered by one failed with its line; `REACH_DROP_OK=1` passed it.

Not seen in a client: a tool only.
Left: a hole made by a recipe change whose branch does not run `tools/reachability.py` is still not seen until someone runs it; running the full read in verify needs the jars and was left out.

## Decisions pending (for the owner)
- (n1218f-da-reach-drop-override) Decided alone: a meant drop passes with `REACH_DROP_OK=1` in the environment, said in the PR note, not with a line the tool reads in the note.
