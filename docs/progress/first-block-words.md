## A block used at nothing says why (2026-11-24, first-block-words)
**Asked by:** the owner, Running page row `n1124c-first-block-wall` (answered 2026-11-24: a block used at nothing says "Nothing to set it against: the Nanite Swarm builds in open space").

**Why:** in the replay of 2026-11-24 the objective read "First Structure, 0 / 10 blocks placed", the hand held Scaffold, and a use at open space did nothing, with no word. First Structure came 24 minutes after the core was in hand.

**Changed:**
- New `nanite/OpenSpaceHint`: on the use the game sends when a click with an item met no block (`PlayerInteractEvent.RightClickItem`, server side), a block item in deep space puts the grey line on the action bar. Lang `message.void_reclaimer.nanite.open_space`. Any block item, by its type, not a list; not on Earth, where there is ground.
- `docs/design/replicator-and-tools.md` says it; the known-issues line "A block cannot be placed in open space ... the Scaffold's text does not say so" is deleted (the rule stays, and is now said).

**Tests:** `NaniteGameTests.aBlockUsedAtNothingNamesTheSwarm` (Scaffold in deep space gets the line, a stick does not, Scaffold in the overworld does not). The event's wiring is seen in the client look.

**Fault checks:** 1 of 1 caught. What the tests said with the faults in: ablockusedatnothingnamestheswarm failed at -11705503, -60, -10474983! a stick used at nothing was spoken for 

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** none new.

- Closes: n1124c-first-block-wall
