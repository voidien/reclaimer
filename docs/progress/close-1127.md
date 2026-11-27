## close-1127: docs only: the stretch's close: shuffled orders run and one leak found, one idea filed as later, the answered archive trimmed, the notes folded (2026-11-27)

The close of the solo stretch of 2026-11-27.

- **The shuffle tool's first real runs** (`tools/gametest.sh --shuffle SEED`, `shuffled-batch-order`, 74e215d03), on main at 74e215d03, each a full suite on the usual world: the main suite with seeds 1127, 2, 3, 4, 5 and 7 passed (1,848 tests each), and the Aeronautics suite with seeds 1127 and 2 (219 each). **Seed 6 on the main suite fails one test, both times it was run:** `FarScreensGameTests.aMachineJoinsTheFarScreensListWhenPlacedOrOpenedByHand`, "a placed machine did not join: FarScreens[rows=[], unread=[]]". The machine is placed and its row is missing; the test is in the default batch, so an earlier batch in that order leaves something that decides it. Not found in the time left: it is a line in `docs/known-issues.md` ("Tests and tools") with the command that shows it, and the next thing to look at. `main`'s own order passes, so no check of a branch is red by it.
- **Filed as later** (`docs/approved-ideas.md`, "Later", UI and HUD): the Swarm's one-block outline hides near a deployed schematic (the owner's answer on row `n1127e-swarm-outline-near-schematic`).
- **`docs/known-issues.md`:** the line on a string or list config option whose default changed now says the common config has none today, and that the client config's one list is skipped whole.
- **`docs/history/running-decisions-answered.md`:** the Running Decisions page's older answered lines, moved word for word by `build.py trim`.
- The page stands at no open row: the owner kept the lift gap of `release-lift-margin` (71720fc07; row `n1127g-release-lift-gap`, answered 17:31).

Known issues: the far-screens test in shuffled order 6 (above); in `docs/known-issues.md`.
