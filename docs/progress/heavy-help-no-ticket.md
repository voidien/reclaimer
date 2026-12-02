## tools/heavy.sh answers -h and --help, and refuses an unknown option, without joining the queue (2026-12-01)
- **Why:** `tools/heavy.sh --help` took a ticket, waited its turn behind every queued job, then ran "--help" as the heavy job; only `--queue` was read-only. Found while recovering the 12-01 conversation after a clear (the recovery's own check of `--queue`).
- **Change:** `-h` and `--help` print the usage to stdout and exit 0; any other first word starting with "-" is refused with "unknown option" and the usage (status 2). All of them are handled before a ticket is made, as `--queue` is. The usage names `-h | --help`, and the header says so.
- **Tests:** `tools/test_heavy.sh`: `-h` and `--help` exit 0 and print the usage, `--frobnicate` and `-x echo ran` are refused with status 2 and run nothing, and none of them makes a ticket or the lock file. Run against main's `heavy.sh`, five of the new checks fail (both options exit 2 with no usage, and a lock file is made). The rest of the file passes as before.
- **Code:** `tools/heavy.sh` (`usage` takes a status, the option `case`), `tools/test_heavy.sh`.
- Not seen in a client: a tool with no player text.

## Decisions pending (for the owner)
- (n1201f-da-heavy-help) **Decided alone (tools):** `tools/heavy.sh` refuses any first word starting with "-" other than `--queue`, `-h` and `--help`, rather than only answering `--help`: no command it runs starts with a dash, so a typo'd option can never queue as a job.
