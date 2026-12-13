## Ships: a held-off Docking Clamp says so (2026-12-13, clamp-hold-shown)
From the xhigh review of `clamp-hand-release-holds`: after a release by hand on a powered clamp, the goggles said "Empty: power it to dock the vessel at its face" on a clamp that was powered and took nothing, and `debug clamp` said only "empty (let its ship go)". A text that states a rule was wrong, so this is a fix.
- `station/DockingClampBlockEntity`: the goggles' state carries the hold (synced in the update tag as `held_off`, a client-only copy; the clamp's own save key is unchanged) and shows "Let go by hand: takes no vessel until its power goes off or its face is clear" in place of the empty line. `debug/ClampsReadout`: the row adds ", HELD OFF since a release by hand: ...".
- Tests: `ClampsReadoutTest.aClampHeldOffAfterAReleaseByHandSaysSo`; `StationGameTests.aPoweredClampLetGoByHandDoesNotTakeTheShipBack` now also checks the goggles line, a save and load of the block entity keeping the hold, the power going off ending it and the power back on taking the ship still at the face (the review found those ways out and the save key untested). Faults: run by `tools/ship.sh --faults` in the landing hold.
- Closes: n1213a-idea-debug-clamp-hold
- Not seen in a client: the base scene's release button will show it in the next look.
- Left from the review: a power-off shorter than one look (5 ticks) does not end the hold; the hold refuses any ship at the face, not only the one released; a pilot flying in by hand to a held clamp sees the approach as ready.

## Decisions pending (for the owner)
- (n1213a-da-clamp-hold-goggles-words) The goggles say "Let go by hand: takes no vessel until its power goes off or its face is clear" (gold, as the other refusals). Undo: other words.
