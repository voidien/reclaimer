## Fabricator answers: the DustSource extension point

The first half of "dust stored in a block, as a tank the Fabricator draws from" (the Fabricator Step 3 page, row `f1113-auto-dust`, the owner's answer of 2026-11-14). `api.dust.DustSource` is what a dust-holding block offers (`held()`, `take(amounts, simulate)`, `give(amounts, simulate)`, each all or nothing) and `api.dust.DustSources.BLOCK` the block capability it is offered through, so the Dust Tank (the Omen's block, next) and an addon's block are found the same way. Nothing uses it yet: the next PR has the Fabricator pay a computer's or a standing order's dust job from the sources touching it or aboard its ship. Adding to the api leaves `API_VERSION` alone.

Tests: `DustSourceGameTests.anAddonsBlockOffersDustThroughTheCapability`, with a stand-in addon's source on an enchanting table registered by `GameTestPack` on the GameTest server only. The capability is in `docs/design/extension-points.md`.

## Decisions pending (for the owner)
- **The interface carries `give` as well as `take`.** A cancelled job's dust has to go back somewhere, and a computer has no body to give it to. The other way: a job paid from a tank cannot be cancelled by a computer, as today's rule for dust jobs.
