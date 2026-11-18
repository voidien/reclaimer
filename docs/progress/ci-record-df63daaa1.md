## 2026-11-18: the full CI on `df63daaa1` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen on `df63daaa1`, wear-swarm, due at 10 of 10 code merges and run after one more so it took block wear PR 5 whole. **Green in 1298 s**, its 49 restart tests in two lanes in 865 s.
- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set to 0 (wear-ghosts, which carries this record, then counts and owes a run of its own: it adds saved data and a restart test).
Not seen in a client: docs only.
