## Black holes Phase 5: the jump's pieces the orbit catch-up shares (2026-11-29)
- **What changed:** a refactor of `ship/jump`, with no change to jumps. The catch-up's wake will reuse three of the jump's pieces:
  - `Jumps.joined(level, ship)` (it was the private `holding`): whether a joint a move would stretch holds the vessel, or the vessel holds something. A jump refuses such a vessel, and the catch-up leaves one where it woke.
  - `Jumps.carryLoose(level, ship, box, by, move)` runs the vessel's own move and carries every loose thing in its hull's box by the same. `Jumps.jump` now calls it, around its gravity meter's word and its teleport.
  - `JumpClear.clear(level, self, box)` is public.
- **New:** `JumpClear.ticking(level, box)` says whether every chunk under a box ticks its blocks (`shouldTickBlocksAt`), not only whether it is loaded. A ticket's border chunk (a jump's far end, a player's view) is loaded and does not tick; inside the border, a jump's far end ticks even far from any player (measured by the test: its first version expected otherwise). The catch-up will wait for its landing to tick.
- **Tests:** `JumpCheckGameTests.aChunkAJumpTicketHoldsIsLoadedButDoesNotTick` (a forced chunk ticks; the far end's middle ticks, its border chunk is loaded and does not, and a box reaching the border does not). Every other jump GameTest stays green (the `Jump` filter, all but the new test on its first version; the new test alone after the fix).
- **Fault checks (`tools/fault.py`):** 2 of 2 caught, each by a readable failure:
  - `carryLoose` moving nothing: "the loose item did not come along" (`aChargedDeckJumpsToAMarkWithWhatFloatsInsideItAndPaysForIt`);
  - `ticking` reading as loaded: "the far end's border chunk, loaded only, reads as ticking".

## Decisions pending (for the owner)
- None: a refactor and one read-only check.
