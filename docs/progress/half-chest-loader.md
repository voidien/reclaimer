## 2026-12-23: the half chest's test takes its look once the chunk beyond is away (`half-chest-loader`)
- The full run on `main` of e12819c9a (51333623870, seed 3777501641) failed `aContainerThatReachesIntoAnUnloadedChunkIsLeftOut` once more: "half a double chest: 1 containers, its other half's chunk loaded true", with the test alone at its new spot. So the Crew Pack's test beside it (`half-chest-own-spot`) was not the whole cause.
- The test looked at the chunk, set the chest down, filled it and looked for containers in one go, and blamed the look for a chunk that was already there. Now it sets the chest and the vault down first, waits until the chunk beyond is neither loaded nor on its way, and then takes each look alone. The mod's guard (`StoredContainer.loaded`) loads nothing and is unchanged.
- What loaded the chunk on GitHub is not known: the same order run here passed. If it comes back, the failure says whether the chunk was there before the look, names the call that loaded it, and names the tickets on it when it never goes away.
- Tests only; no player sees a change.
- Tests: `aContainerThatReachesIntoAnUnloadedChunkIsLeftOut`.
- Seen to fail: 2 of 2 faults (the guard says yes for a half chest; it no longer asks for a vault's controller), and the first failure named the read that loaded the chunk.
- Not seen in a client: tests only.
- Known issues: none.
