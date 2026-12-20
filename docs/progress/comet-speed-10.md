## Discovery: comet-speed-10, the comet goes 10 blocks a second (2026-12-20, comet-speed-10)

- The owner's answer on the Running page row `n1219d-q-comet-speed` (2026-12-20): "Faster (10 b/s): a chase for a Ship". The built-in comet's `speed` goes from 6.0 to 10.0 blocks a second, in `discovery/comet.json`, `CometDiscovery.DEFAULTS` and the GameTest pack's copy (its fingerprint in `GameTestPackShadowsTest` updated: it still differs from the built-in one only by `every_seconds` 0). Its pass is 600 s long, so its path is now 6,000 blocks; the nearest point (200 to 600 blocks off) and the tail are unchanged. `docs/design/world-and-dust.md` and `docs/design/extension-points.md` say the new speed and whose answer it was; the speed left the list of defaults taken alone.
- Tests: `CometHeadTest` (an empty file gives the defaults; the built-in file and the code's defaults agree; the pack's comet is the built-in one bar the clock). `tools/fault.py`: 2 of 2 caught (the file back at 6.0; the code's defaults back at 6.0).
- Not seen in a client: a comet at 10 b/s, and whether a Ship catches it comfortably (no comet has been seen in a client yet).
- Known issues: none.
