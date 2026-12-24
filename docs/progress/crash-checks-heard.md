## 2026-12-23: a crash test hears its own checks (`crash-checks-heard`)
- **A check that failed just before a restart test's deliberate crash was never reported.** The game's test sequence notes a failed check and goes on to the next step; when that step ends the server, nothing says so, and the pair passed with a first half that had shown nothing. Found by two faults that were not caught.
- `RestartTests.crash()` now refuses once a check has failed, so the first half fails and names the check. It holds for all 66 tests that crash, without a change to them.
- Not seen in a client: nothing to see; tests only.
