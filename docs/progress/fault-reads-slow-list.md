## 2026-12-25: the fault tool reads the slow unit tests' list again (`fault-reads-slow-list`)
- **`main` was red on `307751ca5`** (GitHub run 51886208314), in the tool tests only: `tools/test_fault.py`. `slow-tests-first` had moved the list of unit tests that need the game out of `fastTest`'s block in `build.gradle` into `slowUnitTests`, and `tools/fault.py` still looked in the block, so it read none. A unit fault on one of those classes was then called light, and would have proved nothing in the light lane.
- `fault.py` reads `slowUnitTests` now.
- The landing did not see it, as `tools/verify.sh` ran that test only for a change to the fault tool. A change to `build.gradle` runs it now too.
- Seen to fail: `tools/test_fault.py` before the fix, on the same line as in the CI.
- Known issues: none. No player text.
