## A filter slot that took the click says so (2026-11-23, filter-slot-hint)

The owner's answer on the Running page (row `n1123c-filter-slot-hint`: "An action bar line when a filter is set: \"Filter set: click it with an empty hand to clear\""). In the playtest a click with an item on the middle of a Basin's side set Create's filter and left the item in the hand, with nothing to say why.

**Built:** `machine/FilterHint`. A right-click with an item on a block that has Create's filter is noted before Create sees it (the filter as it stood); the player's next ticks, 20 at most, read the filter again, and when it has changed to something the action bar reads "Filter set: click it with an empty hand to clear". Create is not changed. A filter that was cleared, or a click that left it as it was, says nothing. The noted clicks are a `PlayerCache`, forgotten at logout and at the server's stop. `docs/design/machines-and-materials.md` says so beside hand feeding.

**Tests:** the GameTest `HandFeedingGameTests.aClickThatSetsAFilterIsTold`: a real click with nuggets on a Basin's filter slot sets the filter, keeps the nuggets and tells once; the same click again tells nothing; a filter cleared tells nothing; empty space is not watched.

Faults caught, two of two after a green baseline: the listener moved to the lowest priority, after Create has taken the click ("the click that set the filter told nothing"), and the "changed to something" rule without its "something" ("a filter that was cleared told of a filter set").

Client look: in the playtest world a right-click with three sticks on the Basin's filter slot (three quarters up its south side) set the filter to the sticks, left all three in the hand and showed "Filter set: click it with an empty hand to clear" on the action bar; a click with an empty hand cleared it and said nothing. A click on the middle of the side (half way up) is not the slot: there the sticks went into the Basin, as hand feeding does.

**Defaults taken alone:** the line does not name the item; the wait is 20 ticks; any block with Create's filter counts, not only the Basin and the Deployer.

The known-issues line "A click on the middle of a Basin's side, or on a Deployer's filter slot, sets Create's filter ..." (playtest-dyson-tier1) is deleted.

- Closes: n1123c-filter-slot-hint
