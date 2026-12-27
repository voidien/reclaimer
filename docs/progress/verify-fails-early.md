## Tools: verify stops before the GameTests when a quick check failed (verify-fails-early, 2026-12-26)
The owner asked for faster checks. From 12-20 to 12-26, 27 of the 218 runs with the GameTests failed on a quick check alone (a note, a wiki, the build), about 6 hours of runs that could not count.
- **What changed:** `tools/verify.sh` runs the GameTests last, and leaves them out when any check before them failed. A branch that lands is still checked by all of them.
- **New:** `tools/verify.sh quick` runs what a branch needs but the GameTests, for a change still being written. It never counts as a pass. Builders are told to use it beside the GameTests of their own area.

Tests: `tools/test_verify_order.py` runs the GameTests' part of the script with stand-in suites: nine cases, one and four servers at a time.

Seen to fail (`tools/fault.py`, four faults, all caught): the suites run after a failure, `quick` runs them, a failed Aeronautics suite is lost, no wait for the tool tests before them.

The green full CI on 75e903460 is recorded here too (`HANDOFF.md`, `docs/testing.md`, `docs/history/full-ci-record.md`).

Not seen in a client: a tool, nothing in the game.
