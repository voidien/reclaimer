## 2026-11-18: the full CI on `f401429c0` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen on `f401429c0`, wear-ghosts, owed straight after it: it adds the ghosts' saved data and a restart test. **Green in 1315 s**, its 50 restart tests (one more, `aGhostOutlivesARestart`) in two lanes in 865 s.
- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set to 0. It read 12 after wear-ghosts: that PR carried the record of the run on `df63daaa1`, and `tools/ship.sh` counts a code PR from main's count plus one, over the PR's own 0. A run's record goes in a docs-only PR of its own.
Not seen in a client: docs only.
