## 2026-12-23: a crash test hears its own checks (`crash-checks-heard`)
- **A check that failed just before a restart test's deliberate crash was never reported.** The game's test sequence notes a failed check and goes on to the next step; when that step ends the server, nothing says so, and the pair passed with a first half that had shown nothing. Found by two faults that were not caught.
- `RestartTests.crash()` now refuses once a check has failed, so the first half fails and names the check. It holds for all 81 tests that crash, without a change to them; the first half of each was run with it and crashed as meant.
- The bearing test (`whatTurnsOnAShip`) had shown nothing: with no motor the bearing set its block down again a tick later, before the write. It is driven now, checks that the block still turns at the crash and after it, and fails with the entities left out of the write.
- Not seen in a client: nothing to see; tests only.
