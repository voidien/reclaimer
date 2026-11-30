## Debug tools: `debug orbit` names the real black hole's region, its key (2026-11-30)
- **What changed:** the line `debug orbit` gives for the real black hole nearest reads "Black hole void_reclaimer:medium at X Y Z (region 3 -2), ..." as `debug blackhole` already does: the region is the hole's key, the one the Matter Extractor's share is counted by, so two extractors on one black hole show it in game without a script. Built from this stretch's idea n1130a-debug-hole-key (from the Phase 6 reviewer; `debug blackhole` already said the region, so only `debug orbit` changed) under the briefing's third item, the debug tools we would actually use. `docs/debug-commands.md` says it.
- **Tests:** GameTest `BlackHoleGameTests.debugOrbitReadsTheRealBlackHoleNearest` now asks for the region on the black hole's line.
- **Fault checks (`tools/fault.py`, main suite):** baseline green; 1 of 1 caught: the line says `(in X Z)` for `(region X Z)` ("no black hole line naming its region, the hole's key").
- Not seen in a client: a debug command's chat line, read by the test.
- Decided alone (debug aid): page row `n1130a-da-debug-hole-key`.
- Closes: n1130a-debug-hole-key

## Decisions pending (for the owner)
- None.
