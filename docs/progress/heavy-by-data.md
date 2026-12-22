## 2026-12-22: A body size says itself whether it turns with its weight (`heavy-by-data`)
- Step 4 of the new bodies (row `n1222x-go`). Which bodies swing round slowly, the slower the heavier, was fixed in the code as "rank 2 and up". It is now the size class's own `turns_with_weight` (`SizeClass.turnsWithWeight`, read through `heavy()`), carried to the body's stats (`BodyStats.turnsWithWeight`). A size that says nothing goes by its rank as before, so an addon's sizes turn as they did.
- The Mech says false and the Colossus true, so the Diver can take a rank between the Drone and the Mech without the Mech turning slowly. Nothing changes in play.
- `BodyStats` and `SizeClass` keep their older constructors; an addon that copies stats in `BodyStatsEvent` with the older one gets the rank's answer.
- Tests: `SizeClassWalkTest`, `BodyStatsTest` and `BodyHeadingTest` gain a check each.
- Seen to fail: the field ignored, forgotten by a later choice, ignored by the stats, and ignored by the turn, each caught (`tools/fault.py`).
- Not seen in a client: no change to see.
- Known issues: none.

Old wording: none.
