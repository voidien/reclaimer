## 2026-12-23: The guard's slowest test is four tests (`guard-test-split`)
- One test tried all 1,592 hidden commands in a row and had five seconds. On a busy machine it ran over and failed two full checks. It is four tests now, each with every fourth command and its own five seconds (the owner's Build it, n1222k-idea-guard-test-split).
- The same commands are all still tried, and each part checks how many it has. No rule of the guard changed.
- Mods row: n1222k-idea-guard-test-split
- Tests: the guard's own, and `tools/test_mods_refusals.py`.
- 2 of 2 faults caught.
- Not seen in a client: a test.
- Known issues: none.
