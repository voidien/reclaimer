## Tests: `HeldDecks.column`, a ship of one column lined up with the world's cells (2026-12-12, heldecks-column)
- The owner's Build it on `n1212c-idea-heldecks-column`: a relief or collision test against a hull bent `HeldDecks.build` into a column through its extra-blocks callback. `HeldDecks.column(level, pos, height)` builds, in one call, a ship of `height` iron blocks standing up from `pos`, not turned, so its cells line up with the world's; its deck top is the column's top face, and it clears round it as `build` does. A height under 1 is refused.
- `BoxedReliefGameTests.aPocketWhoseWayOutIsAHullIsNotWhereReliefPutsABody` builds its three-block hull with it.
- Tests: `BoxedReliefGameTests.aHeldDecksColumnFillsItsCellsAndNoMore` (the column fills its three cells, not the fourth or the one beside, and the deck's top is its top face); the relief test above runs through it too.
- Seen to fail: the column one block short (`tools/ship.sh --faults`), caught by `aHeldDecksColumnFillsItsCellsAndNoMore`. The relief test alone did not catch it: a two-block hull still closes the Mech's way out of the pocket.
- Not seen in a client: test code.
- Ref: `heldecks-column`.
- Closes: n1212c-idea-heldecks-column

## Decisions pending
- `n1212c-da-heldecks-column` (decided alone, yours to undo: a test helper) `HeldDecks.column(level, pos, height)`: a column ship of iron blocks, not turned, its top face the deck top; one existing test moved onto it, the rest left as written. Keep / Undo it.
