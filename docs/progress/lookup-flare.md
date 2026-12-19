## Tools: lookup-flare, the lookup's first logged miss gets its synonyms (2026-12-18, lookup-flare)

The owner's `n1207a-lookup-feedback` (Build it, 2026-12-07): the misses log first, then "add synonyms and index rows from its real misses". The log (`build/lookup-misses.txt`, `python3 tools/debug_lookup.py --misses`) holds two misses since it was built: `flare` (2026-12-08) and `waypoint` (2026-12-14).
- `tools/debug_lookup_words.txt`: `flare: weather storm sun` and `solar: weather sun`. "start a solar flare" now finds `weather start` first (before, its best rows were `perf_solar` and `quick.sh start`).
- `waypoint` needs nothing: `debug waypoints` was listed after the miss and is now the first row.
- `tools/test_debug_lookup.py`: the question "start a solar flare" wants `weather start`.
- Faults caught: 1 of 1 (the two synonym lines taken out: the new question fails, `perf_solar` first).
- Not seen in a client: tool only.
- Old wording: none.
- Left: feedback and reranking wait for more misses, as the idea says (two in ten days).

## Decisions pending (for the owner)
- (n1218h-da-lookup-flare) The lookup's miss `flare` maps to weather (`flare: weather storm sun`, `solar: weather sun`), the solar flare being a space weather; the miss `waypoint` got no line, since its row came after the miss. Tools, decided alone.
