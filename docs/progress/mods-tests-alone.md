## 2026-12-23: the mods' tests run with nothing beside them (`mods-tests-alone`)
- `tools/verify.sh` runs `mods-tests` alone among the tool tests. One of its tests tries 1,592 hidden commands in a row and has 5 seconds: about 4 by itself, 5.5 beside three other tool tests, so two full runs of 2026-12-22 failed on it and on nothing else of the mods.
- Tools only. The guard and its tests are as they were.
- Known issues: none.

Seen to fail: 4 of 4 planted faults (no wait before it, none after it, the mods' tests put back beside the others, its failure lost).

Ideas for the owner:
- Split that one test in four, so no load can reach its limit. It is the test that holds the guard's hidden-command list, which `tools/mods_refusals.py` protects word for word, so the split waits for a Keep (row n1222k-idea-guard-test-split).
