## Debug: debug blackhole says whether a hole has a ring, and where its core is (2026-12-12, debug-blackhole-ring)
The look owed by `blackhole-ring` (the ring round a hole, `/vrphoto blackhole` at 4 edges) needs a ringed hole, and nothing said which holes have one: about half do (`blackHoles.ringShare` 0.5), so a look flew to holes at random. Built under the standing yes for read-only debug commands.

- `debug blackhole`, `list` and the other lines naming a hole now end with "ring of N pieces R blocks out, its core at X Y Z" or "no ring" (`BlackHoleDebug.ringLine`), read from the seed and config as the generator reads them (`BlackHoleRings.near`), not from the blocks: a ring is in the world only in chunks made since 2026-12-08.
- `BlackHoleRing.core(ring)` (new): the core's block, which `BlackHoleRing.cells` now places from too, so the line names the place the generator builds; the blocks a ring makes are the same.
- Docs: `docs/debug-commands.md` (the `debug blackhole` row).
- Tests: `BlackHoleRingLineTest` (new, unit: a ringed hole's line names its pieces, radius and the core `cells` builds; a hole with none says "no ring"); `BlackHoleRingTest` still passes (5). Faults (`tools/fault.py`, 2 of 2 caught): the core's height off by one in the line, "no ring" said as "ring".
- Not seen in a client: a command's text in chat.

Known issues: none.

## Decisions pending (for the owner)
- (n1212c-da-debug-blackhole-ring) `debug blackhole` names a hole's ring and its core's place from the seed and config, not the blocks, so it says "ring" for a hole whose chunks were made before rings came. Decided alone (a debug tool, the standing yes).
