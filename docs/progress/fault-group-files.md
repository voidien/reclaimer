## 2026-12-23: test faults that share a source file run apart (`fault-group-files`)
- `tools/fault.py --group` no longer puts two faults of one source file into one server run (the owner's Build it on `n1223d-idea-fault-group`): one could break the other's test, which then counted as caught for the wrong reason, twice on 2026-12-23. The second goes into the next run that has room.
- Tests: `tools/test_fault.py` (two places of one file go apart; a fault's second file counts, however its path is written).
- Known issues: none new.
