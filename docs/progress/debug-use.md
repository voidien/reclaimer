## Debug: `debug use <pos> [sneak]` (i174, 2026-11-12)

- **What:** `/void_reclaimer debug use <pos>` uses a block as the player would with what its main hand holds, on the face nearest its eyes, and `sneak` after it holds Shift for that use alone. It answers with the block, the face and the result. In zero-G Shift thrusts, so a sneak-use could not be checked with real keys.
- **How:** `debug/DebugUse` (the server's `useItemOn`, no reach check, Shift put back after); a row in `docs/debug-commands.md`.
- **Test:** `DebugReadoutGameTests.debugUseClicksABlockSneakingOrNot` at (199_700, 80, 0): with cobblestone in hand a plain use throws a lever, a sneaking one leaves it and places the block against it.

## Known issues

- Only the server's half of a use runs, so a block that opens a screen on the client alone shows nothing. None of ours does today as far as I know; the row in the command list says so.
