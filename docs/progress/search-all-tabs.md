## The Replicator's search says where else it found something: "1 more in Parts", and a click goes there (2026-11-23, search-all-tabs)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123n-search-all-tabs`: "Build it: under the list, "1 more in Parts" for each other tab with a match; a click opens that tab" (as recommended).

**Why:** the search box looks through the open category only. After First Green, "bio" typed on the Tools tab showed no row with the Bio Engine one tab away.

**What was already there, which the row did not say:** since `replicator-search` (this morning) an empty result read "No known design here matches." and, under it, "Found under: Parts". It named the categories with no count, could not be clicked, and showed only when the open list was empty.

**Built:** `client/screen/SearchElsewhere` and the Replicator's screen. With something typed, each other category that holds a match has a line under the list's rows, in the AI's cyan: "1 more in Parts". The line under the pointer is underlined, and a click opens that category with the search still typed, so it opens on what was found. The lines stand under the rows the search shows here too, not only under an empty list, in the room those rows leave in the list's box. "Found under" is gone.

**Defaults taken alone (on the Running page, `n1123o-search-lines`):**
- A list that fills its five rows shows no line: there is no room in the box, and the list has matches of its own. With four rows shown there is room for one line.
- The lines are for the mouse. The keyboard reaches the same categories by the chips, which are in the Tab order.
- What each category holds is counted once for a typed text, not every frame.

**Tests:** `SearchElsewhereTest` (a line for each other category with a match and none for the open one; where they start under rows and under an empty list; a line with no room is left out; how far a click reaches).

Client look: (2026-11-23, world `vrtest`, First Green granted, 1280 x 720) "bio" on Tools: "No known design here matches." and under it a cyan "1 more in Parts"; under the pointer the line is underlined, and a click opened Parts with the Bio Engine as its one row, "bio" still typed. "tank" on Parts: "1 more in Blocks". "dust" on Parts: three Dust Compressor rows, then "1 more in Modules" and "1 more in Blocks" under them, inside the box. `quick.sh gui` does not list the lines among the screen's click regions.

Seen to fail: four faults, four caught (the open category given a line; a line allowed past the box's bottom; a click reaching right of a line's words; the lines under an empty list starting at the top). A first version also put the click into the hover lookup (`itemAt`), where it did not compile; taken out before the first build.

**Known issues:** none.

- Closes: n1123n-search-all-tabs
