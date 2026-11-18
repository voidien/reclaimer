## 2026-11-18: the full CI on `b4c0891cc` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen on `b4c0891cc`, wear-drone-link (block wear PR 7a). It was owed straight after that merge, because a helper drone's saved links gained the repair pad. **Green in 1287 s**, its 50 restart tests in two lanes in 857 s.
- It also took block wear PR 6b to 6d (wear-ghosts-look, wear-ghosts-swarm, wear-ghosts-reach). `ship.sh` flagged each of those as touching saved data, because `Ghosts.java` mentions `CompoundTag`, though none changed how ghosts are saved. The owner said to skip those runs.
- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set to 0.

Not seen in a client: docs only.
