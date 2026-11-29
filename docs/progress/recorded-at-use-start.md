## recorded-at-use-start: a placing tells only its own blocks after a change left recorded earlier in the tick (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L205. A block change left in NeoForge's record of an item use's changes (`Level.capturedBlockSnapshots`) by code we do not call (another mod's block move outside a use) was dropped only at the tick's end (`ship/RecordedChanges`, `dock-recorded-changes`), so a placing later in the same tick, a Deployer's say, still told it as one of its own blocks, in a multi-block place event.

- **`RecordedChanges.beforeUse`**, called by the new `mixin/RecordedAtUseStartMixin` at the head of NeoForge's `CommonHooks.onPlaceItemIntoWorld` (where an item use turns the recording on): what the level holds while no use is recording is dropped there too. Inside another use (recording on) it stays, for that use, as before.
- `void_reclaimer.mixins.json`: the mixin.
- Known issues: L205 deleted.
- **Test.** `RecordedChangesGameTests.aPlacingTellsOnlyItsOwnBlockAfterAChangeLeftRecordedThatTick`: a change left recorded with no use under way, then a test player places stone in the same tick; the placing tells only the stone's block (`TestEventListeners.TELL_PLACED`, a new tag that records what a player's placings tell).

Faults caught: 1 of 1 (`tools/fault.py`): the mixin's call to `beforeUse` taken out, the placing told the stale block with its own ("the placing told [179545, 80, 0, 179540, 80, 0], not only its own block").

Not seen in a client: nothing a player sees changes; the place event is read by the GameTest.
