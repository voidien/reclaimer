## 2026-11-17: the full CI on `9020874e0` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen on `9020874e0`, wear-breaker with the fold, at 11 of 10 code merges and after wear-blocks gave six more blocks the saved `wear` state. **Green in 1292 s**, its 49 restart tests in two lanes in 858 s.

- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set to 0.
- `HANDOFF.md`'s first "Where things stand" item now names build order step 7, block wear (PRs 1 to 3 built; next PR 4 `wear-look`), and says step 6 is done. `docs/design/plans.md`: the block wear plan's heading says PRs 1 to 3 are built, and the far screens plan is marked done in its heading and in build order step 6.
Not seen in a client: docs only, nothing in the game changes.
