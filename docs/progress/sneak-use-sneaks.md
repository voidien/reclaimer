## sneak-use-sneaks: a flying body's Shift-click sets a Create funnel in its putting-in mode, as a sneaking player's does (2026-11-27)

Replay finding 80 (`vrfirst6`, a chest and funnel at the belt-fed graphite line's end): the funnel Shift-clicked onto the chest's face stood in its taking-out mode, so the chest could catch nothing. Create sets a funnel to put items in only when its player sneaks, and a flying body never has the sneak flag (Shift is thrust down). A walking player who Shift-clicks a funnel onto a chest gets the putting-in mode; a flying body had no way to get it without a Wrench.

- `FlightSneakUse`: when a use is a flying body's sneaking use that sets a block (`setsABlock`), the item's own use now runs there with the sneak set for that call alone (the item's first say, then its use; a creative player's stack kept whole), on both sides, as the empty-hand half already did for a block's use. The clicked block's own use is skipped as before. The flag is cleared again before the handler returns, so it cannot stick on the server.
- So every item that asks whether its player sneaks now gets "yes" from a flying body holding thrust down, as from a walking player holding Shift: a funnel puts in; a Create cogwheel or shaft is set against the face clicked and Create's own placement helper (which extends a line of cogs or shafts) is skipped.
- Test: `HandFeedingGameTests.aFlyingBodyHoldingThrustDownSetsAFunnelThatPutsIn`: two funnels clicked on a chest's west face with thrust down held: one is set, facing west, `extracting=false`, one is left, and the sneak flag is not left set.
- `docs/design/ui.md`: the Shift clause says so.

Client look: in a copy of `vrfirst6` with real keys (the copy deleted after): on main the Shift-clicked funnel at 1729 -279 -3746 read `extracting=true`; on this branch, mined and Shift-clicked again on the same face, `extracting=false`, facing west.

Faults caught: 2 of 2 (the sneaking use switched off: "a funnel set on a chest's west face: ... extracting=true"; the flag not cleared: "the sneak flag stayed set on the player after the click").

Not tested: a creative player's stack kept whole.

## Decisions pending (for the owner)

- **`n1127b-sneak-reaches-the-item`:** a flying body's Shift now counts as the sneak for the item in hand, not only for skipping the clicked block's use. Default taken: built, since without it a funnel cannot be set to fill a chest in flight. Options: keep; or keep and also say in the Codex that Shift sets a funnel to fill; or take it back and teach the Wrench instead.

Known issues: none.
