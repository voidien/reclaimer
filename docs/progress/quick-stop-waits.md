## `quick.sh stop` waits for the client to go (2026-11-12)

- **What happened:** a test client closed its world and saved (09:12:52), then never exited; `stop` had returned at once, so a ship ran beside the half-dead JVM and it held 2 GB until it was killed by hand three minutes later. Seen once.
- **The fix:** `stop` now returns only when the client's process has gone, and kills it outright if it is still there 20 s after the close. The cause of the hang is not known: the log's last lines are ModernFix worker threads shutting down a minute apart.
- A row in `docs/debug-commands.md`.

## Ideas for the owner

- **Find why the client hung after closing:** if it happens again, a thread dump (`jstack PID`) taken by `stop` before the kill would name the thread that kept the JVM alive.
