## Tests: the HUD Link stopped-draw test lets its player go (2026-12-16, hudlink-left-player)
- `CCHudLinkGameTests.aDrawFromBeforeAStopLeavesNoPanelAndAPlayersMarkTakesAProgramsName` left its test player online and its computer standing, so the after-batch line named it (`VR_LEFT_PLAYERS`, seen in the ci-wait-helper builder's cold run). It now clears its area and takes its player off before its asserts, as the file's other tests do.
- Checked: `tools/gametest.sh main cchudlinkgametests` passed 8 of 8 with no `VR_LEFT_PLAYERS` line. No fault run: a left player is a log line, not a failing test.
- Not seen in a client: a test change.

## Decisions pending (for the owner)
- None.
