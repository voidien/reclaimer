## 2026-11-19: the GameTest memory known issue was already fixed
The `docs/known-issues.md` line "The GameTest suite's memory grows about 25 MB per test (each keeps its forced chunk). (Phases list, not rechecked)" was out of date, and it is deleted. Docs only.

- **What fixed it:** "GameTests let go of chunks between batches" (883995c03, 2026-11-01), followed by b2dbf6691 the same day. `mixin/GameTestBatchChunkMixin` releases every forced chunk as each batch starts (`GameTestRunner.runBatch`), so a test keeps its chunks only until its batch ends.
- **Batch size:** vanilla's `GameTestBatchFactory` splits a batch into parts of at most 50 tests, so the default batch lets go every 50 tests too.
- **What stays, on purpose:** within one batch the tests keep their chunks until it ends, because they run side by side. The `gametest` skill describes this.

Not seen in a client: docs only, nothing in the game changes.
