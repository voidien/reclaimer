## Fabricator answers: the DustSource extension point

The first half of "dust stored in a block, as a tank the Fabricator draws from" (the Fabricator Step 3 page, row `f1113-auto-dust`, the owner's answer of 2026-11-14). `api.dust.DustSource` is what a dust-holding block offers (`held()`, `take(amounts, simulate)`, `give(amounts, simulate)`, each all or nothing) and `api.dust.DustSources.BLOCK` the block capability it is offered through, so the Dust Tank (the Omen's block, next) and an addon's block are found the same way. Nothing uses it yet: the next PR has the Fabricator pay a computer's or a standing order's dust job from the sources touching it or aboard its ship. Adding to the api leaves `API_VERSION` alone.

Tests: `DustSourceGameTests.anAddonsBlockOffersDustThroughTheCapability`, with a stand-in addon's source on an enchanting table registered by `GameTestPack` on the GameTest server only. The capability is in `docs/design/extension-points.md`.

## Decisions pending (for the owner)
- **The interface carries `give` as well as `take`.** A cancelled job's dust has to go back somewhere, and a computer has no body to give it to. The other way: a job paid from a tank cannot be cancelled by a computer, as today's rule for dust jobs.

A reviewer read the first version (2026-11-14) and the interface's javadoc now says what an implementation must do: the logical server's thread only, mark its holder changed on a real take or give, never keep or change the caller's map, refuse a negative, NaN or infinite amount; a source is told apart by the position of its block (a provider may build a new object on each lookup); a null side means the whole store aboard a ship, so a provider that offers nothing for a null side is never found there; and a block with no block entity is found only while it touches the Fabricator, as the aboard search lists block entities. The test also asks a sided lookup.

## Ideas for the owner
- **`DustView.of(Map)` and a `room(kind)` default for the dust API** (a reviewer's, 2026-11-14): an addon that holds dust today writes all six `DustView` methods itself (one, `anyKindFull`, means nothing for a tank), and a helper drone or pipe that tops a tank up has to guess its free room with repeated simulated gives. Both are additions, so neither moves `API_VERSION`. Not built without a yes.
- **A debug command listing the dust sources a Fabricator can reach**, each with its position and the side it was found on, to see why a tank is not counted (`docs/debug-commands.md`). Not built without a yes.
