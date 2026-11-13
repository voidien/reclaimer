# replicator-job-id: a per-job id on the Replicator's jobs (i186) — WORK IN PROGRESS, not compiled or tested yet

**State (2026-11-13 ~08:30):** code written, nothing compiled. Left to do, in order:
1. Compile (`tools/heavy.sh ./gradlew compileJava`); fix errors (check `Replicator.java` still needs its `List` import after `makes()` went).
2. Check the queue's limit (`ReplicatorData.queueFull`) allows the GameTest's 5 jobs (queue 4 to 7 in `aCancelOrMoveNamesItsOwnJobWhereverTheQueueMovedIt`).
3. Unit tests in `ReplicatorLogicTest`: `freshId` (skips NO_ID and taken ids, wraps), `named` (by id anywhere; by place and recipe only for an id-less job; an id-less click never names a job with an id), and queue() giving distinct ids.
4. Codec checks in `ReplicatorGameTests.aGoneModsItemsWaitInTheReplicator`: a job's id survives save and load; a job saved with no "id" reads as NO_ID.
5. Run `tools/gametest.sh main ReplicatorGameTests` and the unit tests; fault checks (ids ignored in `named`; the move's shift dropped; `withId` not called in queue).
6. Docs: `docs/design/replicator-and-tools.md` ("Reorder"): the same-recipe limit is gone; the 300 ms gap stays, because a double-click's second click after the sync lands on the job that moved up under the "x" and names it rightly. Strike i186 in `docs/approved-ideas.md`.
7. Saved data and a payload change: full CI due after it; consider the T14 as reviewer.

**What it does:** `ReplicatorJob` gains `int id` (saved as "id", default `NO_ID` = 0; sent to the client). `ReplicatorLogic.queue` names each new job `freshId(jobs, idFrom)`; the game passes `player.getRandom().nextInt()`, so a stale click about a finished job can't name a new one. `ReplicatorActionPayload` carries the job's id; `Replicator.cancel/move(player, index, recipe, id)` act on the job with that id wherever it is (`ReplicatorLogic.named`), a move shifting its target by as far as the job moved. A job with no id (saved before) is named by its place and recipe as before. The screen sends the job (`dragJob`, `movedJob`, `jobAt`).

## Decisions pending (for the owner)
- **The 300 ms pause after a cancel stays** (i186 said "no pause"): a double-click whose second click comes after the sync lands on the next job under the "x", which has its own id, so only the pause stops it. Running page row to add: `n1113e-i186-pause-stays`.
- **Random ids, not a saved counter:** no new saved field; a collision is 1 in 4 billion and `freshId` skips ids in the queue anyway.
