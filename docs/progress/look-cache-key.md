## Tools: look-cache-key, the look check's saved result follows the look tools too (2026-12-19, look-cache-key)

A bug fix in `tools/ship.sh`. The look guard keeps a branch's look result in `build/look-guard`, keyed by the `src/` tree only, so a ship run again after a fix to the look tools (look-gui-scale) reused the result that fix made wrong: closing-warning's third ship read the same 119 of 121 changed looks without shooting. The key is now the `src/` tree and the `tools/client-test` tree.

Also: `tools/test_ship.sh` had been failing at "the real tools/verify.sh on a doc" since found-scripts joined `tools/verify.sh` (74235f3ea): its stand-in repo has no `tools/found_scripts.py`. It gets a stand-in, as `known_issues.py` and `run_log.py` have.

Tests: `tools/test_ship.sh`: a ship after a change to the look tools shoots again with the same `src/` (fails with the old key: 3 runs, not 4).
Not seen in a client: a tool's cache, nothing drawn changes.

## Decisions pending (for the owner)
- None.
