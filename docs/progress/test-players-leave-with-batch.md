## Tests: the test players a batch leaves online are taken off after it (2026-11-30)
- **What changed:** the fix of known issue `test-players-left-online`, found by the check after each batch (`test-player-left-check`): 50 GameTests leave their test player online, and they piled up through a run. After each batch's `VR_LEFT_PLAYERS` line, `gametest/LeftPlayers.afterBatch` now takes every test player still online off the server (`TestPlayers.remove`), so a later batch no longer runs beside them and a line names only the tests of its own batch that leave one. Not a player no test of ours joined, and not one a restart test's first half joined (`...BeforeRestart`): that half ends with the server's stop, with its player online, and the second half reads what that stop saved (`LeftPlayers.removes`). A removal that throws is logged and the rest go on.
- **Tests:** `LeftPlayersTest.onlyOurTestPlayersAreTakenOffAndNotARestartTestsFirstHalfs`; the main suite run on the fixed order with it (2026-11-30): all 2021 required tests passed; 27 batches logged a `VR_LEFT_PLAYERS` line, naming the same 50 players as before (48 in deep space, 2 in the Overworld), each once and in its own batch only, where before they were named again by every batch after. The Aeronautics suite after it: all 231 required tests passed, and no batch logged a `VR_LEFT_PLAYERS` line.
- **Known issue fixed:** `test-players-left-online` (file deleted).

Not seen in a client: a test aid only.

## Decisions pending (for the owner)
- None.
