## Ships: bay-unloaded-hold, a Repair Bay with part of its frame not loaded keeps its hold and its let-go marks (2026-12-19, bay-unloaded-hold)

A fix of the known issues `bay-hold-unloaded-frame` and `bay-cc-unloaded-frame-lets-go` (crash plan PR 7's and PR 10's reviews): a formed bay whose frame ran into a chunk not loaded stayed formed, but its tick ended the hold for any status but formed, so its vessel drifted free (`LetGo(LOST)`), and a vessel a computer's `stop()` had let go lost its let-go mark and was held again once the chunk loaded.

- `RepairBayBlockEntity.serverTick`: while `UNLOADED` and still formed, the bay keeps the vessel it holds (held still each physics step by `BayHolds`) and the ones it let go, and does no work until it sees its whole frame again. A frame that really opens ends the hold as before.
- `LetGo.Reason.LOST`'s javadoc, CC `getStatus`'s `unloaded` (docs and ROM help) and the design doc's bay-hold item say so. No saved data, packet, event or config change.

Tests: GameTest `BayHoldGameTests.aBayWithPartOfItsFrameUnloadedKeepsItsHoldAndItsLetGo` (a box running five chunks east, its far chunk loaded by a forced ticket while the deck is taken, then let unload: the bay reads `unloaded`, stays formed and holds its deck through its looks; after `stop()` and another such spell the deck stays let go once the chunk is back). The test calls the look by hand, as a block placed near the bay would.
Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/bay-unloaded-hold/faults.txt` (the hold ended while unloaded, as before).
Not seen in a client: no text or picture changes a player reads but the CC docs.

## Decisions pending (for the owner)

- None.
