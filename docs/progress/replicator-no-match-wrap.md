## The Replicator's "No known design here matches." stays in its list (2026-12-25)
- The sentence was drawn as one line and ran out of a narrow list into the panel beside it. It wraps to the list's width now, and the lines under it ("1 more in Parts") start below however many lines it takes (`SearchElsewhere.NO_MATCH_TOP`, `ReplicatorScreen.emptyText`).
- Found in a client look at the new deco blocks (`deco-stack`).
- Tests: `SearchElsewhereTest.underASentenceOfTwoLinesTheyStartLower`. Seen to fail: `faults-no-match.txt`, 1 fault.
Client look: 2026-12-25, at a UI scale of 2: the sentence takes two lines inside its list, for a search that matches nothing. Not seen in a client: the "more in" lines under the two-line sentence (the word searched for had no match in any category); the unit test covers where they start.
