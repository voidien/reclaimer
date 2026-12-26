## 2026-12-25: a landing runs the slow unit tests before it queues (`slow-tests-first`)
The owner's "Build it" on `q-hrvh1` (agent board). A landing had waited its turn, then stopped on `EveryItemHasARecipeOrAReasonTest`, one of the unit tests `fastTest` leaves out.
- `./gradlew slowUnitTest` runs only the unit tests `fastTest` leaves out; the two share one list in `build.gradle`. `tools/light.sh` takes it as a light task.
- `tools/heavy.sh` runs it before `tools/ship.sh`, or a landing script that calls it, takes a ticket, when the branch changes `src/` or `build.gradle`. A failure queues nothing. `VR_SLOW_TESTS=skip` leaves it out.
- Limit: a landing script is read from the checkout it is started in, so it must be started in its branch's own worktree.
- It ran its 30 classes in 32 s beside two other jobs.
- Tests: `tools/test_heavy.sh` (seven checks), `tools/test_light.sh` (one). Seen to fail: with the reason of `data_core` taken out of the recipe test's list, `slowUnitTest` fails; with the refusal in `tools/heavy.sh` made to do nothing, "a failed one ships nothing" fails (the ship ran).
- Not seen in a client: a tool, nothing to see.
