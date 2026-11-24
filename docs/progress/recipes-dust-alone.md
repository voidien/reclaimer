## `docs/recipes.md` shows a recipe's price in dust alone beside its price with components (2026-11-23, recipes-dust-alone)
**Asked by:** the known-issues sweep of the stretch of 2026-11-23 (order item 3): the line from `playtest-dyson-tier1`, "`docs/recipes.md` gives a recipe that takes components at its price with them (the Launch Controller: 64/41/20/60 with 2 circuits and a power cell) and not its price for dust alone (90/65/20/70)". On the Running page as `n1123q-recipes-dust-alone`.

**Why:** 127 of the Replicator's 211 rows take components and so have two prices in the game ("One row with two prices", the owner's answer of 2026-11-15). The list gave only the one with components, so a reader planning a first Launch Controller with no circuits in hand found a price the game would not take.

**Built (tools and docs only):**
- `tools/progression.py`: a ninth column, "Or dust alone", filled from a recipe's `dust_only` and empty for a recipe with one price; the line over the tables says what the two columns are. The Progression Map page's data gains the same field (`alone`); the page itself is not changed or republished.
- `docs/recipes.md` written again by the tool.
- `tools/test_progression.py`, run by `tools/verify.sh` when the tool or its test changes.
- The known issue's line is deleted from `docs/known-issues.md`.

**Tests:** `tools/test_progression.py` (a recipe with components gives both prices and its row shows both; a plain recipe's cell is empty).

Seen to fail: three faults by hand, three caught: `dust_only` never read ("[90, 65, 20, 70] != None"), the second price read from `cost` ("Lists differ: [90, 65, 20, 70] != [64, 41, 20, 60]"), and the cell left out of the row (the row "not found").

**Known issues:** none.
