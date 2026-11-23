## A search box in the Replicator (2026-11-23, replicator-search)

**Asked by:** the owner's Build it on the Running page, 2026-11-22, idea `n1121b-replicator-search` (its line leaves `docs/approved-ideas.md` here).

**Built:** the Replicator's recipe tabs have a search box in the bottom row, between Replicate and Collect output. Typing filters the open category's list to the unlocked designs whose name has every typed word (`client/screen/DesignSearch`, pure); an empty result reads "No known design here matches." and, under it, "Found under: Tools, Blocks" names the other categories that hold a match. While the box has the focus, R and E type letters and do not close the screen or open the Inventory. Client only: nothing is sent or saved. `docs/design/ui.md` has the rules.

**Defaults taken alone (on the Running page, `n1123b-replicator-search-choices`):**
- The box filters the open category only, as the idea's words say ("over the Replicator's list"); it does not gather matches from every category.
- A search never shows a locked design: its row reads "???" and a match would give its name away.
- The box sits in the bottom row's gap, the only free place on the panel; the category chips fill the top row.
- The typed text stays while you click through the category chips, and is forgotten when the screen closes.
- Every typed word must be in the name, in any order ("core backup" finds the Backup Core); the Fabricator's box still wants the words as typed.

**Tests:** `DesignSearchTest` (nothing typed shows all, locked ones too; any case; every word in any order; a search never shows a locked design).

**Client look:** 2026-11-23, the test client on this branch, world `vrtest` with Expansion granted. The box sits between Replicate and Collect output with no overlap (`quick.sh gui`). Typing "re sh" in it left the screen open (R and E typed letters); on Tools the list showed Remote Shell: Drone and Remote Shell: Mech; on Parts it read "No known design here matches." with "Found under: Tools" beneath; the text stayed across the category chips.

Seen to fail: two faults, two caught (a search that shows locked designs; the word check turned round).
