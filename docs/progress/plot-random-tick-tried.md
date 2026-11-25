## Whether a vessel's blocks random tick: tried, not settled (2026-11-24, `plot-random-tick-tried`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues"). A known-issues line says nothing checks that a Sable plot random-ticks, which block wear's weather on Ruined Earth relies on (`BlockWeather.randomTick` is a wearing block's random tick). Tried with a throwaway Aeronautics GameTest (not kept): farmland at moisture 0 (it turns to dirt on its first random tick) on an assembled vessel, in eight places in the Earth world and in the test overworld, `randomTickSpeed` 3000 for 150 ticks. None changed, the world's blocks included: the rule read 3000 and the chunks were ticking blocks (`shouldTickBlocksAt`), yet the control did not age, so the GameTest server did not random tick the chunks it forced (why was not looked into: forced chunks may not pass `ServerChunkCache.tickChunks`' test with no player near). So the test cannot tell a vessel's plot from the world.
- `docs/known-issues.md`: the line says so. The question stays open; a test of it needs a player standing near (a test player does not load chunks) or a call of the block's `randomTick` through the chunk's own path.
- No code change.

Seen to fail: not a test.

Not seen in a client: a GameTest server; nothing a player sees.
