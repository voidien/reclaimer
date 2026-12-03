## Docs: three stale lines after today's landings (2026-12-03, stale-lines-1203)
- `Links.onDeath`'s javadoc no longer says the death is cancelled "before anything else hears of it": since escape-veto-high (ff533c758) it is cancelled at HIGH, and an addon at HIGHEST hears it first and may stop it. This was the one stale line that PR left for after the wake fix, which edited Links.java at the same time.
- `control/CLAUDE.md`: the chunk gate takes the chunk with `getChunkNow` and reads the block from that chunk, since control-reach-review-fixes (612cdd3e7), not `isLoaded`.
- `HANDOFF.md`: the "While the T14 is down" bullet is gone (the T14 came back on 2026-12-03 and saw `share` and `stock` in a client); in its place is the owner's word of 2026-12-03 that the T14 runs only the full CI for now.
- Tests: none; comments and docs only.
