## Tests: the sync-count test clears players earlier tests left behind (2026-12-05, sync-count-leftover-players)
- Fixes the red full CI of 2026-12-05 on 5c92250e5 (seed 182000362, main suite lane 1 of 2): `SyncCountGameTests.aWindowCountsEachSyncWithItsBytesAndNothingAfter` saw 8 energy syncs in its window for the 7 it sent. Its batch is its own, but 7 players were on the server (the window's weather row: 7 sends from 1 sync): earlier tests had left their players behind, and one of them was sent an energy sync inside the window.
- **What changed:** the test now removes every player on the server before it joins its own, and logs `SyncCountGameTests: a test player was left behind by <test> (<name>); removed` for each, so the leaking tests can be found and fixed. A known issue, `docs/known-issues/test-players-left-behind.md`, keeps the hunt open.
- **Tests:** the failing order run again with the fix passed, all 1,125 required tests (`tools/gametest.sh --chunk-saves --lane 1/2 --shuffle 182000362 main`); its log named the seven tests that leaked a player (listed in the known issue).
- Left: the tests that leave a player behind are not found or fixed here; the next run's log names them.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205c-da-sync-count-leftover-players-1: the sync-count test removes leftover players rather than failing on them. Why: any of 1,800 tests leaking a player would turn main red through a test about counting syncs; the leak is logged by name and kept as a known issue instead.
