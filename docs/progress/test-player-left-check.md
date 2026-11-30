## Tests: a GameTest log names every player a batch leaves online (2026-11-30)
- **What changed:** the owner's "Build it" on row `n1130x-test-player-outlives-batch` (the briefing of 2026-11-30). After every GameTest batch, a `VR_LEFT_PLAYERS` line names each player still online, its dimension and place, and the test that joined it: `gametest/LeftPlayers`, run after each batch's own after-batch step by a new mixin, `GameTestBatchCheckMixin`, which wraps every batch vanilla makes (the order is still `GameTestShuffleMixin`'s); `TestPlayers` keeps which test joined each test player. `tools/gametest.sh` counts the lines and prints the first three at the end of a run. Nothing removes a test player between batches, and one left in deep space despawns a later test's monster that is not persistent: the full CI of a36bc86cf went red so (`held-climb-spider-kept`).
- **It only logs**, never fails a batch: the first run with it (the main suite in the fixed order, 2026-11-30, all 2021 tests passed) found 50 tests that leave their player online, and nothing removes one later: from the batch `farOwnerCollector:0` on, 362 batches ran beside them, 50 online at the end, 48 in deep space and 2 in the Overworld (known issue `test-players-left-online`), and a failing check would turn the suite red at once. Decided alone (a test aid): row `n1130y-da-left-players-logs`.
- **Tests:** `LeftPlayersTest` (no line when no one is left; the line's words, places and joining test).
- **Debug list:** the line has a row in `docs/debug-commands.md`, beside `tools/gametest.sh --shuffle`.

Not seen in a client: a test aid only.

- Closes: n1130x-test-player-outlives-batch

## Decisions pending (for the owner)
- **The check after each batch logs and does not fail:** row `n1130y-da-left-players-logs` on the Running Decisions page (decided alone, yours to undo).
