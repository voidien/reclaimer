## A flying body's Shift-click sets a block against a belt (2026-11-26, `sneak-set-against-belt`)
Row n1126d-sneak-place-on-belt ("A block could not be sneak-set against a belt, flying or not"), whose cause was not known. Found in the stretch's spare time and fixed alone, as a fault in what the owner already answered (n1124f-fabricator-sneak-place: a block in hand with thrust down held is set against the block clicked). The row stays on the page for the owner to keep or undo.

- The cause: `machine/HandFeeding` takes a plain click on a block of `#void_reclaimer:fed_by_click` (Create's belt and Basin) and lets a sneaking click through by the vanilla sneak flag (`isSecondaryUseActive`). A flying body never has that flag: Shift is the down thruster and the client clears it. So the click laid the whole stack on the belt and ended there, before `FlightSneakUse` had a say.
- The fix: `FlightSneakUse.setsABlock(player, stack)` (a block in hand and the thrust-down key held; the rule `FlightSneakUse` already used, now public) is asked by `HandFeeding` beside the sneak flag. An item that is no block is laid on the belt as before, thrust down held or not.
- With the thrusters off the sneak-set worked all along: in the check a rock went onto the belt's underside, because the Mech had sunk and the aim with it. The replay's "still set nothing" was a lost aim, not a second fault.
- `HandFeedingGameTests.aFlyingBodyHoldingThrustDownSetsABlockAgainstABelt`; `docs/design/machines-and-materials.md` says the rule; the line in `docs/known-issues.md` is deleted.
- Seen to fail (`tools/fault.py`, 2 of 2 caught): `HandFeeding` without the new question ("stone set false, 0 left in the hand"); `setsABlock` true for any item ("the belt carries [] (want 5 iron_nugget and no stone)").
- Client look, real keys, in a copy of the replay's save (deleted after): before the fix, flying, Shift held 0.3 s and a right-click on the belt's side with rock x43 in hand laid all 43 on the belt. After it the same keys set one rock beside the belt (1705 -269 -3752) and the belt carried nothing; a plain click then laid the other 40 on it. Clip: `sneak-set-against-belt.mp4` in the replay's clips folder.
- Known and unchanged: Shift still thrusts down while it is held (0.7 blocks in 0.6 s for the Mech), so the click has to come soon after the key.

## Decisions pending (for the owner)
- (n1126d-sneak-place-on-belt) The cause was found and fixed without your answer (the row's default was "find the cause next stretch"). Keep the fix, or undo it?
