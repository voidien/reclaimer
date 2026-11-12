## API: a milestone criterion names its parts (idea i075, first half, 2026-11-12)

The owner's yes to idea i075. `MilestoneCriteria.parts` looked inside the built-in `all_of` only, by class, so an addon's own
combining criterion (an `any_of`) hid what it held: its `items_made` items were never tracked and its `blocks_placed` count never
raised the placement cap. `api.milestone.MilestoneCriterion` now has `children()` (default: none), `all_of` returns its criteria
from it, and `parts` follows it. Nothing built in changes: `all_of` was the only combining criterion.

The idea's second half (a warning at load when `milestone_reached` names an unknown or later milestone) is not done and stays on
the approved list.

Tests: `ReplicatorLogicTest.partsLookInsideAnAddonsCombiningCriterion` (unit; it boots the game, so `./gradlew test`, not `fastTest`). Fault check, caught: `parts` looking inside `all_of` only, by class ("22 tests completed, 1 failed").
