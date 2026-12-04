## Tests, the chunk-area helpers move from NaniteGameTests to a root TestAreas class (2026-12-04, gametest-test-areas)
- Idea 3, step 3 of the GameTest split (lane C, stack 1). `inLoadedArea`, both `inEntityTickingArea`s, `whenEntitiesTick` and `waitTicking` move word for word into a new public root class, `gametest/TestAreas`, so a class moved into an area folder imports a root harness class instead of the replicator's tests (`inEntityTickingArea` and `inLoadedArea` have about 680 and 590 calls from other classes).
- `NaniteGameTests` keeps all five as one-line delegates, so no caller changes here. Each later move script rewrites `NaniteGameTests.inEntityTickingArea(` and `NaniteGameTests.inLoadedArea(` to `TestAreas.` in the files it moves; the replicator batch moves last and removes the delegates once a grep shows no callers.
- The gametest skill names `TestAreas.inLoadedArea` (three places), so new tests call it there.
- `GameTestSpotsTest`'s CALL pattern matches the method name only, so a call through `TestAreas` is read like the old one; no rule in `GameTestStaticsTest` names `NaniteGameTests`.
- Tests: a new `GameTestSpotsTest` case, the same fixture called through `TestAreas` gives the same scan as through `NaniteGameTests`. compileJava, compileTestJava and fastTest green; the suites run unchanged at stack 1's top.
- Seen to fail (tools/fault.py through tools/light.sh): the CALL pattern narrowed to calls not made through `TestAreas`; the new case failed (the scans differed). The GameTest-side fault (TestAreas skipping the chunk ticket) runs in the CC pilot check of gametest-move-cc.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204r-da-gametest-test-areas-1: delegates now, call sites rewritten only in files a move already touches, so the 290 files that call the helpers are not churned twice.
- Decided alone, yours to undo: n1204r-da-gametest-test-areas-2: the replicator batch moves last and removes the delegates.
- Decided alone, yours to undo: n1204r-da-gametest-test-areas-3: `whenEntitiesTick` and `waitTicking` move with the two area helpers (both call them, and two other classes call them directly), with delegates of their own.
