## Tools: tools/heavy.sh --queue shows the queue without joining it (2026-12-01)
- **What changed:** the owner's ask ("tools/heavy.sh --queue that shows the queue without joining it"). Until now any first argument of `tools/heavy.sh`, a flag included, was taken as the command, so asking with a flag joined the queue as a job. `tools/heavy.sh --queue` is now handled before anything else (before the usage check, the ticket and the daemon-log prune) and exits 0. It prints:
  - `lock:` free (and "no lock file yet" when there is none), or HELD with the holder's process id, folder and command (what follows `heavy.sh`, or the `heavy` that names flock's inner shell, on one line and cut to 80 characters) and how long it has held the lock: the age of the child flock started when it took it. For a holder that is not a job of this script (`tools/showcase.sh`'s own shell), its process's age is given as the most it can have held it.
  - `queue:` each ticket oldest first, numbered, with its process id, how long ago it asked, its folder and command; the one already at the flock is marked "at the lock: next". A ticket whose process is gone, or whose process id now belongs to another program (as `alive()` decides), is marked DEAD; one older than `VR_HEAVY_TICKET_MAX_MINUTES` is marked STALE. Both are left in place, since dropping them is a waiting job's work.
  - A process waiting at the flock with no ticket (a caller that does not use the script, or a job that could not write a ticket) is listed with a `-`.
  - `total:` the jobs waiting, with the dead or stale tickets counted apart. An empty or missing queue folder prints `queue:  no jobs waiting`.
- **It never touches the lock:** the holder and the waiters come from the kernel's table of locks, `/proc/locks`, matched on the lock file's device and inode, so the lock is not taken even for a moment (`flock -n` would take it, and would make the lock file). It makes no ticket, drops none (it never calls `oldest()`, which drops) and makes no folder. `VR_HEAVY_LOCK` points it at another lock, as for the jobs. `tools/heavy.sh --queue` with anything after it is refused with the usage (exit 2), so a mistyped command never runs as a job. The usage text now names both forms, and the header comment says what `--queue` does.
- **Docs:** the `tools/heavy.sh` row in `docs/debug-commands.md` and the heavy-job paragraph in `docs/machine.md` name `--queue`.
- **Tests:** `tools/test_heavy.sh` 35 of 35, 16 new:
  - on an empty queue (a fresh lock path) `--queue` exits 0, says `no jobs waiting`, and makes neither a ticket nor the queue folder nor the lock file; `--queue extra` is refused with 2 and makes nothing either;
  - with one job holding the lock and two waiting: it exits 0 in under 3 s while the lock is still held (no job behind it has run yet), names the holder's pid, time and command, lists the two waiting jobs as 1 and 2 in the order they asked, counts `2 jobs waiting`, and leaves the queue folder's listing as it was; the two then run in their order;
  - a dead ticket (process id 999999999, past any `pid_max`) is listed as `1. DEAD (no process 999999999)`, is not counted as waiting, and is still there afterwards.
- **Faults (`tools/fault.py`, one chain through the heavy lock):** FAULTS_LINE
- Not seen in a client: no player text.

## Ideas for the owner
- (n1201d-status-shows-queue) **`tools/stretch-status.sh` shows the queue.** Its `lock:` line says only free or HELD. It could print `tools/heavy.sh --queue`'s lines in its place, so a fresh conversation sees who holds the lock and how many jobs wait before it starts one. One call, and its test points `VR_HEAVY_LOCK` at a lock of its own already.
- (n1201d-wait-line-names-job) **The waiting line names the job ahead.** A waiting job's "heavy.sh: 5 in the queue, behind 1796145868177424456-1221856" names a raw ticket. It could give that job's folder and command, as `--queue` does, so a session's log says what it is waiting for.
- (n1201d-queue-android-wait) **`--queue` says when the holder waits for the Android build.** A holder still in heavy.sh's Android-build loop holds the lock but has not started its command. The holder line could say so (its child is the inner shell, not the command yet), so a long hold is not taken for a slow job.

## Decisions pending (for the owner)
- None.
