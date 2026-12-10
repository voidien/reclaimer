## tools/fault.py: a backup path of its own for its self-test (fault-self-test-backup)

2026-12-10, tools, built in the main session during a solo stretch's wait (the standing yes for test helpers; the owner's "Later" on both ideas, built from `docs/debug-tools-backlog.md`).

Closes: n1201g-fault-self-test-backup, n1202i-fault-backup-per-root

## What was built
- `tools/fault.py` writes its backup to the file `$VR_FAULT_BACKUP` names when set, else `.fault-backup.json` at the repository's root as before.
- `tools/test_fault.py` sets it, to a file in its own temporary folder, for the `fault.py` runs it starts, so an outer `tools/fault.py` check of that test (its own backup in) no longer makes them refuse and read as caught whatever the fault broke. It also checks the variable moves the backup and that the default is unchanged.
- Fault-checked: the variable's read taken out, the test fails.

## Decisions pending (for the owner)
- (Decided alone: tools.) The variable is `VR_FAULT_BACKUP`, beside the other `VR_*` test switches; only the code backup moves, not `src/generated`'s (`.fault-generated`), which no self-test run touches.

Not seen in a client: a tool change.
