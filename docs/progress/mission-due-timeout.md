## Tools, the summaries' due count waits long enough for a cold snapshot (2026-12-04, mission-due-timeout)
- Review fix (r3): `tools/mission/summaries.py due --count` waited 5 s by default for a snapshot that takes about 8 s cold on the live repo, so the command meant for a status line always printed nothing. The default is now 20 s (`TIMEOUT`, over twice `COLD_SNAPSHOT`, the 8 s measured idle); past it, it still prints nothing and exits 0. Run on the live repo with a scratch store, it printed 17.
- Reading the running server's cached snapshot instead was left out: the server keeps it in memory only and its port is the owner's, so it would need a snapshot file the server writes, raised as an idea for the owner.
- docs/debug-commands.md: the `due` row gives the new default and the cold time.
- Tests: `tools/test_mission_summaries.py` 1 new: the default timeout is at least twice the measured cold snapshot. Seen to fail (tools/fault.py through tools/light.sh): the old 5 s default.
- Not seen in a client: a command-line change only.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204t-da-mission-due-timeout-1: the default is 20 s rather than 15, because a cold snapshot took 8 s on an idle machine and the machine is rarely idle while a heavy job runs.
