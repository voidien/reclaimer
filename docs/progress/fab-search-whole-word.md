## fab-search-whole-word: the Fabricator's search puts a whole-word match first (2026-11-24)
- **What a player met (replay of `vrfirst6`, thirteenth sitting):** "press" typed in the Fabricator listed five wooden Pressure Plates and no Mechanical Press. The list sorts what the body can make first, the body could make the plates and not yet the press, and the list shows five rows; the press sat under them. "mechanical press" found it.
- **The change (`RecipeRows.searchRank`, used by `FabricatorScreen.sort`):** while a search is typed, a row whose name holds the typed text as a whole word (or is it) comes first, then what the body can make, then by name. With nothing typed the order is as before. Client only.
- **Test:** `RecipeRowsTest.aWholeWordMatchRanksFirst`.
- Design doc: `docs/design/replicator-and-tools.md`, the Fabricator's "Screen".
- Client look: on a copy of `vrfirst6`, "press" typed in the Fabricator lists Mechanical Press first (greyed, not yet makeable), then Oak Pressure Plate (makeable), then the other plates by name.

Seen to fail: with a whole-word match never found (`starts && ends && false`), `RecipeRowsTest.aWholeWordMatchRanksFirst` fails with "the press is not a whole-word match for press ==> expected: <0> but was: <1>".

## Decisions pending (for the owner)
- **(n1124f-fab-search-whole-word) A whole-word match leads the Fabricator's searched list, before "can make it" (default taken alone, 2026-11-24, built).** Before: what the body can make first, then by name. Keep, or go back.
